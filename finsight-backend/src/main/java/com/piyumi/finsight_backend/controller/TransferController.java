package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.TransferRequest;
import com.piyumi.finsight_backend.dto.TransferResponse;
import com.piyumi.finsight_backend.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @GetMapping
    public List<TransferResponse> getAll(Authentication auth,
                                         @RequestParam(required = false) Integer year,
                                         @RequestParam(required = false) Integer month) {
        return transferService.getAll(auth.getName(), year, month);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse create(Authentication auth, @Valid @RequestBody TransferRequest request) {
        return transferService.create(auth.getName(), request);
    }

    @PutMapping("/{id}")
    public TransferResponse update(Authentication auth, @PathVariable Long id,
                                   @Valid @RequestBody TransferRequest request) {
        return transferService.update(auth.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        transferService.delete(auth.getName(), id);
    }
}
