package io.github.adarshshukla.ledgerask.ask;

import java.util.List;

import io.github.adarshshukla.ledgerask.ask.LedgerTools.Lookup;
import io.github.adarshshukla.ledgerask.audit.AuditLog;
import io.github.adarshshukla.ledgerask.ledger.LedgerService;
import org.springframework.stereotype.Service;

@Service
public class AskService {

    private final Assistant assistant;
    private final LedgerService ledger;
    private final AuditLog audit;

    AskService(Assistant assistant, LedgerService ledger, AuditLog audit) {
        this.assistant = assistant;
        this.ledger = ledger;
        this.audit = audit;
    }

    /** Answers the question and records it in the audit log, whether or not it worked. */
    public Answer ask(String username, String question) {
        var tools = new LedgerTools(username, ledger);
        var outcome = "FAILED";
        try {
            var text = assistant.answer(question, tools);
            outcome = "ANSWERED";
            return new Answer(text, assistant.mode(), tools.lookups());
        }
        finally {
            audit.record(username, question, assistant.mode(), tools.lookups().toString(), outcome);
        }
    }

    public record Answer(String answer, String mode, List<Lookup> lookups) {
    }
}
