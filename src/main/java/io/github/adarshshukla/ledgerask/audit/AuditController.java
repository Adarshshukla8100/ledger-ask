package io.github.adarshshukla.ledgerask.audit;

import java.security.Principal;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Audit", description = "Who asked what, and what was looked up")
class AuditController {

    private final AuditLog audit;

    AuditController(AuditLog audit) {
        this.audit = audit;
    }

    @Operation(summary = "The customer's last 20 questions")
    @GetMapping("/api/audit")
    List<AuditLog.AuditView> recent(Principal customer) {
        return audit.recent(customer.getName());
    }
}
