package io.github.adarshshukla.ledgerask.ask;

/** Turns a question into an answer, using only the lookups in {@link LedgerTools}. */
public interface Assistant {

    /** Shown to the customer and written to the audit log: "demo" or "claude". */
    String mode();

    String answer(String question, LedgerTools tools);
}
