package io.github.adarshshukla.ledgerask.ask;

/** The assistant could not give a complete answer. The message is safe to show to customers. */
public class AssistantException extends RuntimeException {

    public AssistantException(String message) {
        super(message);
    }

    public AssistantException(String message, Throwable cause) {
        super(message, cause);
    }
}
