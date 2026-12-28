package io.github.adarshshukla.ledgerask.audit;

import java.util.List;

import org.springframework.data.repository.Repository;

/** Only save and read: there is no way to change or delete an entry through this app. */
interface AuditRepository extends Repository<AuditEntry, Long> {

    AuditEntry save(AuditEntry entry);

    List<AuditEntry> findTop20ByUsernameOrderByIdDesc(String username);
}
