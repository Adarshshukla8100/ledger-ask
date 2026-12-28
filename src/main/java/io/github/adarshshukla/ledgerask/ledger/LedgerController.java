package io.github.adarshshukla.ledgerask.ledger;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

import io.github.adarshshukla.ledgerask.ledger.LedgerService.AccountView;
import io.github.adarshshukla.ledgerask.ledger.LedgerService.SearchResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The same lookups as plain REST endpoints, with no AI involved. */
@RestController
class LedgerController {

    private final LedgerService ledger;

    LedgerController(LedgerService ledger) {
        this.ledger = ledger;
    }

    @GetMapping("/api/accounts")
    List<AccountView> accounts(Principal customer) {
        return ledger.accounts(customer.getName());
    }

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

    @ExceptionHandler
    ProblemDetail badFilter(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
