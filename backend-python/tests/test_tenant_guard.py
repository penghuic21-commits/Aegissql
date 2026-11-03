from unittest import TestCase, main

from app.core.sql_guard import SQLGuardError
from app.core.tenant_guard import inject_tenant_filter


class TestTenantGuard(TestCase):

    def setUp(self):
        self.tenant_id = "tenant_001"

    def test_single_tenant_table(self):
        """租户业务表应该注入租户条件。"""
        result = inject_tenant_filter(
            sql="SELECT * FROM orders",
            tenant_id=self.tenant_id,
            table_access_types={"orders": "TENANT"},
        )

        self.assertIn("orders.tenant_id", result)
        self.assertIn("'tenant_001'", result)

    def test_single_global_table(self):
        """全局公共表不应该注入租户条件。"""
        result = inject_tenant_filter(
            sql="SELECT * FROM sys_config",
            tenant_id=self.tenant_id,
            table_access_types={"sys_config": "GLOBAL"},
        )

        self.assertNotIn("tenant_id", result)

    def test_tenant_join_global(self):
        """租户业务表 JOIN 公共表，只给业务表注入条件。"""
        result = inject_tenant_filter(
            sql="""
                SELECT orders.id
                FROM orders
                INNER JOIN sys_config
                ON orders.config_id = sys_config.id
            """,
            tenant_id=self.tenant_id,
            table_access_types={
                "orders": "TENANT",
                "sys_config": "GLOBAL",
            },
        )

        self.assertIn("orders.tenant_id", result)
        self.assertNotIn("sys_config.tenant_id", result)

    def test_two_tenant_tables_join(self):
        """两张租户业务表 JOIN，都应该注入租户条件。"""
        result = inject_tenant_filter(
            sql="""
                SELECT orders.id
                FROM orders
                INNER JOIN users
                ON orders.user_id = users.id
            """,
            tenant_id=self.tenant_id,
            table_access_types={
                "orders": "TENANT",
                "users": "TENANT",
            },
        )

        self.assertIn("orders.tenant_id", result)
        self.assertIn("users.tenant_id", result)

    def test_left_join(self):
        """LEFT JOIN 应保留关联表的租户条件在 ON 中。"""
        result = inject_tenant_filter(
            sql="""
                SELECT orders.id
                FROM orders
                LEFT JOIN users
                ON orders.user_id = users.id
            """,
            tenant_id=self.tenant_id,
            table_access_types={
                "orders": "TENANT",
                "users": "TENANT",
            },
        )

        self.assertIn("orders.tenant_id", result)
        self.assertIn("users.tenant_id", result)

    def test_unknown_table_rejected(self):
        """没有元数据的表应该被拒绝。"""
        with self.assertRaises(SQLGuardError):
            inject_tenant_filter(
                sql="SELECT * FROM unknown_table",
                tenant_id=self.tenant_id,
                table_access_types={"orders": "TENANT"},
            )


if __name__ == "__main__":
    main()