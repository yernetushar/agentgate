package com.agentgate;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;

@RestController
public class ApprovalController {
    private final ClaimRepository claims;
    private final AuditLogRepository audit;

    ApprovalController(ClaimRepository claims, AuditLogRepository audit) {
        this.claims = claims;
        this.audit = audit;
    }

    @Transactional
    @PostMapping("/claims/{id}/{action:approve|reject}")
    public String review(@PathVariable Long id, @PathVariable String action) {
        String customer = claims.findCustomerId(id).orElse(null);
        if (customer == null) return "Claim not found";
        Claim claim = claims.findByCustomerIdOrderById(customer).stream()
                .filter(c -> c.id.equals(id)).findFirst().orElseThrow();
        if (!claim.status.equals("AWAITING_APPROVAL")) return "Not waiting: " + claim.status;

        claim.status = action.equals("approve") ? "APPROVED" : "BLOCKED";
        claim.decidedAt = Instant.now();
        audit.save(new AuditLog(id, claim.status, "Manager " + action));
        return claim.status;
    }
}
