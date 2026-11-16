package com.aegissql.config;

import java.util.Base64;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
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
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http) {

        return http
                // 启用 CORS 跨域支持，方便独立前端页面或本地静态服务器联调
                .cors(Customizer.withDefaults())

                // API 使用 Bearer Token，不使用 CSRF 防护机制
                .csrf(csrf -> csrf.disable())

                // 不通过 WebSession 持久化认证状态
                .securityContextRepository(
                        NoOpServerSecurityContextRepository.getInstance()
                )

                // 配置接口与静态页面访问权限
                .authorizeExchange(exchange -> exchange
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers(
                                "/health",
                                "/dev/auth/token",
                                "/internal/sql/execute",
                                "/",
                                "/index.html",
                                "/styles.css",
                                "/app.js",
                                "/favicon.ico",
                                "/static/**"
                        ).permitAll()
                        .anyExchange().authenticated()
                )

                // 开启 JWT 验证
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(Customizer.withDefaults())
                )

                .build();
    }

    /**
     * 配置 WebFlux 跨域策略，允许独立前端页面通过 Bearer Token 访问后端接口。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.addAllowedOriginPattern("*");
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("*"));
        // 使用 Authorization Bearer 请求头鉴权，无需携带 Cookie
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /**
     * 将根路径请求直接映射至内置前端工作台页面。
     */
    @Bean
    public RouterFunction<ServerResponse> indexRouter() {
        ClassPathResource indexPage = new ClassPathResource("static/index.html");
        return RouterFunctions.route(
                RequestPredicates.GET("/"),
                request -> ServerResponse.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .bodyValue(indexPage)
        );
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