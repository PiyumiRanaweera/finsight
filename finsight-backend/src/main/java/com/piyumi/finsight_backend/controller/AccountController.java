package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.AccountRequest;
import com.piyumi.finsight_backend.dto.AccountResponse;
import com.piyumi.finsight_backend.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public List<AccountResponse> getAll(Authentication auth) {
        return accountService.getAll(auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(Authentication auth, @Valid @RequestBody AccountRequest request) {
        accountService.create(auth.getName(), request);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(Authentication auth, @PathVariable Long id, @Valid @RequestBody AccountRequest request) {
        accountService.update(auth.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        accountService.delete(auth.getName(), id);
    }
}
