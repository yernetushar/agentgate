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
import java.util.Map;

@Service
public class GateService {
    private record Outcome(String decision, String reason) {}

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
        if (customerId == null) return log(claimId, "BLOCK", "Claim not found");

        // Locks this customer's claims so parallel requests cannot bypass the limit
        List<Claim> all = claims.findByCustomerIdOrderById(customerId);
        Claim claim = all.stream().filter(c -> c.id.equals(claimId)).findFirst().orElseThrow();
        if (!claim.status.equals("PENDING")) {
            return log(claimId, "BLOCK", "Already processed: " + claim.status
                    + ". First reason: " + firstReason(claimId));
        }

        Instant since = Instant.now().minus(Duration.ofHours(24));
        BigDecimal total = all.stream()
                .filter(c -> c.status.equals("APPROVED") && c.decidedAt.isAfter(since))
                .map(c -> c.amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Outcome outcome = decide(claim, total);
        claim.status = switch (outcome.decision()) {
            case "ALLOW" -> "APPROVED";
            case "APPROVAL" -> "AWAITING_APPROVAL";
            default -> "BLOCKED";
        };
        claim.decidedAt = Instant.now();
        return log(claimId, outcome.decision(),
                outcome.reason() + " [amount=" + claim.amount + ", last24h=" + total + "]");
    }

    public String lastReason(Long claimId) {
        var entries = audit.findByClaimIdOrderById(claimId);
        return entries.isEmpty() ? "" : entries.get(entries.size() - 1).reason;
    }

    private String firstReason(Long claimId) {
        return audit.findByClaimIdOrderById(claimId).stream()
                .map(a -> a.reason).findFirst().orElse("not recorded");
    }

    private Outcome decide(Claim claim, BigDecimal total) {
        try {
            DMNContext context = runtime.newContext();
            context.set("policyActive", claim.policyActive);
            context.set("documentsComplete", claim.documentsComplete);
            context.set("amount", claim.amount);
            context.set("last24hTotal", total);
            DMNResult result = runtime.evaluateAll(runtime.getModels().get(0), context);
            if (!result.hasErrors()
                    && result.getDecisionResultByName("Claim Decision").getResult() instanceof Map<?, ?> row) {
                return new Outcome((String) row.get("decision"), (String) row.get("reason"));
            }
        } catch (Exception e) {
            // fail closed
        }
        return new Outcome("BLOCK", "Rules could not be evaluated");
    }

    private String log(Long claimId, String decision, String reason) {
        audit.save(new AuditLog(claimId, decision, reason));
        return decision;
    }
}
