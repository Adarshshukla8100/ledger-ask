package io.github.adarshshukla.ledgerask.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class LedgerTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account account;
    private LocalDate bookedOn;
    private String merchant;
    @Enumerated(EnumType.STRING)
    private Category category;
    @Enumerated(EnumType.STRING)
    private Direction direction;
    private BigDecimal amount;

    protected LedgerTransaction() {
    }

    public LedgerTransaction(Account account, LocalDate bookedOn, String merchant, Category category,
            Direction direction, BigDecimal amount) {
        this.account = account;
        this.bookedOn = bookedOn;
        this.merchant = merchant;
        this.category = category;
        this.direction = direction;
        this.amount = amount;
    }

    public LocalDate getBookedOn() {
        return bookedOn;
    }

    public String getMerchant() {
        return merchant;
    }

    public Category getCategory() {
        return category;
    }

    public Direction getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
