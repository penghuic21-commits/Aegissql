from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict

# 定位到 backend-python 项目根目录
PROJECT_ROOT = Path(__file__).resolve().parents[2]


class Settings(BaseSettings):
    """集中管理应用配置，并自动校验字段类型。"""

    app_name: str = "AegiSQL"
    app_env: str = "development"
    app_host: str = "127.0.0.1"
    app_port: int = 8000
    log_level: str = "INFO"
    internal_api_token: str
    java_base_url: str = "http://localhost:8080"

    # 阿里云百炼配置
    dashscope_api_key: str = ""
    dashscope_base_url: str = "https://dashscope.aliyuncs.com/compatible-mode/v1"
    dashscope_model: str = "qwen3.8-max-0902"

    model_config = SettingsConfigDict(
        env_file=PROJECT_ROOT / ".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore"
    )

# 创建全局配置对象，供其他模块导入
settings = Settings()