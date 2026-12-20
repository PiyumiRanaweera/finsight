package com.piyumi.finsight_backend.service;

import com.opencsv.CSVReader;
import com.piyumi.finsight_backend.entity.Transaction;

import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads bank statement exports. Understands a signed amount column, an amount with a
 * DR/CR marker (in its own column or after the number), and separate debit and credit columns.
 */
final class CsvParser {

    record Row(LocalDate date, String description, BigDecimal amount, Transaction.Type type) {}

    record Result(List<Row> rows, int skipped, List<String> warnings) {}

    // Day-first comes before month-first because that's how Sri Lankan banks write dates
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            format("uuuu-M-d"), format("uuuu/M/d"),
            format("d/M/uuuu"), format("M/d/uuuu"),
            format("d-M-uuuu"), format("d.M.uuuu"),
            format("d-MMM-uuuu"), format("d MMM uuuu"));

    // Bank exports often start with account details, so the header may not be the first line
    private static final int HEADER_SEARCH_LINES = 25;

    private record Columns(int date, int description, int amount, int debit, int credit, int marker) {}

    private CsvParser() {}

    static Result parse(String csv) {
        List<String[]> lines;
        try (CSVReader reader = new CSVReader(new StringReader(csv))) {
            lines = reader.readAll();
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not parse CSV file", e);
        }

        int headerLine = -1;
        Columns cols = null;
        for (int i = 0; i < Math.min(lines.size(), HEADER_SEARCH_LINES) && cols == null; i++) {
            cols = findColumns(lines.get(i));
            headerLine = i;
        }
        if (cols == null) {
            throw new IllegalArgumentException("Couldn't find the columns. The file needs a header row with "
                    + "a date, a description, and either an amount or debit and credit columns.");
        }

        List<String[]> data = lines.subList(headerLine + 1, lines.size()).stream()
                .filter(CsvParser::hasContent).toList();
        DateTimeFormatter dateFormat = pickDateFormat(data, cols.date());

        List<Row> rows = new ArrayList<>();
        boolean directionKnown = cols.amount() == -1;
        int skipped = 0;
        for (String[] line : data) {
            Row row = null;
            try {
                row = readRow(line, cols, dateFormat);
            } catch (DateTimeParseException | NumberFormatException e) {
                // totals, opening balances and footers: reported as skipped
            }
            if (row == null) {
                skipped++;
                continue;
            }
            rows.add(row);
            if (cols.amount() != -1 && hasDirection(line, cols)) directionKnown = true;
        }

        List<String> warnings = new ArrayList<>();
        if (!rows.isEmpty() && !directionKnown) {
            // Nothing in the file separates money in from money out. Most rows on a statement are
            // spending, and guessing "income" would inflate the balance.
            rows.replaceAll(r -> new Row(r.date(), r.description(), r.amount(), Transaction.Type.EXPENSE));
            warnings.add("This file doesn't say which rows are income, so all of them are marked as expenses. "
                    + "Please correct any income before importing.");
        }
        return new Result(rows, skipped, warnings);
    }

    private static Columns findColumns(String[] header) {
        int date = -1, description = -1, amount = -1, debit = -1, credit = -1, marker = -1;
        for (int i = 0; i < header.length; i++) {
            String h = header[i].replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
            boolean mentionsDebit = h.contains("debit") || h.contains("withdraw") || h.contains("paid out")
                    || h.matches("dr\\.?");
            boolean mentionsCredit = h.contains("credit") || h.contains("deposit") || h.contains("paid in")
                    || h.matches("cr\\.?");

            if (h.contains("date")) {
                if (date == -1) date = i; // "Transaction Date" normally precedes "Value Date"
            } else if ((mentionsDebit && mentionsCredit) || h.equals("type") || h.equals("transaction type")
                    || h.matches("dr\\.?\\s*/\\s*cr\\.?")) {
                marker = i;
            } else if (mentionsDebit) {
                debit = i;
            } else if (mentionsCredit) {
                credit = i;
            } else if (h.contains("desc") || h.contains("detail") || h.contains("narration")
                    || h.contains("particular")) {
                if (description == -1) description = i;
            } else if (h.contains("amount") || h.equals("value")) {
                if (amount == -1) amount = i;
            }
        }
        if (date == -1 || description == -1) return null;
        if (debit != -1 && credit != -1) return new Columns(date, description, -1, debit, credit, -1);
        if (amount != -1) return new Columns(date, description, amount, -1, -1, marker);
        return null;
    }

    private static Row readRow(String[] line, Columns cols, DateTimeFormatter dateFormat) {
        String description = cell(line, cols.description());
        if (description.isEmpty()) return null;
        if (description.length() > 255) description = description.substring(0, 255);
        LocalDate date = LocalDate.parse(cell(line, cols.date()), dateFormat);

        BigDecimal signed; // negative = money out
        if (cols.amount() == -1) {
            signed = number(cell(line, cols.credit())).abs().subtract(number(cell(line, cols.debit())).abs());
        } else {
            signed = number(cell(line, cols.amount()));
            int direction = markerDirection(line, cols);
            if (direction != 0) signed = signed.abs().multiply(BigDecimal.valueOf(direction));
        }
        signed = signed.setScale(2, RoundingMode.HALF_UP);
        if (signed.signum() == 0 || signed.precision() > 12) return null;
        return new Row(date, description, signed.abs(),
                signed.signum() < 0 ? Transaction.Type.EXPENSE : Transaction.Type.INCOME);
    }

    private static boolean hasDirection(String[] line, Columns cols) {
        return markerDirection(line, cols) != 0 || number(cell(line, cols.amount())).signum() < 0;
    }

    /** -1 for money out, 1 for money in, 0 when the row doesn't say. */
    private static int markerDirection(String[] line, Columns cols) {
        String marker = cols.marker() != -1 ? cell(line, cols.marker()) : "";
        String text = (marker + " " + cell(line, cols.amount())).toUpperCase(Locale.ROOT);
        if (text.matches(".*(\\bDR\\b|\\dDR\\b|DEBIT|WITHDRAW|EXPENSE).*")) return -1;
        if (text.matches(".*(\\bCR\\b|\\dCR\\b|CREDIT|DEPOSIT|INCOME).*")) return 1;
        return 0;
    }

    private static BigDecimal number(String raw) {
        if (raw.isEmpty() || raw.equals("-")) return BigDecimal.ZERO;
        String text = raw.toUpperCase(Locale.ROOT)
                .replaceAll("LKR|RS\\.?|CR\\.?|DR\\.?|[,\\s]", "");
        boolean negative = text.startsWith("-") || text.endsWith("-")
                || (text.startsWith("(") && text.endsWith(")"));
        BigDecimal value = new BigDecimal(text.replaceAll("[()+-]", ""));
        return negative ? value.negate() : value;
    }

    /** One format for the whole file, so 03/04 and 25/04 are never read in different orders. */
    private static DateTimeFormatter pickDateFormat(List<String[]> data, int dateCol) {
        DateTimeFormatter best = DATE_FORMATS.get(0);
        long bestCount = 0;
        for (DateTimeFormatter format : DATE_FORMATS) {
            long count = data.stream().filter(line -> {
                try {
                    LocalDate.parse(cell(line, dateCol), format);
                    return true;
                } catch (DateTimeParseException e) {
                    return false;
                }
            }).count();
            if (count > bestCount) {
                best = format;
                bestCount = count;
            }
        }
        return best;
    }

    private static DateTimeFormatter format(String pattern) {
        return new DateTimeFormatterBuilder().parseCaseInsensitive()
                .appendPattern(pattern).toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }

    private static String cell(String[] line, int index) {
        return index < line.length ? line[index].trim() : "";
    }

    private static boolean hasContent(String[] line) {
        for (String value : line) if (!value.isBlank()) return true;
        return false;
    }
}
