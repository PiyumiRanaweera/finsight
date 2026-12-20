package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.RecurringRequest;
import com.piyumi.finsight_backend.dto.RecurringResponse;
import com.piyumi.finsight_backend.service.RecurringTransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recurring")
@RequiredArgsConstructor
public class RecurringTransactionController {

    private final RecurringTransactionService recurringService;

    @GetMapping
    public List<RecurringResponse> getAll(Authentication auth) {
        return recurringService.getAll(auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringResponse create(Authentication auth, @Valid @RequestBody RecurringRequest request) {
        return recurringService.create(auth.getName(), request);
    }

    @PutMapping("/{id}")
    public RecurringResponse update(Authentication auth, @PathVariable Long id,
                                    @Valid @RequestBody RecurringRequest request) {
        return recurringService.update(auth.getName(), id, request);
    }

    @PostMapping("/{id}/pause")
    public RecurringResponse pause(Authentication auth, @PathVariable Long id) {
        return recurringService.setActive(auth.getName(), id, false);
    }

    @PostMapping("/{id}/resume")
    public RecurringResponse resume(Authentication auth, @PathVariable Long id) {
        return recurringService.setActive(auth.getName(), id, true);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        recurringService.delete(auth.getName(), id);
    }
}
