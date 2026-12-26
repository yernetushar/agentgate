package com.agentgate;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/** Business fields a rule may use. A bank connector can later fill this from its own schema. */
public class FieldCatalog {
    public record Field(String name, String module, String label, BigDecimal sample) {}

    public static final List<Field> FIELDS = List.of(
            f("monthlyIncome", "LOS", "Monthly income", "80000"),
            f("existingEmi", "LOS", "Existing EMIs per month", "10000"),
            f("proposedEmi", "LOS", "Proposed EMI", "15000"),
            f("propertyValue", "LOS", "Property or collateral value", "2000000"),
            f("creditScore", "LOS", "Credit bureau score", "750"),
            f("age", "LOS", "Applicant age in years", "30"),
            f("principal", "LMS", "Loan amount", "100000"),
            f("annualRate", "LMS", "Interest rate, percent per year", "12"),
            f("months", "LMS", "Months (tenure or elapsed)", "12"),
            f("amountPaid", "LMS", "Amount paid so far", "30000"),
            f("overdueAmount", "COLL", "Overdue amount", "10000"),
            f("daysPastDue", "COLL", "Days past due", "45"),
            f("penalRate", "COLL", "Penal rate, percent per year", "24"),
            f("bounceCount", "COLL", "Bounced payments", "1"));

    private static Field f(String name, String module, String label, String sample) {
        return new Field(name, module, label, new BigDecimal(sample));
    }

    static boolean has(String name) {
        return FIELDS.stream().anyMatch(x -> x.name().equals(name));
    }

    static Map<String, BigDecimal> samples() {
        return FIELDS.stream().collect(Collectors.toMap(Field::name, Field::sample));
    }

    static String describe() {
        return FIELDS.stream().map(x -> x.name() + " = " + x.label() + " (" + x.module() + ")")
                .collect(Collectors.joining("; "));
    }
}
