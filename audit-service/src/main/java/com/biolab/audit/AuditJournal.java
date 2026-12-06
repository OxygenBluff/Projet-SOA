package com.biolab.audit;

import com.biolab.audit.v1.AuditEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditJournal {
    private final AuditEntryRepository entries;

    public AuditJournal(AuditEntryRepository entries) {
        this.entries = entries;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void append(AuditEvent event) {
        entries.save(new AuditEntry(event));
    }
}
