package io.github.adarshshukla.ledgerask.ask;

import java.security.Principal;

import io.github.adarshshukla.ledgerask.ask.AskService.Answer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AskController {

    private static final Logger log = LoggerFactory.getLogger(AskController.class);

    private final AskService service;

    AskController(AskService service) {
        this.service = service;
    }

    @PostMapping("/api/ask")
    Answer ask(@Valid @RequestBody Question body, Principal customer) {
        return service.ask(customer.getName(), body.question().strip());
    }

    @ExceptionHandler
    ProblemDetail assistantFailed(AssistantException e) {
        log.warn("Assistant failed", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    record Question(@NotBlank @Size(max = 300) String question) {
    }
}
