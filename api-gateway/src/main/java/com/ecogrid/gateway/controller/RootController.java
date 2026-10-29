package com.ecogrid.gateway.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class RootController {

    @GetMapping("/")
    public Mono<Map<String, String>> root() {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("application", "EcoGrid API Gateway");
        response.put("status", "UP");
        response.put("version", "1.0.0");
        response.put("message", "EcoGrid API Gateway is running");
        return Mono.just(response);
    }
}
