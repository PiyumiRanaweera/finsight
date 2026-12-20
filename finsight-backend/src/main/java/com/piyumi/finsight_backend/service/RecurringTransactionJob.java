package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.repository.RecurringTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class RecurringTransactionJob {

    private static final Logger log = LoggerFactory.getLogger(RecurringTransactionJob.class);

    private final RecurringTransactionRepository recurringRepository;
    private final RecurringTransactionService recurringService;
    private final Clock clock;

    /** Also runs at start-up. The interval is how long after midnight today's entries may take to appear. */
    @Scheduled(fixedDelayString = "${app.recurring.interval-minutes}", timeUnit = TimeUnit.MINUTES)
    public void addDueTransactions() {
        for (Long id : recurringRepository.findDueIds(LocalDate.now(clock))) {
            try {
                recurringService.addDue(id);
            } catch (RuntimeException e) {
                log.error("Could not add recurring transaction {}", id, e); // the others must still run
            }
        }
    }
}
