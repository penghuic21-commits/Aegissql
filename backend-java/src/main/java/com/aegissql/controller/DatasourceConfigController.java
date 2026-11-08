package com.aegissql.controller;

import java.util.Map;

import com.aegissql.dto.DatasourceCredentialsRequest;
import com.aegissql.service.DatasourceConfigService;

import com.aegissql.service.DatasourceConnectionManager;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/dev/datasources")
@RequiredArgsConstructor
@Profile("local")
public class DatasourceConfigController {

    private final DatasourceConfigService datasourceConfigService;

    private final DatasourceConnectionManager datasourceConnectionManager;

    @PostMapping("/{datasourceId}/credentials")
    public ResponseEntity<Map<String, String>> saveCredentials(
            @PathVariable Long datasourceId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DatasourceCredentialsRequest request) {

        String tenantCode = jwt.getClaimAsString("tenant_code");

        if (tenantCode == null || tenantCode.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "JWT 缺少有效的租户身份"
            );
        }

        boolean saved = datasourceConfigService.updateDatasourceCredentials(
                datasourceId,
                tenantCode,
                request.getJdbcUrl(),
                request.getUsername(),
                request.getPassword()
        );

        if (!saved) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "数据源不存在或不属于当前租户"
            );
        }

        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "message", "数据源凭证保存成功"
        ));
    }

    @PostMapping("/{datasourceId}/test-connection")
    public ResponseEntity<Map<String, String>> testConnection(
            @PathVariable Long datasourceId,
            @AuthenticationPrincipal Jwt jwt) {

        String tenantCode = jwt.getClaimAsString("tenant_code");

        if (tenantCode == null || tenantCode.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "JWT 缺少有效的租户身份"
            );
        }

        try {
            boolean connected = datasourceConnectionManager.testConnection(
                    datasourceId,
                    tenantCode
            );

            if (!connected) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "数据源连接失败"
                );
            }

            return ResponseEntity.ok(Map.of(
                    "status", "ok",
                    "message", "只读数据源连接成功"
            ));

        } catch (IllegalStateException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "数据源连接测试失败"
            );
        }
    }
}