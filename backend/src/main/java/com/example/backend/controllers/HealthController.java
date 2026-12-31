package com.example.backend.controllers;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight liveness endpoints for Render wake-up checks without hitting DB or LLM APIs.
 */
@RestController
public class HealthController {

    @GetMapping({ "/", "/api/health" })
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "repolens-backend");
    }
}
