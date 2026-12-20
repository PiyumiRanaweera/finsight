package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.ImportPreviewRequest;
import com.piyumi.finsight_backend.dto.ImportPreviewResponse;
import com.piyumi.finsight_backend.dto.ImportConfirmRequest;
import jakarta.validation.Valid;
import com.piyumi.finsight_backend.service.CsvImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/import")
@RequiredArgsConstructor
public class ImportController {

    private final CsvImportService csvImportService;

    @PostMapping("/preview")
    public ResponseEntity<ImportPreviewResponse> preview(Authentication auth,
                                                             @Valid @RequestBody ImportPreviewRequest request) {
        return ResponseEntity.ok(csvImportService.preview(auth.getName(), request.csv()));
    }

    @PostMapping("/confirm")
    public ResponseEntity<Map<String, Integer>> confirm(Authentication auth,
                                                        @Valid @RequestBody ImportConfirmRequest request) {
        int saved = csvImportService.importRows(auth.getName(), request.rows());
        return ResponseEntity.ok(Map.of("imported", saved));
    }
}