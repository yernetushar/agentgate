package com.agentgate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
public class RuleController {
    public record TestRequest(Map<String, BigDecimal> values, String expected) {}
    private static final Logger log = LoggerFactory.getLogger(RuleController.class);

    private final RuleAssistant assistant;
    private final RuleDraftRepository rules;
    private final PromptGuard guard;
    private final JsonMapper json;

    RuleController(RuleAssistant assistant, RuleDraftRepository rules, PromptGuard guard, JsonMapper json) {
        this.assistant = assistant;
        this.rules = rules;
        this.guard = guard;
        this.json = json;
    }

    @GetMapping("/catalog")
    List<FieldCatalog.Field> catalog() { return FieldCatalog.FIELDS; }

    @GetMapping("/rules")
    List<RuleDraft> all() { return rules.findAll(); }

    @PostMapping("/rules/draft")
    RuleDraft draft(@RequestBody String request, Authentication auth) {
        if (!guard.allow(auth.getName())) throw bad("Too many requests. Wait a minute.");
        String problem = guard.check(request);
        if (problem != null) throw bad(problem);
        try {
            var result = assistant.create(request);
            String xml = RuleCompiler.toXml(result.spec());
            RuleCompiler.evaluate(xml, FieldCatalog.samples());

            RuleDraft draft = new RuleDraft();
            draft.name = result.spec().name();
            draft.prompt = request;
            draft.specJson = json.writeValueAsString(result.spec());
            draft.dmnXml = xml;
            draft.explanation = result.explanation();
            draft.createdBy = auth.getName();
            return rules.save(draft);
        } catch (IllegalArgumentException e) {
            throw bad(e.getMessage());
        } catch (Exception e) {
            log.warn("Rule rejected", e);
            throw bad("Rule could not be created: " + e.getMessage());
        }
    }

    @PostMapping("/rules/{id}/test")
    Map<String, Object> test(@PathVariable Long id, @RequestBody TestRequest request) {
        RuleDraft rule = find(id);
        Object output;
        try {
            output = RuleCompiler.evaluate(rule.dmnXml, request.values());
        } catch (Exception e) {
            throw bad(e.getMessage());
        }
        if (request.expected() == null || request.expected().isBlank()) return Map.of("output", output);
        boolean passed = matches(output, request.expected().trim());
        if (passed) {
            rule.tested = true;
            rules.save(rule);
        }
        return Map.of("output", output, "passed", passed);
    }

    private static boolean matches(Object output, String expected) {
        if (output instanceof BigDecimal number) {
            try {
                return number.subtract(new BigDecimal(expected)).abs().compareTo(new BigDecimal("0.01")) <= 0;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return String.valueOf(output).equalsIgnoreCase(expected);
    }

    @PostMapping("/rules/{id}/activate")
    RuleDraft activate(@PathVariable Long id, Authentication auth) {
        RuleDraft rule = find(id);
        if (!manager(auth)) throw bad("Only a manager can activate a rule");
        if (auth.getName().equals(rule.createdBy)) throw bad("Maker-checker: you created this rule");
        if (!Boolean.TRUE.equals(rule.tested)) throw bad("Test with a correct expected value first");
        rule.status = "ACTIVE";
        return rules.save(rule);
    }

    @DeleteMapping("/rules/{id}")
    void delete(@PathVariable Long id, Authentication auth) {
        RuleDraft rule = find(id);
        if (!rule.status.equals("DRAFT")) throw bad("Active rules cannot be deleted");
        if (!manager(auth) && !auth.getName().equals(rule.createdBy)) throw bad("Not your draft");
        rules.delete(rule);
    }

    private RuleDraft find(Long id) {
        return rules.findById(id).orElseThrow(() -> bad("Rule not found"));
    }

    private static boolean manager(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_MANAGER".equals(a.getAuthority()));
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
