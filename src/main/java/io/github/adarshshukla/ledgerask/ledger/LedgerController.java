package io.github.adarshshukla.ledgerask.ledger;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import io.github.adarshshukla.ledgerask.ledger.LedgerService.AccountView;
import io.github.adarshshukla.ledgerask.ledger.LedgerService.SearchResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The same lookups as plain REST endpoints, with no AI involved. */
@RestController
@Tag(name = "Ledger", description = "The logged-in customer's money")
class LedgerController {

    private final LedgerService ledger;
    private final Clock clock;

    LedgerController(LedgerService ledger, Clock clock) {
        this.ledger = ledger;
        this.clock = clock;
    }

    @Operation(summary = "The logged-in username")
    @GetMapping("/api/me")
    Me me(Principal customer) {
        return new Me(customer.getName());
    }

    @Operation(summary = "Account balances")
    @GetMapping("/api/accounts")
    List<AccountView> accounts(Principal customer) {
        return ledger.accounts(customer.getName());
    }

    @Operation(summary = "Newest transactions that match every filter given, at most 50")
    @GetMapping("/api/transactions")
    SearchResult transactions(Principal customer,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) Direction direction,
            @RequestParam(required = false) String merchant,
            @RequestParam(required = false) BigDecimal minAmount) {
        return ledger.search(customer.getName(),
                new TransactionFilter(from, to, category, direction, merchant, minAmount));
    }

    /** Without a month, shows last month, because this month is usually only part-way through. */
    @Operation(summary = "Spending per category for one month (default: last month)")
    @GetMapping("/api/spending")
    Spending spending(Principal customer, @RequestParam(required = false) YearMonth month) {
        var latest = YearMonth.now(clock);
        var shown = month == null ? latest.minusMonths(1) : month;
        return new Spending(shown, latest, ledger.spendingByCategory(customer.getName(), shown));
    }

    record Me(String username) {
    }

    /** {@code latest} is the current month, so the page knows where to stop. */
    record Spending(YearMonth month, YearMonth latest, List<CategoryTotal> categories) {
    }

    @ExceptionHandler
    ProblemDetail badFilter(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
