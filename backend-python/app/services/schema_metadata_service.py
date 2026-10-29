from typing import Sequence

from langsmith.resources.annotation_queues import items

from app.services.schema_metadata import TableSchemaMetadata


class SchemaMetadataNotFoundError(ValueError):
    """数据库表结构元数据不存在。"""


class SchemaMetadataService:
    """提供数据库表结构元数据查询服务。"""

    def __init__(
        self,
        metadata:Sequence[TableSchemaMetadata],
    )->None:
        self._metadata=tuple(metadata)

        # 建立数据源和表名索引，避免每次查询都遍历全部元数据
        self._table_index:dict[
            tuple[str,str],TableSchemaMetadata
        ]={}

        for item in self._metadata:
            key=(
                item.data_source_id.casefold(),
                item.table_name.casefold(),
            )

            if key in self._table_index:
                raise ValueError(
                    f"存在重复的表元数据："
                    f"{item.data_source_id}.{item.table_name}"
                )

            self._table_index[key]=item

    @staticmethod
    def _normalize_data_source_id(data_source_id:str)->str:
        """校验并规范化数据源标识"""
        if not isinstance(data_source_id,str) or not data_source_id.strip():
            raise ValueError("data_source_id 不能为空")

        return data_source_id.strip().casefold()

    def list_tables(
        self,
        data_source_id:str,
    )->list[TableSchemaMetadata]:
        """查询指定数据源的全部表结构。"""
        source_id=self._normalize_data_source_id(data_source_id)

        tables=[
            item
            for item in self._metadata
            if item.data_source_id.casefold()==source_id
        ]

        if not tables:
            raise SchemaMetadataNotFoundError(
                f"数据源{data_source_id}没有可用的表结构元数据"
            )

        return tables

    def get_table(
            self,
            data_source_id:str,
            table_name:str,
    )->TableSchemaMetadata:
        """查询指定数据源中的单张表"""
        source_id=self._normalize_data_source_id(data_source_id)

        if not isinstance(table_name,str) or not table_name.strip():
            raise ValueError("table_name 不能为空")

        key=(source_id,table_name.strip().casefold())
        table=self._table_index.get(key)

        if table is None:
            raise SchemaMetadataNotFoundError(
                f"未找到表：{data_source_id}.{table_name}"
            )

        return table

    def get_tenant_flags(
        self,
        data_source_id:str,
    )->dict[str,bool]:
        """生成供租户权限校验器使用的表隔离配置。"""
        tables=self.list_tables(data_source_id)

        return {
            table.table_name.casefold(): table.has_tenant_id
            for table in tables
        }

    def get_schema_context(
            self,
            data_source_id:str,
    )->list[dict[str,object]]:
        """生成供智能表导航使用的精简结构信息。"""
        tables=self.list_tables(data_source_id)

        return [
            {
                "table_name": table.table_name,
                "schema_description": table.schema_description,
                "has_tenant_id": table.has_tenant_id,
                "foreign_key_tables": table.foreign_key_tables,
                "dictionary_columns": table.dictionary_columns,
            }
            for table in tables
        ]