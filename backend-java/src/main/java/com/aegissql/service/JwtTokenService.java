package com.aegissql.service;

public interface JwtTokenService {

    /**
     * 为已验证身份的用户签发 JWT。
     *
     * @param userId 用户 ID
     * @param tenantId 租户 ID
     * @param tenantCode 租户代码
     * @return JWT Token
     */
    String generateToken(String userId, String tenantId,String tenantCode);
}