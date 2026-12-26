package com.agentgate;

import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.*;
import java.util.stream.Collectors;

public class ClaimTools {
    private final GateService gate;
    private final ClaimRepository claims;
    private final VectorStore store;
    private final String message;
    private boolean approvalUsed;
    final List<String> results = new ArrayList<>();
    final Set<String> sources = new LinkedHashSet<>();

    ClaimTools(GateService gate, ClaimRepository claims, VectorStore store, String message) {
        this.gate = gate;
        this.claims = claims;
        this.store = store;
        this.message = message;
    }

    @Tool(description = "Request approval of one insurance claim by its number")
    public String approveClaim(long claimId) {
        // The model may not invent claim numbers or approve in bulk
        if (approvalUsed || !message.matches("(?s).*(?<![\\d,.])" + claimId + "(?![\\d,]).*")) {
            results.add("Not done: name one claim number per message.");
            return "REFUSED";
        }
        approvalUsed = true;
        String decision = gate.evaluateAndExecute(claimId);
        String text = switch (decision) {
            case "ALLOW" -> "approved";
            case "APPROVAL" -> "waiting for manager approval";
            default -> "blocked (ask a manager to check the audit trail)";
        };
        results.add("Claim " + claimId + " is " + text + ".");
        return decision;
    }

    @Tool(description = "List claims by status: PENDING, APPROVED, BLOCKED, AWAITING_APPROVAL or ALL")
    public String listClaims(String status) {
        String list = claims.findAll().stream()
                .filter(c -> status.equalsIgnoreCase("ALL") || c.status.equalsIgnoreCase(status))
                .map(c -> "Claim " + c.id + " (" + c.customerId + "), Rs " + c.amount + ", " + c.status)
                .collect(Collectors.joining("; "));
        String answer = list.isEmpty() ? "No matching claims." : list;
        results.add(answer);
        return answer;
    }

    @Tool(description = "Search the claims policy. Use for any question about rules, limits or why.")
    public String searchPolicy(String question) {
        List<Document> docs = store.similaritySearch(SearchRequest.builder().query(question).topK(3).build());
        docs.forEach(d -> sources.add(String.valueOf(d.getMetadata().get("section"))));
        return docs.stream().map(Document::getText).collect(Collectors.joining("\n\n"));
    }
}
