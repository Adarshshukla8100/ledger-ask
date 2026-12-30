package io.github.adarshshukla.ledgerask.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only view of a customer's money. All lookups and all arithmetic happen here, never in the AI. */
@Service
@Transactional(readOnly = true)
public class LedgerService {

    public static final int MAX_ROWS = 50;

    private final AccountRepository accounts;
    private final LedgerTransactionRepository transactions;

    LedgerService(AccountRepository accounts, LedgerTransactionRepository transactions) {
        this.accounts = accounts;
        this.transactions = transactions;
    }

    public List<AccountView> accounts(String username) {
        return accounts.findByCustomerUsernameOrderByName(username).stream()
                .map(a -> new AccountView(a.getName(), a.getBalance()))
                .toList();
    }

    /** The newest matches, capped at {@link #MAX_ROWS}, plus the count of everything that matched. */
    public SearchResult search(String username, TransactionFilter f) {
        return find(username, f, PageRequest.of(0, MAX_ROWS));
    }

    /** Every match, for a download. */
    public List<TransactionView> all(String username, TransactionFilter f) {
        return find(username, f, Pageable.unpaged()).transactions();
    }

    private SearchResult find(String username, TransactionFilter f, Pageable rows) {
        var page = transactions.search(username, f.from(), f.to(), f.category(), f.direction(), f.merchant(),
                f.minAmount(), rows);
        return new SearchResult(page.getTotalElements(), page.stream()
                .map(t -> new TransactionView(t.getBookedOn(), t.getMerchant(), t.getCategory(), t.getDirection(),
                        t.getAmount()))
                .toList());
    }

    /** Money spent, so only DEBIT transactions count, whatever direction the filter asks for. */
    public BigDecimal totalSpent(String username, TransactionFilter f) {
        return total(username, f, Direction.DEBIT);
    }

    /** Money in and money out over every match, not only the rows a search shows. */
    public Totals totals(String username, TransactionFilter f) {
        return new Totals(total(username, f, Direction.CREDIT), total(username, f, Direction.DEBIT));
    }

    private BigDecimal total(String username, TransactionFilter f, Direction direction) {
        return transactions.total(username, f.from(), f.to(), f.category(), direction, f.merchant(),
                f.minAmount()).setScale(2);
    }

    /** Money spent in one month, biggest category first. Categories with no spending are left out. */
    public List<CategoryTotal> spendingByCategory(String username, YearMonth month) {
        return transactions.totalsByCategory(username, month.atDay(1), month.atEndOfMonth(), Direction.DEBIT);
    }

    public record AccountView(String name, BigDecimal balance) {
    }

    public record TransactionView(LocalDate date, String merchant, Category category, Direction direction,
            BigDecimal amount) {
    }

    public record Totals(BigDecimal in, BigDecimal out) {
    }

    public record SearchResult(long matches, List<TransactionView> transactions) {
    }
}
