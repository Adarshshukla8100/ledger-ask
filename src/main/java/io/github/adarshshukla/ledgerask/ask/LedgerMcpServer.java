package io.github.adarshshukla.ledgerask.ask;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

import io.github.adarshshukla.ledgerask.audit.AuditLog;
import io.github.adarshshukla.ledgerask.ledger.Category;
import io.github.adarshshukla.ledgerask.ledger.Direction;
import io.github.adarshshukla.ledgerask.ledger.LedgerService;
import io.github.adarshshukla.ledgerask.ledger.LedgerService.AccountView;
import io.github.adarshshukla.ledgerask.ledger.LedgerService.SearchResult;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Offers the same lookups as {@link LedgerTools} to other AI apps, using the Model Context Protocol (MCP).
 * The customer always comes from the login on the request, never from the AI.
 */
@Component
class LedgerMcpServer {

    private final LedgerService ledger;
    private final AuditLog audit;

    LedgerMcpServer(LedgerService ledger, AuditLog audit) {
        this.ledger = ledger;
        this.audit = audit;
    }

    @McpTool(description = "Who the logged-in customer is, and the balance of each of their accounts, in Indian rupees.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public Balances accountBalances() {
        return new Balances(customer(), audited("accountBalances", LedgerTools::accountBalances));
    }

    /** Names the customer so the AI can't mistake these balances for someone else's. */
    public record Balances(String customer, List<AccountView> accounts) {
    }

    @McpTool(description = """
            Exact total the customer spent, in Indian rupees. Use this for any "how much did I spend" question \
            instead of adding up transactions yourself.""",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public BigDecimal totalSpent(
            @McpToolParam(required = false, description = "First day to include, YYYY-MM-DD") LocalDate from,
            @McpToolParam(required = false, description = "Last day to include, YYYY-MM-DD") LocalDate to,
            @McpToolParam(required = false, description = "Kind of spending") Category category,
            @McpToolParam(required = false, description = "Part of the merchant's name") String merchant) {
        return audited("totalSpent", tools -> tools.totalSpent(from, to, category, merchant));
    }

    @McpTool(description = """
            List the customer's transactions, newest first. DEBIT is money spent, CREDIT is money received. \
            At most 50 are returned; "matches" is the full count, so say so when it is higher.""",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public SearchResult findTransactions(
            @McpToolParam(required = false, description = "First day to include, YYYY-MM-DD") LocalDate from,
            @McpToolParam(required = false, description = "Last day to include, YYYY-MM-DD") LocalDate to,
            @McpToolParam(required = false, description = "Kind of transaction") Category category,
            @McpToolParam(required = false, description = "Money spent or received") Direction direction,
            @McpToolParam(required = false, description = "Part of the merchant's name") String merchant,
            @McpToolParam(required = false, description = "Smallest amount to include, in rupees") BigDecimal minAmount) {
        return audited("findTransactions",
                tools -> tools.findTransactions(from, to, category, direction, merchant, minAmount));
    }

    private static String customer() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private <T> T audited(String name, Function<LedgerTools, T> lookup) {
        var username = customer();
        var tools = new LedgerTools(username, ledger);
        var outcome = "FAILED";
        try {
            var result = lookup.apply(tools);
            outcome = "ANSWERED";
            return result;
        }
        finally {
            audit.record(username, "Another AI app called " + name, "mcp", tools.lookups().toString(), outcome);
        }
    }
}
