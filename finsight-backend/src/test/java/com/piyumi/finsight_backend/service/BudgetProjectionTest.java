package com.piyumi.finsight_backend.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetProjectionTest {

    private static BigDecimal project(String limit, int day, String... amounts) {
        return BudgetService.project(List.of(amounts).stream().map(BigDecimal::new).toList(),
                new BigDecimal(limit), day, 30);
    }

    @Test
    void everydaySpendingIsExtrapolated() {
        assertThat(project("20000", 15, "2000", "3000")).isEqualByComparingTo("10000");
    }

    @Test
    void rentOnTheFirstIsNotMultiplied() {
        assertThat(project("50000", 1, "50000")).isEqualByComparingTo("50000");
    }

    @Test
    void firstDaysAssumeAWeekHasPassed() {
        assertThat(project("20000", 1, "700")).isEqualByComparingTo("3000");
    }

    @Test
    void noSpendingProjectsToZero() {
        assertThat(project("20000", 10)).isEqualByComparingTo("0");
    }
}
