import httpx

from app.core.config import settings

class JavaSandboxError(RuntimeError):
    """Java SQL 沙盒执行异常。"""

    def __init__(
        self,
        error_code: str,
        message: str,
        retryable: bool,
    ):
        super().__init__(message)
        self.error_code = error_code
        self.retryable = retryable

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
                    raise JavaSandboxError(
                        error_code="INVALID_RESPONSE",
                        message="Java 返回的查询结果格式错误",
                        retryable=False,
                    )

                return result


        except httpx.HTTPStatusError as e:

            try:

                error_body = e.response.json()

            except ValueError:

                error_body = {}

            if not isinstance(error_body, dict):
                error_body = {}

            error_code = error_body.get(

                "errorCode",

                f"HTTP_{e.response.status_code}",

            )

            error_message = error_body.get(

                "message",

                f"Java SQL 沙盒请求失败，HTTP {e.response.status_code}",

            )

            retryable = error_body.get("retryable") is True

            raise JavaSandboxError(

                error_code=str(error_code),

                message=str(error_message),

                retryable=retryable,

            ) from e


        except httpx.RequestError as e:

            raise JavaSandboxError(

                error_code="JAVA_CONNECTION_ERROR",

                message="无法连接 Java SQL 沙盒",

                retryable=False,

            ) from e


# 创建全局客户端实例
java_sandbox_client = JavaSandboxClient()