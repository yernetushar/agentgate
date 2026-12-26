package com.agentgate;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class ClaimListController {
    private final ClaimRepository claims;

    ClaimListController(ClaimRepository claims) { this.claims = claims; }

    @GetMapping("/claims")
    public List<Claim> all() { return claims.findAll(); }

    @PostMapping("/claims")
    public String create(@RequestParam String customerId, @RequestParam int amount, Authentication auth) {
        if (!customerId.matches("[A-Za-z0-9 ]{1,30}")) return "Invalid customer";
        if (amount <= 0 || amount > 10_000_000) return "Invalid amount";
        Claim claim = new Claim(claims.nextId(), customerId, amount);
        claim.createdBy = auth.getName();
        claims.save(claim);
        return "Created claim " + claim.id;
    }
}
