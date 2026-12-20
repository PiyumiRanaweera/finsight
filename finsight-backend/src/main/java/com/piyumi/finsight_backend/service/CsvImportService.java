package com.piyumi.finsight_backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.piyumi.finsight_backend.dto.CategoryResponse;
import com.piyumi.finsight_backend.dto.ImportPreviewResponse;
import com.piyumi.finsight_backend.dto.TransactionRequest;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CsvImportService {

    private static final Logger log = LoggerFactory.getLogger(CsvImportService.class);
    private static final int MAX_ROWS = 100;

    private final TransactionRepository transactionRepository;
    private final TransactionService transactionService;
    private final GeminiService geminiService;
    private final CategoryService categoryService;
    private final ObjectMapper objectMapper;

    private record Key(LocalDate date, BigDecimal amount, Transaction.Type type, String description) {}

    // Step 1: Parse + AI-categorize -> preview (nothing saved yet)
    public ImportPreviewResponse preview(String email, String csvContent) {
        CsvParser.Result parsed;
        try {
            parsed = CsvParser.parse(csvContent);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        List<CsvParser.Row> rows = parsed.rows();
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No transactions found in this file");
        }
        if (rows.size() > MAX_ROWS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This file has " + rows.size() + " transactions. Please import at most "
                            + MAX_ROWS + " at a time.");
        }

        List<String> warnings = new ArrayList<>(parsed.warnings());
        Map<Integer, Long> categories = categorizeWithAi(email, rows, warnings);
        Set<Key> existing = existingTransactions(email, rows);

        List<ImportPreviewResponse.Row> preview = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            CsvParser.Row r = rows.get(i);
            preview.add(new ImportPreviewResponse.Row(r.date(), r.description(), r.amount(), r.type(),
                    categories.get(i), existing.contains(new Key(r.date(), r.amount(), r.type(), r.description()))));
        }
        return new ImportPreviewResponse(preview, parsed.skipped(), warnings);
    }

    // Step 2: Confirmed rows -> saved together, or not at all
    @Transactional
    public int importRows(String email, List<TransactionRequest> rows) {
        rows.forEach(row -> transactionService.create(email, row));
        return rows.size();
    }

    private Set<Key> existingTransactions(String email, List<CsvParser.Row> rows) {
        LocalDate first = rows.stream().map(CsvParser.Row::date).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate last = rows.stream().map(CsvParser.Row::date).max(Comparator.naturalOrder()).orElseThrow();
        return transactionRepository
                .findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(email, first, last).stream()
                .map(t -> new Key(t.getTransactionDate(), t.getAmount(), t.getType(), t.getDescription()))
                .collect(Collectors.toSet());
    }

    // One AI call for the whole batch (not one per row!). Returns row index -> category id.
    private Map<Integer, Long> categorizeWithAi(String email, List<CsvParser.Row> rows, List<String> warnings) {
        List<CategoryResponse> categories = categoryService.getAll(email);
        if (categories.isEmpty()) return Map.of();

        StringBuilder descriptions = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            descriptions.append(i).append(": ").append(rows.get(i).description()).append("\n");
        }
        String categoryList = categories.stream()
                .map(c -> c.id() + "=" + c.name())
                .collect(Collectors.joining(", "));

        String prompt = """
                Categorize these bank transaction descriptions.
                Available categories (id=name): %s

                Transactions (index: description):
                %s

                Reply with ONLY a JSON object mapping each index to a category id,
                or null if nothing fits. Example: {"0": 3, "1": null, "2": 1}
                """.formatted(categoryList, descriptions);

        try {
            Map<Long, Transaction.Type> types = categories.stream()
                    .collect(Collectors.toMap(CategoryResponse::id, CategoryResponse::type));
            Map<Integer, Long> result = new HashMap<>();
            objectMapper.readTree(geminiService.generateJson(prompt)).properties().forEach(entry -> {
                int index = Integer.parseInt(entry.getKey());
                long id = entry.getValue().asLong(-1);
                if (index >= 0 && index < rows.size() && types.get(id) == rows.get(index).type()) result.put(index, id);
            });
            return result;
        } catch (Exception e) {
            // Not fatal: the user can still pick categories by hand
            log.warn("AI categorization failed during import: {}", e.toString());
            warnings.add("AI couldn't suggest categories this time. You can choose them yourself below.");
            return Map.of();
        }
    }
}
