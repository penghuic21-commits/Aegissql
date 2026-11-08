package com.aegissql.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DatasourceCredentialsRequest {

    @NotBlank(message = "JDBC URL 不能为空")
    private String jdbcUrl;

    @NotBlank(message = "数据库用户名不能为空")
    private String username;

    @NotBlank(message = "数据库密码不能为空")
    private String password;
}