package com.agentgate;

import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class ClaimListController {
    private final ClaimRepository claims;

    ClaimListController(ClaimRepository claims) { this.claims = claims; }

    @GetMapping("/claims")
    public List<Claim> all() { return claims.findAll(); }

    @PostMapping("/claims")
    public String create(@RequestParam String customerId, @RequestParam int amount) {
        // Names reach the model through tools, so keep them short and plain
        if (!customerId.matches("[A-Za-z0-9 ]{1,30}")) return "Invalid customer";
        if (amount <= 0 || amount > 10_000_000) return "Invalid amount";
        long id = claims.findAll().stream().mapToLong(c -> c.id).max().orElse(0) + 1;
        claims.save(new Claim(id, customerId, amount));
        return "Created claim " + id;
    }
}
