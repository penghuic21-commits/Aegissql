from collections.abc import Sequence
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator


class TableSchemaMetadata(BaseModel):
    model_config = ConfigDict(extra="forbid")

    id: int | None = Field(default=None, ge=1)
    data_source_id: str = Field(min_length=1)
    table_name: str = Field(min_length=1)
    business_description: str = ""
    schema_description: str = Field(min_length=1)

    # 表是否实际包含 tenant_id 字段
    has_tenant_id: bool

    # 表访问类型：租户业务表 / 全局公共表
    access_type: Literal["TENANT", "GLOBAL"]

    foreign_key_tables: list[str] = Field(default_factory=list)
    dictionary_columns: list[str] = Field(default_factory=list)

    @field_validator("data_source_id", "table_name", "schema_description")
    @classmethod
    def validate_required_text(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("该字段不能为空")
        return value

    @field_validator("foreign_key_tables", "dictionary_columns")
    @classmethod
    def validate_name_list(cls, values: list[str]) -> list[str]:
        result = []
        seen = set()

        for value in values:
            if not isinstance(value, str) or not value.strip():
                raise ValueError("列表中的名称不能为空")

            name = value.strip()
            key = name.casefold()

            if key in seen:
                raise ValueError(f"存在重复名称：{name}")

            seen.add(key)
            result.append(name)

        return result

    @model_validator(mode="after")
    def validate_access_type(self):
        if self.access_type == "TENANT" and not self.has_tenant_id:
            raise ValueError("租户业务表必须包含 tenant_id 字段")

        if self.access_type == "GLOBAL" and self.has_tenant_id:
            raise ValueError("全局公共表不能配置 tenant_id 字段")

        return self


def build_tenant_flags(
    metadata: Sequence[TableSchemaMetadata],
    data_source_id: str,
) -> dict[str, bool]:

    if not data_source_id.strip():
        raise ValueError("data_source_id 不能为空")

    tenant_flags = {}

    for item in metadata:
        if item.data_source_id != data_source_id:
            continue

        table_key = item.table_name.casefold()

        if table_key in tenant_flags:
            raise ValueError(f"数据源存在重复的表元数据：{item.table_name}")

        tenant_flags[table_key] = item.has_tenant_id

    if not tenant_flags:
        raise ValueError(f"数据源 {data_source_id} 没有可用的表结构元数据")

    return tenant_flags