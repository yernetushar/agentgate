package com.agentgate;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class Claim {
    @Id public Long id;
    public String customerId;
    public BigDecimal amount;
    public boolean policyActive;
    public boolean documentsComplete;
    public String status = "PENDING";
    public Instant decidedAt;
    public String createdBy;

    protected Claim() {}

    Claim(Long id, String customerId, int amount) {
        this.id = id;
        this.customerId = customerId;
        this.amount = BigDecimal.valueOf(amount);
        this.policyActive = true;
        this.documentsComplete = true;
    }
}
