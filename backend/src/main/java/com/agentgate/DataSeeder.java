package com.agentgate;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
class DataSeeder implements CommandLineRunner {
    private final ClaimRepository claims;
    private final JdbcTemplate jdbc;

    DataSeeder(ClaimRepository claims, JdbcTemplate jdbc) {
        this.claims = claims;
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        if (claims.count() == 0) {
            claims.saveAll(List.of(
                    new Claim(1L, "C1", 15_000),
                    new Claim(2L, "C2", 80_000),
                    new Claim(3L, "C3", 150_000)));
        }
        // Database sequence, so two users can never get the same claim number
        jdbc.execute("create sequence if not exists claim_ids");
        jdbc.queryForObject("select setval('claim_ids', (select max(id) from claim))", Long.class);
    }
}
