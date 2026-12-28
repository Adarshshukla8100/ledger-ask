package io.github.adarshshukla.ledgerask.config;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import io.github.adarshshukla.ledgerask.ledger.Account;
import io.github.adarshshukla.ledgerask.ledger.AccountRepository;
import io.github.adarshshukla.ledgerask.ledger.Category;
import io.github.adarshshukla.ledgerask.ledger.Customer;
import io.github.adarshshukla.ledgerask.ledger.CustomerRepository;
import io.github.adarshshukla.ledgerask.ledger.Direction;
import io.github.adarshshukla.ledgerask.ledger.LedgerTransaction;
import io.github.adarshshukla.ledgerask.ledger.LedgerTransactionRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Two made-up customers. Dates are relative to today so "last month" always has something in it. */
@Component
@ConditionalOnBooleanProperty("ledgerask.demo-data")
class DemoData implements ApplicationRunner {

    private final CustomerRepository customers;
    private final AccountRepository accounts;
    private final LedgerTransactionRepository transactions;
    private final PasswordEncoder passwords;
    private final Clock clock;

    DemoData(CustomerRepository customers, AccountRepository accounts, LedgerTransactionRepository transactions,
            PasswordEncoder passwords, Clock clock) {
        this.customers = customers;
        this.accounts = accounts;
        this.transactions = transactions;
        this.passwords = passwords;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (customers.count() > 0) {
            return;
        }
        var thisMonth = LocalDate.now(clock).withDayOfMonth(1);
        var lastMonth = thisMonth.minusMonths(1);
        var twoAgo = thisMonth.minusMonths(2);

        var asha = accounts.save(new Account(customer("asha", "Asha Verma"), "Savings", new BigDecimal("84250.75")));
        spend(asha, twoAgo.withDayOfMonth(5), "Amazon", Category.SHOPPING, "2499.00");
        spend(asha, twoAgo.withDayOfMonth(18), "Swiggy", Category.FOOD, "540.00");
        receive(asha, lastMonth, "Example Corp", "65000.00");
        spend(asha, lastMonth.withDayOfMonth(2), "City Rentals", Category.RENT, "18000.00");
        spend(asha, lastMonth.withDayOfMonth(4), "Swiggy", Category.FOOD, "450.50");
        spend(asha, lastMonth.withDayOfMonth(9), "Amazon", Category.SHOPPING, "7999.00");
        spend(asha, lastMonth.withDayOfMonth(14), "Big Bazaar", Category.FOOD, "2310.25");
        spend(asha, lastMonth.withDayOfMonth(20), "Amazon", Category.SHOPPING, "1299.00");
        spend(asha, lastMonth.withDayOfMonth(26), "IRCTC", Category.TRAVEL, "1845.00");
        receive(asha, thisMonth, "Example Corp", "65000.00");
        spend(asha, thisMonth, "Zomato", Category.FOOD, "615.00");

        var ravi = accounts.save(new Account(customer("ravi", "Ravi Nair"), "Savings", new BigDecimal("12040.00")));
        spend(ravi, lastMonth.withDayOfMonth(7), "Amazon", Category.SHOPPING, "15999.00");
        spend(ravi, lastMonth.withDayOfMonth(11), "Zomato", Category.FOOD, "980.00");
    }

    private Customer customer(String username, String fullName) {
        return customers.save(new Customer(username, fullName, passwords.encode(username + "-demo")));
    }

    private void spend(Account account, LocalDate date, String merchant, Category category, String amount) {
        transactions.save(new LedgerTransaction(account, date, merchant, category, Direction.DEBIT,
                new BigDecimal(amount)));
    }

    private void receive(Account account, LocalDate date, String from, String amount) {
        transactions.save(new LedgerTransaction(account, date, from, Category.SALARY, Direction.CREDIT,
                new BigDecimal(amount)));
    }
}
