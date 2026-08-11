package com.stocktracker.controller;

import com.stocktracker.service.MarketCopilotService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class CopilotController {

    private final MarketCopilotService copilot;

    public CopilotController(MarketCopilotService copilot) {
        this.copilot = copilot;
    }

    @PostMapping("/chat")
    public ResponseEntity<?> chat(@RequestBody ChatRequest request) {

        try {
            if (request == null || request.message() == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Please enter a question."));
            }

            return ResponseEntity.ok(
                    copilot.chat(request.message(), request.symbol())
            );

        } catch (IllegalArgumentException e) {

            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));

        } catch (Exception e) {

            return ResponseEntity.internalServerError()
                    .body(Map.of(
                            "error",
                            "The AI assistant is temporarily unavailable. Please try again."
                    ));
        }
    }

    @GetMapping("/copilot/status")
    public Map<String, Object> status() {

        return Map.of(
                "available",
                copilot.isAvailable()
        );
    }

    public record ChatRequest(String message, String symbol) {
    }
}