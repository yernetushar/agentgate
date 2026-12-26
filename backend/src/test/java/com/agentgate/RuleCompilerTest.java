package com.agentgate;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class RuleCompilerTest {
    private RuleCompiler.Spec spec(String formula) {
        return new RuleCompiler.Spec("outstanding",
                List.of("principal", "annualRate", "months", "amountPaid"), List.of("outstandingAmount"),
                List.of(new RuleCompiler.Row(List.of("-", "-", "-", "-"), List.of(formula))));
    }

    @Test
    void addsInterest() {
        String xml = RuleCompiler.toXml(spec("principal + principal * annualRate * months / 1200 - amountPaid"));
        Object result = RuleCompiler.evaluate(xml,
                Map.of("principal", 100_000, "annualRate", 12, "months", 12, "amountPaid", 30_000));
        Object amount = result instanceof Map<?, ?> m ? m.get("outstandingAmount") : result;
        assertEquals(0, new BigDecimal("82000").compareTo((BigDecimal) amount));
    }

    @Test
    void rejectsUnknownWords() {
        assertThrows(IllegalArgumentException.class, () -> RuleCompiler.toXml(spec("System.exit(0)")));
    }
}
