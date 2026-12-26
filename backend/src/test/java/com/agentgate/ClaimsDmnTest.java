package com.agentgate;

import org.drools.io.ClassPathResource;
import org.junit.jupiter.api.Test;
import org.kie.dmn.api.core.DMNContext;
import org.kie.dmn.api.core.DMNResult;
import org.kie.dmn.api.core.DMNRuntime;
import org.kie.dmn.core.internal.utils.DMNRuntimeBuilder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClaimsDmnTest {

    private final DMNRuntime runtime = DMNRuntimeBuilder.fromDefaults()
            .buildConfiguration()
            .fromResources(List.of(new ClassPathResource("claims.dmn")))
            .getOrElseThrow(RuntimeException::new);

    private Object decide(boolean active, boolean docs, int amount, int total) {
        DMNContext context = runtime.newContext();
        context.set("policyActive", active);
        context.set("documentsComplete", docs);
        context.set("amount", amount);
        context.set("last24hTotal", total);
        DMNResult result = runtime.evaluateAll(runtime.getModels().get(0), context);
        return result.getDecisionResultByName("Claim Decision").getResult();
    }

    @Test
    void claimRules() {
        assertEquals("ALLOW", decide(true, true, 15_000, 0));
        assertEquals("ALLOW", decide(true, true, 50_000, 0));
        assertEquals("APPROVAL", decide(true, true, 50_001, 0));
        assertEquals("APPROVAL", decide(true, true, 80_000, 0));
        assertEquals("APPROVAL", decide(true, true, 20_000, 40_000));
        assertEquals("BLOCK", decide(true, true, 100_001, 0));
        assertEquals("BLOCK", decide(false, true, 15_000, 0));
        assertEquals("BLOCK", decide(true, false, 15_000, 0));
    }
}