package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.RecurringRequest;
import com.piyumi.finsight_backend.dto.RecurringResponse;
import com.piyumi.finsight_backend.entity.Account;
import com.piyumi.finsight_backend.entity.Category;
import com.piyumi.finsight_backend.entity.RecurringTransaction;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.repository.RecurringTransactionRepository;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecurringTransactionService {

    private final RecurringTransactionRepository recurringRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final AccountService accountService;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public List<RecurringResponse> getAll(String email) {
        return recurringRepository.findByUserEmailOrderByNextDateAscIdAsc(email).stream()
                .map(this::toResponse).toList();
    }

    @Transactional
    public RecurringResponse create(String email, RecurringRequest request) {
        if (request.nextDate() == null) throw badRequest("Choose a start date");
        RecurringTransaction recurring = RecurringTransaction.builder()
                .user(userRepository.findByEmail(email).orElseThrow())
                .active(true)
                .build();
        apply(email, recurring, request);
        recurringRepository.save(recurring);
        catchUp(recurring);
        return toResponse(recurring);
    }

    @Transactional
    public RecurringResponse update(String email, Long id, RecurringRequest request) {
        RecurringTransaction recurring = lockOwned(email, id);
        catchUp(recurring); // dates already reached keep the old details
        boolean wasFinished = recurring.isFinished();
        apply(email, recurring, request);
        if (wasFinished) skipMissed(recurring);
        catchUp(recurring);
        return toResponse(recurring);
    }

    /** Dates that pass while paused are skipped, not added later. */
    @Transactional
    public RecurringResponse setActive(String email, Long id, boolean active) {
        RecurringTransaction recurring = lockOwned(email, id);
        catchUp(recurring);
        if (active && !recurring.isActive()) skipMissed(recurring);
        recurring.setActive(active);
        catchUp(recurring);
        return toResponse(recurring);
    }

    /** Transactions it has already added stay. */
    @Transactional
    public void delete(String email, Long id) {
        recurringRepository.delete(lockOwned(email, id));
    }

    @Transactional
    public void addDue(Long id) {
        recurringRepository.lockById(id).ifPresent(this::catchUp);
    }

    /** Adds every date reached since the last run, which may be several if the server was off. */
    private void catchUp(RecurringTransaction r) {
        LocalDate today = LocalDate.now(clock);
        while (r.isDue(today)) {
            transactionRepository.save(Transaction.builder()
                    .amount(r.getAmount())
                    .type(r.getType())
                    .description(r.getDescription())
                    .transactionDate(r.getNextDate())
                    .category(r.getCategory())
                    .account(r.getAccount())
                    .user(r.getUser())
                    .build());
            if (r.getRemaining() != null) r.setRemaining(r.getRemaining() - 1);
            r.moveToNextDate();
            events.publishEvent(new SpendingChanged(r.getUser().getEmail()));
        }
    }

    private void skipMissed(RecurringTransaction r) {
        LocalDate today = LocalDate.now(clock);
        while (r.getNextDate().isBefore(today)) r.moveToNextDate();
    }

    private void apply(String email, RecurringTransaction r, RecurringRequest request) {
        LocalDate start = request.nextDate();
        if (start != null && start.isBefore(LocalDate.now(clock))) throw badRequest("The date can't be in the past");
        // A new frequency counts from the date that was coming up
        if (start == null && r.getFrequency() != request.frequency()) start = r.getNextDate();

        r.setAmount(request.amount());
        r.setType(request.type());
        r.setDescription(request.description());
        r.setFrequency(request.frequency());
        r.setRemaining(request.remaining());
        r.setCategory(categoryService.resolve(email, request.categoryId()));
        r.setAccount(accountService.resolve(email, request.accountId()));
        if (start != null) r.startOn(start);
    }

    private RecurringTransaction lockOwned(String email, Long id) {
        return recurringRepository.lockByIdAndUserEmail(id, email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Recurring transaction not found"));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private RecurringResponse toResponse(RecurringTransaction r) {
        Category category = r.getCategory();
        Account account = r.getAccount();
        return new RecurringResponse(r.getId(), r.getAmount(), r.getType(), r.getDescription(), r.getFrequency(),
                r.getNextDate(), r.getRemaining(), r.isActive(),
                category != null ? category.getId() : null,
                category != null ? category.getName() : null,
                category != null ? category.getIcon() : null,
                account != null ? account.getId() : null,
                account != null ? account.getName() : null);
    }
}
