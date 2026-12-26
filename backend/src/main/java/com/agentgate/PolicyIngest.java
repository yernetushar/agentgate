package com.agentgate;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

@Component
class PolicyIngest implements CommandLineRunner {
    private final VectorStore store;

    PolicyIngest(VectorStore store) {
        this.store = store;
    }

    @Override
    public void run(String... args) throws Exception {
        String text = new ClassPathResource("policy.md").getContentAsString(StandardCharsets.UTF_8);
        var docs = Arrays.stream(text.split("(?m)^## "))
                .skip(1)
                .map(section -> {
                    String title = section.lines().findFirst().orElse("").trim();
                    // Same title gives the same id, so restarts do not duplicate rows
                    String id = UUID.nameUUIDFromBytes(title.getBytes(StandardCharsets.UTF_8)).toString();
                    return new Document(id, section.trim(), Map.of("section", title));
                })
                .toList();
        store.add(docs);
    }
}
