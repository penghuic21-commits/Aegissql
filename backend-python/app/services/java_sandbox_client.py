import httpx

from app.core.config import settings


class JavaSandboxClient:

    async def execute_sql(
        self,
        trace_id: str,
        datasource_id: int,
        tenant_id: str,
        tenant_code: str,
        secured_sql: str,
    ) -> list[dict]:

        url = (
            f"{settings.java_base_url.rstrip('/')}"
            "/internal/sql/execute"
        )

        headers = {
            "X-Internal-Token": settings.internal_api_token
        }

        payload = {
            "traceId": trace_id,
            "datasourceId": datasource_id,
            "tenantId": tenant_id,
            "tenantCode": tenant_code,
            "securedSql": secured_sql,
        }

        try:
            async with httpx.AsyncClient(
                timeout=httpx.Timeout(8.0, connect=3.0)
            ) as client:

                response = await client.post(
                    url,
                    headers=headers,
                    json=payload,
                )

                response.raise_for_status()

                result = response.json()

                if not isinstance(result, list):
                    raise RuntimeError("Java 返回的查询结果格式错误")

                return result

        except httpx.HTTPStatusError as e:
            raise RuntimeError(
                f"Java SQL 沙盒请求失败，HTTP {e.response.status_code}"
            ) from e

        except httpx.RequestError as e:
            raise RuntimeError("无法连接 Java SQL 沙盒") from e


# 创建全局客户端实例
java_sandbox_client = JavaSandboxClient()