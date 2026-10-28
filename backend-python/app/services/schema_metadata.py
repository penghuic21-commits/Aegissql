from collections.abc import Sequence

from pydantic import BaseModel, ConfigDict, Field, field_validator


class TableSchemaMetadata(BaseModel):
    """数据库单张表的结构与业务元数据"""

    model_config = ConfigDict(extra="forbid")

    id: int | None=Field(default=None,ge=1)
    data_source_id:str=Field(min_length=1)
    table_name:str=Field(min_length=1)

    #表的业务含义与结构说明
    business_description:str=""
    schema_description:str=Field(min_length=1)

    #是否包含租户隔离字段
    has_tenant_id:bool

    #关联的外键表名
    foreign_key_tables:list[str]=Field(default_factory=list)

    #需要建立相似词典的列名
    dictionary_columns:list[str]=Field(default_factory=list)

    @field_validator("data_source_id","table_name","schema_description")
    @classmethod
    def validate_required_text(cls,value:str)->str:
        """禁止必填文本为空或仅包含空白字符"""
        value=value.strip()
        if not value:
            raise ValueError("该字段不能为空")
        return value

    @field_validator("foreign_key_tables","dictionary_columns")
    @classmethod
    def validate_name_list(cls,values:list[str])->list[str]:
        """检查列表元素并拒绝重复名称"""
        result=[]
        seen=set()

        for value in values:
            if not isinstance(value,str) or not value.strip():
                raise ValueError("列表中的名称不能为空")

            name=value.strip()
            key=name.casefold()

            if key in seen:
                raise ValueError(f"存在重复名称：{name}")

            seen.add(key)
            result.append(name)

        return result

def build_tenant_flags(
        metadata:Sequence[TableSchemaMetadata],
        data_source_id:str,
)->dict[str,bool]:
    """
        从指定数据源的元数据中生成租户隔离配置。

        返回格式示例：
        {"users": True, "sys_config": False}
    """
    if not data_source_id.strip():
        raise ValueError("data_source_id 不能为空")

    tenant_flags:dict[str,bool]={}

    for item in metadata:
        if item.data_source_id!=data_source_id:
            continue

        table_key=item.table_name.casefold()

        if table_key in tenant_flags:
            raise ValueError(f"数据源存在重复的表元数据：{item.table_name}")

        tenant_flags[table_key]=item.has_tenant_id

    if not tenant_flags:
        raise ValueError(f"数据源 {data_source_id} 没有可用的表结构元数据")

    return tenant_flags