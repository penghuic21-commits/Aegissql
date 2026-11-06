package com.aegissql.controller;

import java.util.Map;

import com.aegissql.service.JwtTokenService;
import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dev/auth")
@RequiredArgsConstructor
@Profile("local")
public class DevAuthController {

    private final JwtTokenService jwtTokenService;

    @PostMapping("/token")
    public Map<String, String> issueDemoToken() {

        String token = jwtTokenService.generateToken(
                "user_001",
                "tenant_001",
                "company_001"
        );

        return Map.of(
                "accessToken", token,
                "tokenType", "Bearer"
        );
    }
}