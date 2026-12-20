package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.AccountRequest;
import com.piyumi.finsight_backend.dto.AccountResponse;
import com.piyumi.finsight_backend.entity.Account;
import com.piyumi.finsight_backend.repository.AccountRepository;
import com.piyumi.finsight_backend.repository.TransferRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    /** Balances as of today: entries dated in the future don't count yet. */
    public List<AccountResponse> getAll(String email) {
        LocalDate today = LocalDate.now(clock);
        Map<Long, BigDecimal> moved = new HashMap<>();
        Stream.of(accountRepository.transactionTotals(email, today),
                        accountRepository.transfersIn(email, today),
                        accountRepository.transfersOut(email, today))
                .flatMap(List::stream)
                .forEach(m -> moved.merge(m.accountId(), m.total(), BigDecimal::add));
        return accountRepository.findByUserEmailOrderById(email).stream()
                .map(a -> new AccountResponse(a.getId(), a.getName(), a.getType(), a.getOpeningBalance(),
                        a.getOpeningBalance().add(moved.getOrDefault(a.getId(), BigDecimal.ZERO))))
                .toList();
    }

    public void create(String email, AccountRequest request) {
        requireFreeName(email, request.name());
        accountRepository.save(Account.builder()
                .name(request.name())
                .type(request.type())
                .openingBalance(request.openingBalance())
                .user(userRepository.findByEmail(email).orElseThrow())
                .build());
    }

    public void update(String email, Long id, AccountRequest request) {
        Account account = findOwned(email, id);
        if (!account.getName().equals(request.name())) requireFreeName(email, request.name());
        account.setName(request.name());
        account.setType(request.type());
        account.setOpeningBalance(request.openingBalance());
        accountRepository.save(account);
    }

    /** Its transactions and transfers stay, without this account (the database clears the links). */
    @Transactional
    public void delete(String email, Long id) {
        findOwned(email, id);
        transferRepository.deleteOnlyTouching(id);
        accountRepository.deleteById(id);
    }

    /** The account a request refers to, or null when it names none. */
    Account resolve(String email, Long id) {
        if (id == null) return null;
        return accountRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid account"));
    }

    private Account findOwned(String email, Long id) {
        return accountRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private void requireFreeName(String email, String name) {
        if (accountRepository.existsByNameAndUserEmail(name, email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have an account with this name");
        }
    }
}
