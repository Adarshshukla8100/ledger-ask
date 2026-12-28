package io.github.adarshshukla.ledgerask.audit;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String username;
    private Instant askedAt;
    private String question;
    private String mode;
    private String lookups;
    private String outcome;

    protected AuditEntry() {
    }

    AuditEntry(String username, Instant askedAt, String question, String mode, String lookups, String outcome) {
        this.username = username;
        this.askedAt = askedAt;
        this.question = question;
        this.mode = mode;
        this.lookups = lookups;
        this.outcome = outcome;
    }

    AuditLog.AuditView view() {
        return new AuditLog.AuditView(askedAt, question, mode, lookups, outcome);
    }
}
