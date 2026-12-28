package io.github.adarshshukla.ledgerask.ask;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import io.github.adarshshukla.ledgerask.ledger.Category;
import io.github.adarshshukla.ledgerask.ledger.Direction;
import io.github.adarshshukla.ledgerask.ledger.LedgerService;
import io.github.adarshshukla.ledgerask.ledger.LedgerService.AccountView;
import io.github.adarshshukla.ledgerask.ledger.LedgerService.SearchResult;
import io.github.adarshshukla.ledgerask.ledger.TransactionFilter;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * The only things the AI can do. A new instance is made for each question and is tied to the logged-in customer.
 * There is deliberately no "customer" parameter, so no wording of a question can reach someone else's data.
 */
public class LedgerTools {

    private final String username;
    private final LedgerService ledger;
    private final List<Lookup> lookups = new ArrayList<>();

    LedgerTools(String username, LedgerService ledger) {
        this.username = username;
        this.ledger = ledger;
    }

    @Tool(description = "Current balance of each of the customer's accounts, in Indian rupees.")
    public List<AccountView> accountBalances() {
        var result = ledger.accounts(username);
        record("accountBalances", "", result.size() + " account(s)");
        return result;
    }

    @Tool(description = """
            Exact total the customer spent, in Indian rupees. Use this for any "how much did I spend" question \
            instead of adding up transactions yourself.""")
    public BigDecimal totalSpent(
            @ToolParam(required = false, description = "First day to include, YYYY-MM-DD") LocalDate from,
            @ToolParam(required = false, description = "Last day to include, YYYY-MM-DD") LocalDate to,
            @ToolParam(required = false) Category category,
            @ToolParam(required = false, description = "Part of the merchant's name") String merchant) {
        var result = ledger.totalSpent(username, new TransactionFilter(from, to, category, null, merchant, null));
        record("totalSpent", describe(from, to, category, null, merchant, null), "INR " + result);
        return result;
    }

    @Tool(description = """
            List the customer's transactions, newest first. DEBIT is money spent, CREDIT is money received. \
            At most 50 are returned; "matches" is the full count, so say so when it is higher.""")
    public SearchResult findTransactions(
            @ToolParam(required = false, description = "First day to include, YYYY-MM-DD") LocalDate from,
            @ToolParam(required = false, description = "Last day to include, YYYY-MM-DD") LocalDate to,
            @ToolParam(required = false) Category category,
            @ToolParam(required = false) Direction direction,
            @ToolParam(required = false, description = "Part of the merchant's name") String merchant,
            @ToolParam(required = false, description = "Smallest amount to include, in rupees") BigDecimal minAmount) {
        var result = ledger.search(username,
                new TransactionFilter(from, to, category, direction, merchant, minAmount));
        record("findTransactions", describe(from, to, category, direction, merchant, minAmount),
                result.matches() + " match(es)");
        return result;
    }

    /** What was looked up for this question, in order. */
    List<Lookup> lookups() {
        return List.copyOf(lookups);
    }

    private void record(String name, String filter, String result) {
        lookups.add(new Lookup(name, filter, result));
    }

    private static String describe(LocalDate from, LocalDate to, Category category, Direction direction,
            String merchant, BigDecimal minAmount) {
        var parts = new StringJoiner(", ");
        add(parts, "from", from);
        add(parts, "to", to);
        add(parts, "category", category);
        add(parts, "direction", direction);
        add(parts, "merchant", merchant);
        add(parts, "minAmount", minAmount);
        return parts.toString();
    }

    private static void add(StringJoiner parts, String name, Object value) {
        if (value != null) {
            parts.add(name + "=" + value);
        }
    }

    /** One call the assistant made and the figure Java returned, so the customer can check the answer. */
    public record Lookup(String name, String filter, String result) {

        @Override
        public String toString() {
            return name + "(" + filter + ") -> " + result;
        }
    }
}
