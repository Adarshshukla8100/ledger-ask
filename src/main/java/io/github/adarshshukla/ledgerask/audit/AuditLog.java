package io.github.adarshshukla.ledgerask.audit;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

/** Who asked what, when, and which lookups ran. */
@Service
public class AuditLog {

    private static final int MAX_LOOKUPS_LENGTH = 2000;

    private final AuditRepository entries;
    private final Clock clock;

    AuditLog(AuditRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    public void record(String username, String question, String mode, String lookups, String outcome) {
        var stored = lookups.length() > MAX_LOOKUPS_LENGTH ? lookups.substring(0, MAX_LOOKUPS_LENGTH) : lookups;
        entries.save(new AuditEntry(username, clock.instant(), question, mode, stored, outcome));
    }

    public List<AuditView> recent(String username) {
        return entries.findTop20ByUsernameOrderByIdDesc(username).stream().map(AuditEntry::view).toList();
    }

    public record AuditView(Instant askedAt, String question, String mode, String lookups, String outcome) {
    }
}
