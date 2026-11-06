package com.aegissql.mapper.service.impl;

import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.aegissql.service.impl.JwtTokenServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenServiceTest {

    // 仅用于测试，不使用 application-local.yml 中的真实密钥
    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString(
                    "01234567890123456789012345678901"
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

    @Test
    void shouldGenerateAndVerifyToken() {

        // 1. 创建 JWT 签发服务
        JwtTokenServiceImpl tokenService =
                new JwtTokenServiceImpl(TEST_SECRET);

        // 2. 签发 Token
        String token = tokenService.generateToken(
                "user_001",
                "tenant_001",
                "tenant_code_001"
        );

        assertNotNull(token);
        assertFalse(token.isBlank());

        // 3. 创建对应的 JWT 解码器
        byte[] keyBytes = Base64.getDecoder().decode(TEST_SECRET);

        SecretKey secretKey = new SecretKeySpec(
                keyBytes,
                "HmacSHA256"
        );

        ReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder
                .withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        // 4. 验证并解析 Token
        Jwt jwt = decoder.decode(token).block();

        assertNotNull(jwt);
        assertEquals("user_001", jwt.getSubject());
        assertEquals("tenant_001", jwt.getClaimAsString("tenant_id"));
        assertEquals("aegissql", jwt.getClaimAsString("iss"));

        assertNotNull(jwt.getIssuedAt());
        assertNotNull(jwt.getExpiresAt());
    }
}