package com.aegissql.service.impl;

import com.aegissql.dto.PythonAgentRequest;
import com.aegissql.service.PythonAgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class PythonAgentServiceImpl implements PythonAgentService {

    private final WebClient.Builder webClientBuilder;

    @Value("${aegissql.python.internal-token}")
    private String internalToken;

    @Value("${aegissql.python.base-url:http://localhost:8000}")
    private String baseUrl;

    @Override
    public Flux<ServerSentEvent<String>> analyze(PythonAgentRequest request) {
        return webClientBuilder
                .baseUrl(baseUrl)
                .build()
                .post()
                .uri("/api/agent/analyze")
                .header("X-Internal-Token", internalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(request)
                .retrieve()
                .bodyToFlux(
                        new ParameterizedTypeReference<ServerSentEvent<String>>() {}
                );
    }
}