package com.agentgate;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
class DataSeeder implements CommandLineRunner {
    private final ClaimRepository claims;

    DataSeeder(ClaimRepository claims) {
        this.claims = claims;
    }

    @Override
    public void run(String... args) {
        if (claims.count() == 0) {
            claims.saveAll(List.of(
                    new Claim(1L, "C1", 15_000),
                    new Claim(2L, "C2", 80_000),
                    new Claim(3L, "C3", 150_000)));
        }
    }
}
