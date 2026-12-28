package io.github.adarshshukla.ledgerask.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;

/** What to look for. Any field may be null, meaning "don't filter on this". */
public record TransactionFilter(LocalDate from, LocalDate to, Category category, Direction direction,
        String merchant, BigDecimal minAmount) {

    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

    public TransactionFilter {
        from = from == null ? EARLIEST : from;
        to = to == null ? LATEST : to;
        merchant = merchant == null || merchant.isBlank() ? null : merchant.strip();
        minAmount = minAmount == null ? BigDecimal.ZERO : minAmount;
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' date must not be after 'to' date");
        }
    }
}
