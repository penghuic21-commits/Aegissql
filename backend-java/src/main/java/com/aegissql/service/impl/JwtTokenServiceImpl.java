package com.aegissql.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import com.aegissql.service.JwtTokenService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenServiceImpl implements JwtTokenService {

    private static final Duration TOKEN_VALIDITY = Duration.ofMinutes(30);

    private final JwtEncoder jwtEncoder;

    public JwtTokenServiceImpl(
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

        this.jwtEncoder = new NimbusJwtEncoder(
                new ImmutableSecret<SecurityContext>(keyBytes)
        );
    }

    @Override
    public String generateToken(String userId, String tenantId,String tenantCode) {

        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId 不能为空");
        }

        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId 不能为空");
        }

        if (tenantCode == null || tenantCode.isBlank()) {
            throw new IllegalArgumentException("tenantCode 不能为空");
        }

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("aegissql")
                .subject(userId.trim())
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_VALIDITY))
                .claim("tenant_id", tenantId.trim())
                .claim("tenant_code", tenantCode.trim())
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}