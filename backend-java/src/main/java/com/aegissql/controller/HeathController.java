package com.aegissql.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HeathController {

    /**
     * 检查 Java 后端是否正常运行。
     */
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "ok",
                "service", "aegissql-java"
        );
    }
}
