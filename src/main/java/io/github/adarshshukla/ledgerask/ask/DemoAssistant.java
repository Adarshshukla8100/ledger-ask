package io.github.adarshshukla.ledgerask.ask;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import io.github.adarshshukla.ledgerask.ledger.Category;
import io.github.adarshshukla.ledgerask.ledger.Direction;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Simple keyword matching, not AI. It lets anyone run the project, and its tests, without an API key. */
@Component
@Profile("!claude")
class DemoAssistant implements Assistant {

    private static final Pattern MIN_AMOUNT = Pattern.compile("(?:above|over|more than)\\s*(?:₹|rs\\.?|inr)?\\s*([\\d,]+(?:\\.\\d+)?)");
    private static final Pattern MERCHANT = Pattern.compile("\\b(?:to|at|from)\\s+([a-z][\\w&'-]*)");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final Clock clock;

    DemoAssistant(Clock clock) {
        this.clock = clock;
    }

    @Override
    public String mode() {
        return "demo";
    }

    @Override
    public String answer(String question, LedgerTools tools) {
        var q = question.toLowerCase(Locale.ENGLISH);
        if (q.contains("balance")) {
            return tools.accountBalances().stream()
                    .map(a -> a.name() + ": " + rupees(a.balance()))
                    .collect(Collectors.joining("\n"));
        }

        var period = period(q);
        var category = Arrays.stream(Category.values())
                .filter(c -> q.contains(c.name().toLowerCase(Locale.ENGLISH)))
                .findFirst().orElse(null);
        var merchantMatch = MERCHANT.matcher(q);
        var merchant = merchantMatch.find() ? merchantMatch.group(1) : null;

        if (q.contains("how much") || q.contains("total")) {
            var total = tools.totalSpent(period.from, period.to, category, merchant);
            return "You spent " + rupees(total) + period.text() + ".";
        }
        if (q.contains("show") || q.contains("list") || q.contains("payments") || q.contains("transactions")) {
            var amountMatch = MIN_AMOUNT.matcher(q);
            var minAmount = amountMatch.find() ? new BigDecimal(amountMatch.group(1).replace(",", "")) : null;
            var direction = q.contains("payments") ? Direction.DEBIT : null;
            var found = tools.findTransactions(period.from, period.to, category, direction, merchant, minAmount);
            if (found.matches() == 0) {
                return "No matching transactions" + period.text() + ".";
            }
            return found.transactions().stream()
                    .map(t -> t.date().format(DAY) + "  " + t.merchant() + "  "
                            + (t.direction() == Direction.CREDIT ? "+" : "") + rupees(t.amount()))
                    .collect(Collectors.joining("\n"));
        }
        return "Demo mode only understands simple questions, such as \"What is my balance?\", "
                + "\"How much did I spend on food last month?\" or \"Show payments above ₹5,000 to Amazon\".";
    }

    private Period period(String q) {
        var today = LocalDate.now(clock);
        var firstOfMonth = today.withDayOfMonth(1);
        if (q.contains("last month")) {
            return new Period(firstOfMonth.minusMonths(1), firstOfMonth.minusDays(1));
        }
        if (q.contains("this month")) {
            return new Period(firstOfMonth, today);
        }
        return new Period(null, null);
    }

    private static String rupees(BigDecimal amount) {
        // Indian grouping: 1,23,456.00
        var plain = new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(amount);
        return "₹" + plain.replaceAll("(?<=\\d)(?=(\\d\\d)*\\d{3}\\.)", ",");
    }

    private record Period(LocalDate from, LocalDate to) {

        String text() {
            return from == null ? "" : " from " + from.format(DAY) + " to " + to.format(DAY);
        }
    }
}
