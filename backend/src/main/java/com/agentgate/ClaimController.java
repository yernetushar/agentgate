package com.agentgate;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class ClaimController {
    private final GateService gate;
    private final AuditLogRepository audit;

    ClaimController(GateService gate, AuditLogRepository audit) {
        this.gate = gate;
        this.audit = audit;
    }

    @PostMapping("/claims/{id}/evaluate")
    String evaluate(@PathVariable Long id) {
        return gate.evaluateAndExecute(id);
    }

    @GetMapping("/audit")
    List<AuditLog> audit(Authentication auth) {
        boolean manager = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_MANAGER".equals(a.getAuthority()));
        return manager ? audit.findAll() : List.of();
    }
}
