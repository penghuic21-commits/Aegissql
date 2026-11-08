package com.aegissql.config;

import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http) {

        return http
                // API 使用 Bearer Token，不使用 CSRF 防护机制
                .csrf(csrf -> csrf.disable())

                // 不通过 WebSession 持久化认证状态
                .securityContextRepository(
                        NoOpServerSecurityContextRepository.getInstance()
                )

                // 配置接口访问权限
                .authorizeExchange(exchange -> exchange
                        .pathMatchers(
                                "/health",
                                "/dev/auth/token",
                                "/internal/sql/execute"
                        ).permitAll()
                        .anyExchange().authenticated()
                )

                // 开启 JWT 验证
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(Customizer.withDefaults())
                )

                .build();
    }

    @Bean
    public ReactiveJwtDecoder jwtDecoder(
            @Value("${aegissql.security.jwt.secret}") String base64Secret) {

        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder().decode(base64Secret);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT 密钥 Base64 格式错误", e);
        }

        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT 密钥长度不能少于 32 字节");
        }

        SecretKey secretKey = new SecretKeySpec(
                keyBytes,
                "HmacSHA256"
        );

        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder
                .withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        // 要求 JWT 必须携带有效的 tenant_id
        OAuth2TokenValidator<Jwt> tenantIdValidator = jwt -> {
            Object tenantId = jwt.getClaims().get("tenant_id");

            if (!(tenantId instanceof String value) || value.isBlank()) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error(
                                "invalid_token",
                                "JWT 缺少有效的 tenant_id",
                                null
                        )
                );
            }

            Object tenantCode = jwt.getClaims().get("tenant_code");

            if (!(tenantCode instanceof String code) || code.isBlank()) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error(
                                "invalid_token",
                                "JWT 缺少有效的 tenant_code",
                                null
                        )
                );
            }

            return OAuth2TokenValidatorResult.success();
        };

        // 同时验证 Token 有效期和租户身份
        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefault(),
                        tenantIdValidator
                )
        );

        return decoder;
    }
}