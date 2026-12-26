package com.agentgate;

import jakarta.persistence.*;
import org.springframework.security.core.context.SecurityContextHolder;
import java.time.Instant;

@Entity
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public Long claimId;
    public String decision;
    public String reason;
    public Instant createdAt = Instant.now();

    protected AuditLog() {}

    AuditLog(Long claimId, String decision, String reason) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String by = ", by " + (auth == null ? "system" : auth.getName());
        this.claimId = claimId;
        this.decision = decision;
        this.reason = reason.substring(0, Math.min(reason.length(), 230)) + by;
    }
}
