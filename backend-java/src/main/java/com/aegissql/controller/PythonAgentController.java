package com.aegissql.controller;

import com.aegissql.dto.PythonAgentRequest;
import com.aegissql.service.PythonAgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;


@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class PythonAgentController {

    private final PythonAgentService pythonAgentService;

    @PostMapping(value = "/analyze",produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> analyze(@RequestBody PythonAgentRequest request){
        return pythonAgentService.analyze(request);
    }
}
