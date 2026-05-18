package com.nexahr.controller;

import com.nexahr.ai.AiAssistantService;
import com.nexahr.dto.ChatRequest;
import com.nexahr.dto.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@Slf4j
public class AiController {

    private final AiAssistantService aiAssistantService;

    /**
     * POST /api/ai/chat
     * DB-aware AI chat assistant endpoint.
     * Fetches live data from PostgreSQL and sends it to Ollama for natural language response.
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        log.info("AI chat request: '{}'", request.getMessage());
        ChatResponse response = aiAssistantService.processQuery(request.getMessage());
        log.info("AI chat answered, type={}, dataFound={}", response.getQueryType(), response.isDataFound());
        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/ai/health
     * Simple health check for AI service.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("AI Assistant is running. Ollama model: llama3.2");
    }
}
