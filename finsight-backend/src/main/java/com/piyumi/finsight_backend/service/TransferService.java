package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.TransferRequest;
import com.piyumi.finsight_backend.dto.TransferResponse;
import com.piyumi.finsight_backend.entity.Account;
import com.piyumi.finsight_backend.entity.Transfer;
import com.piyumi.finsight_backend.repository.TransferRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final TransferRepository transferRepository;
    private final UserRepository userRepository;
    private final AccountService accountService;

    public List<TransferResponse> getAll(String email, Integer year, Integer month) {
        List<Transfer> transfers;
        if (year != null && month != null) {
            YearMonth ym = YearMonth.of(year, month);
            transfers = transferRepository.findByUserEmailAndTransferDateBetweenOrderByTransferDateDescIdDesc(
                    email, ym.atDay(1), ym.atEndOfMonth());
        } else {
            transfers = transferRepository.findByUserEmailOrderByTransferDateDescIdDesc(email);
        }
        return transfers.stream().map(this::toResponse).toList();
    }

    public TransferResponse create(String email, TransferRequest request) {
        if (request.fromAccountId() == null || request.toAccountId() == null) throw badRequest("Choose both accounts");
        Transfer transfer = Transfer.builder().user(userRepository.findByEmail(email).orElseThrow()).build();
        return save(email, transfer, request);
    }

    public TransferResponse update(String email, Long id, TransferRequest request) {
        Transfer transfer = findOwned(email, id);
        if (request.fromAccountId() == null && transfer.getFromAccount() != null
                || request.toAccountId() == null && transfer.getToAccount() != null) {
            throw badRequest("Choose both accounts");
        }
        return save(email, transfer, request);
    }

    public void delete(String email, Long id) {
        transferRepository.delete(findOwned(email, id));
    }

    private TransferResponse save(String email, Transfer transfer, TransferRequest request) {
        if (Objects.equals(request.fromAccountId(), request.toAccountId())) {
            throw badRequest("Choose two different accounts");
        }
        transfer.setFromAccount(accountService.resolve(email, request.fromAccountId()));
        transfer.setToAccount(accountService.resolve(email, request.toAccountId()));
        transfer.setAmount(request.amount());
        transfer.setTransferDate(request.transferDate());
        transfer.setNote(request.note());
        transferRepository.save(transfer);
        return toResponse(transfer);
    }

    private Transfer findOwned(String email, Long id) {
        return transferRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transfer not found"));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private TransferResponse toResponse(Transfer t) {
        Account from = t.getFromAccount();
        Account to = t.getToAccount();
        return new TransferResponse(t.getId(), t.getAmount(), t.getTransferDate(),
                from != null ? from.getId() : null, from != null ? from.getName() : null,
                to != null ? to.getId() : null, to != null ? to.getName() : null, t.getNote());
    }
}
