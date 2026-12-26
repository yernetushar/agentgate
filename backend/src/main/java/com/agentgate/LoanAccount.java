package com.agentgate;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.Map;

@Entity
public class LoanAccount {
    @Id public String accountNumber;
    public BigDecimal principal;
    public BigDecimal annualRate;
    public int months;
    public BigDecimal amountPaid;

    protected LoanAccount() {}

    LoanAccount(String number, int principal, double rate, int months, int paid) {
        this.accountNumber = number;
        this.principal = BigDecimal.valueOf(principal);
        this.annualRate = BigDecimal.valueOf(rate);
        this.months = months;
        this.amountPaid = BigDecimal.valueOf(paid);
    }

    Map<String, Object> values() {
        return Map.of("principal", principal, "annualRate", annualRate, "months", months, "amountPaid", amountPaid);
    }
}
