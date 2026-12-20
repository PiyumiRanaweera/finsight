package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.entity.Transaction.Type;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvParserTest {

    @Test
    void signedAmounts() {
        var result = CsvParser.parse("""
                Date,Description,Amount
                2026-03-01,Salary,"150,000.00"
                2026-03-02,Keells,-4500.50
                2026-03-03,Fee,(25.00)
                """);

        assertThat(result.rows()).extracting(CsvParser.Row::type)
                .containsExactly(Type.INCOME, Type.EXPENSE, Type.EXPENSE);
        assertThat(result.rows().get(0).amount()).isEqualByComparingTo("150000");
        assertThat(result.rows().get(2).amount()).isEqualByComparingTo("25");
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void unsignedAmounts_areExpensesWithAWarning() {
        var result = CsvParser.parse("""
                Date,Description,Amount
                2026-03-01,Keells,4500
                2026-03-02,Uber,600
                """);

        assertThat(result.rows()).extracting(CsvParser.Row::type).containsOnly(Type.EXPENSE);
        assertThat(result.warnings()).hasSize(1);
    }

    @Test
    void separateDebitAndCreditColumns_afterAccountDetails() {
        var result = CsvParser.parse("""
                Account No,12345

                Transaction Date,Value Date,Particulars,Debit,Credit,Balance
                01/03/2026,02/03/2026,Salary,,"150,000.00","150,000.00"
                25/03/2026,25/03/2026,Rent,50000.00,,"100,000.00"
                ,,Closing balance,,,"100,000.00"
                """);

        assertThat(result.rows()).extracting(CsvParser.Row::type).containsExactly(Type.INCOME, Type.EXPENSE);
        assertThat(result.rows().get(0).date()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(result.skipped()).isEqualTo(1);
    }

    @Test
    void debitCreditMarkers() {
        assertThat(CsvParser.parse("Date,Details,Amount,Dr/Cr\n2026-03-01,Rent,500,DR\n2026-03-02,Pay,900,CR\n").rows())
                .extracting(CsvParser.Row::type).containsExactly(Type.EXPENSE, Type.INCOME);
        assertThat(CsvParser.parse("Date,Details,Amount\n2026-03-01,Rent,500.00 DR\n2026-03-02,Pay,900.00CR\n").rows())
                .extracting(CsvParser.Row::type).containsExactly(Type.EXPENSE, Type.INCOME);
    }

    @Test
    void dateOrder_isDecidedOnceForTheWholeFile() {
        // 03/04 alone is ambiguous; 03/25 shows the file is month-first
        var result = CsvParser.parse("Date,Description,Amount\n03/04/2026,A,-1\n03/25/2026,B,-1\n");

        assertThat(result.rows()).extracting(CsvParser.Row::date)
                .containsExactly(LocalDate.of(2026, 3, 4), LocalDate.of(2026, 3, 25));
    }

    @Test
    void impossibleDatesAreSkippedNotAdjusted() {
        var result = CsvParser.parse("Date,Description,Amount\n31/02/2026,A,-1\n28/02/2026,B,-1\n");

        assertThat(result.rows()).hasSize(1);
        assertThat(result.skipped()).isEqualTo(1);
    }

    @Test
    void missingColumnsExplainWhatIsNeeded() {
        assertThatThrownBy(() -> CsvParser.parse("foo,bar\n1,2\n"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("header row");
    }
}
