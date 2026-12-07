package com.biolab.audit;

import org.springframework.data.repository.Repository;

// Only expose the operation used by the append-only journal.
public interface AuditEntryRepository extends Repository<AuditEntry, Long> {
    AuditEntry save(AuditEntry entry);
}
