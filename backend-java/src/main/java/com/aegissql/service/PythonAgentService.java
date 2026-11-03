package com.aegissql.service;

import com.aegissql.dto.PythonAgentRequest;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

/**
 * Python 智能体通信服务
 */
public interface PythonAgentService {

    /**
     * 调用 Python 智能体并接收 SSE 流式事件
     */
    Flux<ServerSentEvent<String>> analyze(PythonAgentRequest request);
}