package com.agentgate;

import org.drools.io.ClassPathResource;
import org.kie.dmn.api.core.DMNContext;
import org.kie.dmn.api.core.DMNResult;
import org.kie.dmn.api.core.DMNRuntime;
import org.kie.dmn.core.internal.utils.DMNRuntimeBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class GateService {
    private final ClaimRepository claims;
    private final AuditLogRepository audit;
    private final DMNRuntime runtime = DMNRuntimeBuilder.fromDefaults()
            .buildConfiguration()
            .fromResources(List.of(new ClassPathResource("claims.dmn")))
            .getOrElseThrow(RuntimeException::new);

    GateService(ClaimRepository claims, AuditLogRepository audit) {
        this.claims = claims;
        this.audit = audit;
    }

    @Transactional
    public String evaluateAndExecute(Long claimId) {
        String customerId = claims.findCustomerId(claimId).orElse(null);
        if (customerId == null) {
            return log(claimId, "BLOCK", "Claim not found");
        }
        // Locks this customer's claims so parallel requests cannot bypass the limit
        List<Claim> all = claims.findByCustomerIdOrderById(customerId);
        Claim claim = all.stream().filter(c -> c.id.equals(claimId)).findFirst().orElseThrow();
        if (!claim.status.equals("PENDING")) {
            return log(claimId, "BLOCK", "Already processed: " + claim.status);
        }

        Instant since = Instant.now().minus(Duration.ofHours(24));
        BigDecimal total = all.stream()
                .filter(c -> c.status.equals("APPROVED") && c.decidedAt.isAfter(since))
                .map(c -> c.amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String decision = decide(claim, total);
        claim.status = switch (decision) {
            case "ALLOW" -> "APPROVED";
            case "APPROVAL" -> "AWAITING_APPROVAL";
            default -> "BLOCKED";
        };
        claim.decidedAt = Instant.now();
        return log(claimId, decision, "amount=" + claim.amount + ", last24h=" + total);
    }

    private String decide(Claim claim, BigDecimal total) {
        try {
            DMNContext context = runtime.newContext();
            context.set("policyActive", claim.policyActive);
            context.set("documentsComplete", claim.documentsComplete);
            context.set("amount", claim.amount);
            context.set("last24hTotal", total);
            DMNResult result = runtime.evaluateAll(runtime.getModels().get(0), context);
            if (!result.hasErrors()
                    && result.getDecisionResultByName("Claim Decision").getResult() instanceof String s) {
                return s;
            }
        } catch (Exception e) {
            // fail closed
        }
        return "BLOCK";
    }

    private String log(Long claimId, String decision, String reason) {
        audit.save(new AuditLog(claimId, decision, reason));
        return decision;
    }
}
