package com.agentgate;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class RuleAssistantTest {
    private Object run(String intent, Map<String, Object> changes) {
        var u = new RuleAssistant.Understanding(intent, null, null, null, null, null, null);
        String xml = RuleCompiler.toXml(RuleAssistant.template(u).spec());
        Map<String, Object> values = new HashMap<>(FieldCatalog.samples());
        values.putAll(changes);
        return RuleCompiler.evaluate(xml, values);
    }

    @Test
    void emi() {
        assertEquals(0, new BigDecimal("8884.88").compareTo((BigDecimal) run("emi", Map.of())));
    }

    @Test
    void buckets() {
        assertEquals("SMA-1", run("dpdBucket", Map.of()));
        assertEquals("NPA", run("dpdBucket", Map.of("daysPastDue", 95)));
    }

    @Test
    void eligibility() {
        assertEquals("Eligible", run("eligibility", Map.of()));
        assertEquals("Reject - credit score", run("eligibility", Map.of("creditScore", 650)));
    }
}
