package io.github.adarshshukla.ledgerask.ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.github.adarshshukla.ledgerask.ledger.LedgerService.TransactionView;
import org.junit.jupiter.api.Test;

class CsvRowTests {

    @Test
    void merchantNamesCannotBreakTheFileOrRunAsFormulas() {
        assertEquals("2026-02-14,\"A \"\"B\"\", C\",FOOD,DEBIT,10.00\r\n", row("A \"B\", C"));
        assertEquals("2026-02-14,\"'=1+1\",FOOD,DEBIT,10.00\r\n", row("=1+1"));
    }

    private static String row(String merchant) {
        return LedgerController.csvRow(new TransactionView(LocalDate.of(2026, 2, 14), merchant, Category.FOOD,
                Direction.DEBIT, new BigDecimal("10.00")));
    }
}
