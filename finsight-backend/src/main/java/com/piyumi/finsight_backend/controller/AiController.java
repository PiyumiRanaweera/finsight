package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.ChatRequest;
import com.piyumi.finsight_backend.dto.ScanReceiptRequest;
import com.piyumi.finsight_backend.dto.SuggestCategoryRequest;
import jakarta.validation.Valid;
import com.piyumi.finsight_backend.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @PostMapping("/suggest-category")
    public ResponseEntity<Map<String, String>> suggestCategory(
            Authentication auth,
            @Valid @RequestBody SuggestCategoryRequest request) {
        String suggestion = aiService.suggestCategory(auth.getName(), request.description(), request.type());
        return ResponseEntity.ok(Map.of("category", suggestion != null ? suggestion : ""));
    }

    @PostMapping("/scan-receipt")
    public ResponseEntity<Map<String, Object>> scanReceipt(
            Authentication auth,
            @Valid @RequestBody ScanReceiptRequest request) {
        return ResponseEntity.ok(aiService.scanReceipt(
                auth.getName(), request.image(), request.mimeType()));
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(Authentication auth,
                                                    @Valid @RequestBody ChatRequest request) {
        String answer = aiService.chat(auth.getName(), request.question(), request.history());
        return ResponseEntity.ok(Map.of("answer", answer));
    }

    @GetMapping("/insights")
    public ResponseEntity<Map<String, String>> insights(
            Authentication auth,
            @RequestParam int year,
            @RequestParam int month) {
        return ResponseEntity.ok(Map.of("insights", aiService.monthlyInsights(auth.getName(), year, month)));
    }
}