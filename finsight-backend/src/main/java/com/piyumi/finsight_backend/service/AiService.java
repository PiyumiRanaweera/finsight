package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.ChatRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.TreeMap;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.piyumi.finsight_backend.dto.CategoryResponse;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiService {

    private final GeminiService geminiService;
    private final CategoryService categoryService;
    private final TransactionRepository transactionRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    // Keeps the prompt (and its cost) bounded for very active accounts
    private static final int MAX_PROMPT_TRANSACTIONS = 500;

    public String suggestCategory(String email, String description, Transaction.Type type) {
        List<String> categoryNames = categoryNames(email, type);

        if (categoryNames.isEmpty()) return null;

        String prompt = """
                You are a personal finance assistant. Given a transaction description,
                pick the single best matching category from this list: %s

                Transaction description: "%s"

                Reply with ONLY the category name, exactly as written in the list.
                If nothing fits well, reply with exactly: NONE
                """.formatted(String.join(", ", categoryNames), description);

        String suggestion = geminiService.generate(prompt);
        return categoryNames.contains(suggestion) ? suggestion : null;
    }

    public String monthlyInsights(String email, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        List<Transaction> txs = transactionRepository
                .findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
                        email, ym.atDay(1), ym.atEndOfMonth());

        if (txs.isEmpty()) return "No transactions this month to analyze.";

        String prompt = """
                You are a friendly personal finance advisor in Sri Lanka (currency LKR).
                Analyze this month's transactions and give the user 3-4 short, helpful
                insights about their spending patterns. Be specific with numbers.
                Keep the whole response under 150 words. Use a warm, encouraging tone.
                Do not use markdown formatting, just plain text with line breaks.
                Use the exact totals below instead of adding amounts up yourself.

                Totals:
                %s

                Transactions for %s %d:
                %s
                """.formatted(totals(txs), ym.getMonth(), year, list(txs));

        return geminiService.generate(prompt);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> scanReceipt(String email, String base64Image, String mimeType) {
        List<String> categoryNames = categoryNames(email, Transaction.Type.EXPENSE);

        String prompt = """
                You are a receipt-reading assistant. Extract information from this receipt image.

                Reply with ONLY a JSON object, no markdown, no backticks, in exactly this format:
                {"amount": <total amount as number>, "date": "<date in YYYY-MM-DD format>", "merchant": "<store/merchant name>", "category": "<best match from this list or null: %s>"}

                Rules:
                - amount = the final TOTAL paid (after taxes/discounts)
                - If the date is unreadable, use null
                - If no category fits well, use null
                - Reply with the JSON object and absolutely nothing else
                """.formatted(String.join(", ", categoryNames));

        String raw = geminiService.generateJsonWithImage(prompt, base64Image, mimeType);

        try {
            Map<String, Object> parsed = objectMapper.readValue(raw, Map.class);

            // Validate the category against the user's real list
            Object category = parsed.get("category");
            if (category != null && !categoryNames.contains(category.toString())) {
                parsed.put("category", null);
            }
            return parsed;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Could not read the receipt. Try a clearer photo.");
        }
    }

    public String chat(String email, String question, List<ChatRequest.Message> history) {
        // The user's financial context: the last 3 months
        LocalDate today = LocalDate.now(clock);
        YearMonth now = YearMonth.from(today);
        List<Transaction> txs = transactionRepository
                .findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
                        email, now.minusMonths(2).atDay(1), now.atEndOfMonth());

        String historyContext = history == null ? "" : history.stream()
                .map(m -> m.role() + ": " + m.content())
                .collect(Collectors.joining("\n"));

        String prompt = """
                You are FinSight's financial assistant for a user in Sri Lanka (currency LKR).
                Today is %s.
                Answer the user's question using ONLY the data below.
                For totals, use the exact figures under "Totals" instead of adding amounts up yourself.
                Be specific with numbers. Be concise (under 120 words). Warm, helpful tone.
                Plain text only, no markdown.
                If the question cannot be answered from the data, say so honestly.
                If the question is unrelated to personal finance, politely decline and
                say you can only help with their finances.

                Totals (last 3 months):
                %s

                User's transactions, newest first:
                %s

                Conversation so far:
                %s

                User's question: %s
                """.formatted(today, totals(txs), list(txs), historyContext, question);

        return geminiService.generate(prompt);
    }

    /** Language models are unreliable at arithmetic, so the sums are done here. */
    static String totals(List<Transaction> txs) {
        Map<String, BigDecimal> totals = new TreeMap<>();
        for (Transaction t : txs) {
            String key = YearMonth.from(t.getTransactionDate()) + " | " + t.getType();
            totals.merge(key + " | ALL", t.getAmount(), BigDecimal::add);
            totals.merge(key + " | " + categoryName(t), t.getAmount(), BigDecimal::add);
        }
        return totals.isEmpty() ? "None" : totals.entrySet().stream()
                .map(e -> e.getKey() + " | LKR " + e.getValue())
                .collect(Collectors.joining("\n"));
    }

    private static String list(List<Transaction> txs) {
        return txs.isEmpty() ? "No transactions." : txs.stream()
                .limit(MAX_PROMPT_TRANSACTIONS)
                .map(t -> "%s | %s | LKR %s | %s [%s]".formatted(t.getTransactionDate(), t.getType(),
                        t.getAmount(), t.getDescription(), categoryName(t)))
                .collect(Collectors.joining("\n"));
    }

    private List<String> categoryNames(String email, Transaction.Type type) {
        return categoryService.getAll(email).stream()
                .filter(c -> type == null || c.type() == type)
                .map(CategoryResponse::name)
                .toList();
    }

    private static String categoryName(Transaction t) {
        return t.getCategory() != null ? t.getCategory().getName() : "Uncategorized";
    }
}
