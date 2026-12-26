package com.agentgate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.regex.Pattern;

/** Step 1: the LLM understands the request. Step 2: a template or a checked LLM draft builds the table. */
@Service
public class RuleAssistant {
    public record Understanding(String intent, Double minScore, Double maxLtv, Double maxFoir,
                                Double minAge, Double maxAge, String question) {}
    public record Condition(String field, String test) {}
    public record Case(List<Condition> conditions, String result) {}
    public record Draft(String name, String output, List<Case> cases, String otherwise) {}
    public record Result(RuleCompiler.Spec spec, String explanation) {}

    private static final List<String> INTENTS = List.of("emi", "outstanding", "principalOutstanding", "interest",
            "totalPayable", "foir", "ltv", "dpdBucket", "penalInterest", "eligibility", "custom", "clarify");

    private static final String UNDERSTAND = """
            You are a business analyst for a lending company (LOS, LMS, collections).
            Users write in English, Hindi or Hinglish, often loosely. Find what they want.
            emi = monthly instalment (kist). outstanding = amount still to pay with interest (baaki).
            principalOutstanding = the same without interest. interest = interest amount (byaj).
            totalPayable = loan plus interest. foir = obligations to income. ltv = loan to property value.
            dpdBucket = overdue ageing, SMA or NPA. penalInterest = interest on late payment.
            eligibility = approve or reject a loan using credit score, LTV, FOIR or age.
            custom = any other lending calculation or condition.
            clarify = unclear or not about lending; then ask one short question in "question".
            Examples: "kist kitni banegi" -> emi. "abhi kitna dena hai" -> outstanding.
            "score 720 se upar, LTV 75" -> eligibility, minScore 720, maxLtv 75.
            "har bounce pe 500" -> custom.
            Fill minScore, maxLtv, maxFoir, minAge, maxAge only with numbers the user gave, else null.
            """;

    private static final String CUSTOM = """
            Write the lending rule as cases checked in order. Each case has conditions (field and test)
            that must all hold, and a result. A test looks like "< 700", ">= 30" or "[21..60]".
            "otherwise" is the result when no case matches. A result is a number, a formula using the
            field names with + - * / ( ), or text in double quotes. name and output are camelCase.
            Use only these fields:
            """;

    private final JsonMapper json = JsonMapper.builder().build();
    private final RestClient http;
    private final String model;

    RuleAssistant(@Value("${spring.ai.ollama.base-url:http://localhost:11434}") String url,
                  @Value("${app.rule-model:${spring.ai.ollama.chat.model}}") String model) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory(); factory.setReadTimeout(java.time.Duration.ofSeconds(180)); this.http = RestClient.builder().requestFactory(factory).baseUrl(url).build();
        this.model = model;
    }

    public Result create(String request) {
        Understanding u = ask(UNDERSTAND, request, understandingSchema(), Understanding.class);
        if ("clarify".equals(u.intent())) {
            throw new IllegalArgumentException(u.question() == null ? "What should the rule calculate?" : u.question());
        }
        if (!"custom".equals(u.intent())) return template(u);

        String prompt = request;
        RuntimeException last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                Result result = custom(ask(CUSTOM + FieldCatalog.describe(), prompt, draftSchema(), Draft.class));
                RuleCompiler.toXml(result.spec());
                return result;
            } catch (RuntimeException e) {
                last = e;
                prompt = request + "\nYour previous answer was rejected: " + e.getMessage() + ". Fix it.";
            }
        }
        throw last;
    }

    static Result template(Understanding u) {
        String r = "(annualRate / 1200)";
        return switch (u.intent()) {
            case "emi" -> one("emi", "emiAmount", "decimal(if annualRate > 0 then principal * " + r + " * (1 + " + r
                    + ") ** months / ((1 + " + r + ") ** months - 1) else principal / months, 2)",
                    "EMI, reducing balance", "principal", "annualRate", "months");
            case "outstanding" -> one("outstanding", "outstandingAmount",
                    "max(principal + principal * annualRate * months / 1200 - amountPaid, 0)",
                    "Loan + simple interest - paid", "principal", "annualRate", "months", "amountPaid");
            case "principalOutstanding" -> one("principalOutstanding", "outstandingAmount",
                    "max(principal - amountPaid, 0)", "Loan - paid", "principal", "amountPaid");
            case "interest" -> one("simpleInterest", "interestAmount", "principal * annualRate * months / 1200",
                    "Simple interest", "principal", "annualRate", "months");
            case "totalPayable" -> one("totalPayable", "totalPayable", "principal + principal * annualRate * months / 1200",
                    "Loan + simple interest", "principal", "annualRate", "months");
            case "foir" -> one("foir", "foirPercent", "decimal((existingEmi + proposedEmi) / monthlyIncome * 100, 2)",
                    "All EMIs / monthly income x 100", "existingEmi", "proposedEmi", "monthlyIncome");
            case "ltv" -> one("ltv", "ltvPercent", "decimal(principal / propertyValue * 100, 2)",
                    "Loan / property value x 100", "principal", "propertyValue");
            case "penalInterest" -> one("penalInterest", "penalInterest",
                    "decimal(overdueAmount * penalRate * daysPastDue / 36500, 2)",
                    "Overdue x penal rate x days / 36500", "overdueAmount", "penalRate", "daysPastDue");
            case "dpdBucket" -> dpd();
            case "eligibility" -> eligibility(u);
            default -> throw new IllegalArgumentException("I could not understand the rule. Please rephrase.");
        };
    }

    private static Result dpd() {
        List<RuleCompiler.Row> rows = new ArrayList<>();
        String[][] table = {{"<= 0", "Current"}, {"<= 30", "SMA-0"}, {"<= 60", "SMA-1"}, {"<= 90", "SMA-2"}, {"-", "NPA"}};
        for (String[] t : table) rows.add(new RuleCompiler.Row(List.of(t[0]), List.of("\"" + t[1] + "\"")));
        return new Result(new RuleCompiler.Spec("dpdBucket", List.of("daysPastDue"), List.of("bucket"), rows),
                "Overdue ageing: Current, SMA-0, SMA-1, SMA-2, NPA");
    }

    private static Result eligibility(Understanding u) {
        boolean none = u.minScore() == null && u.maxLtv() == null && u.maxFoir() == null
                && u.minAge() == null && u.maxAge() == null;
        Double score = none ? Double.valueOf(700) : u.minScore();
        Double ltv = none ? Double.valueOf(80) : u.maxLtv();
        Double foir = none ? Double.valueOf(50) : u.maxFoir();
        List<Case> cases = new ArrayList<>();
        List<String> why = new ArrayList<>();
        if (score != null) {
            cases.add(reject("creditScore", "< " + num(score), "credit score"));
            why.add("score at least " + num(score));
        }
        if (ltv != null) {
            cases.add(reject("principal", "> propertyValue * " + num(ltv) + " / 100", "LTV"));
            why.add("LTV up to " + num(ltv) + " percent");
        }
        if (foir != null) {
            cases.add(reject("proposedEmi", "> monthlyIncome * " + num(foir) + " / 100 - existingEmi", "FOIR"));
            why.add("FOIR up to " + num(foir) + " percent");
        }
        if (u.minAge() != null) {
            cases.add(reject("age", "< " + num(u.minAge()), "age"));
            why.add("age from " + num(u.minAge()));
        }
        if (u.maxAge() != null) {
            cases.add(reject("age", "> " + num(u.maxAge()), "age"));
            why.add("age up to " + num(u.maxAge()));
        }
        Result built = custom(new Draft("loanEligibility", "decision", cases, "\"Eligible\""));
        return new Result(built.spec(), (none ? "ASSUMED sample limits, tell me yours: " : "Your limits: ") + String.join(", ", why));
    }

    private static Case reject(String field, String test, String reason) {
        return new Case(List.of(new Condition(field, test)), "\"Reject - " + reason + "\"");
    }

    /** Builds a full table, so every row always has the right number of columns. */
    static Result custom(Draft d) {
        if (d.cases() == null || d.otherwise() == null) throw new IllegalArgumentException("Rule is incomplete");
        Set<String> inputs = new LinkedHashSet<>();
        for (Case c : d.cases()) {
            for (Condition x : c.conditions()) {
                if (!FieldCatalog.has(x.field())) throw new IllegalArgumentException("Unknown field: " + x.field());
                inputs.add(x.field());
                addFields(inputs, x.test());
            }
            addFields(inputs, c.result());
        }
        addFields(inputs, d.otherwise());
        if (inputs.isEmpty()) throw new IllegalArgumentException("Rule uses no fields");

        List<String> columns = List.copyOf(inputs);
        List<RuleCompiler.Row> rows = new ArrayList<>();
        for (Case c : d.cases()) {
            List<String> when = new ArrayList<>(Collections.nCopies(columns.size(), "-"));
            for (Condition x : c.conditions()) {
                int i = columns.indexOf(x.field());
                String test = x.test().replaceFirst("^\\s*" + x.field() + "\\s*", "");
                if (!when.get(i).equals("-")) throw new IllegalArgumentException("Use a range like [21..60] for " + x.field());
                when.set(i, test);
            }
            rows.add(new RuleCompiler.Row(when, List.of(text(c.result()))));
        }
        rows.add(new RuleCompiler.Row(Collections.nCopies(columns.size(), "-"), List.of(text(d.otherwise()))));
        return new Result(new RuleCompiler.Spec(clean(d.name(), "customRule"), columns,
                List.of(clean(d.output(), "result")), rows), "AI drafted. Check the table before testing.");
    }

    private static void addFields(Set<String> inputs, String expression) {
        String bare = expression.replaceAll("\"[^\"]*\"", "");
        FieldCatalog.FIELDS.stream().map(FieldCatalog.Field::name)
                .filter(n -> Pattern.compile("\\b" + n + "\\b").matcher(bare).find())
                .forEach(inputs::add);
    }

    // Plain words such as approve become quoted text
    private static String text(String result) {
        boolean plain = result.matches("[A-Za-z][A-Za-z -]*") && !FieldCatalog.has(result);
        return plain ? "\"" + result + "\"" : result;
    }

    private static String clean(String name, String fallback) {
        String s = String.valueOf(name).replaceAll("[^A-Za-z0-9_]", "");
        return s.matches("[A-Za-z].{0,39}") ? s : fallback;
    }

    private static String num(Double d) {
        return java.math.BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
    }

    private static Result one(String name, String output, String formula, String why, String... inputs) {
        var row = new RuleCompiler.Row(Collections.nCopies(inputs.length, "-"), List.of(formula));
        return new Result(new RuleCompiler.Spec(name, List.of(inputs), List.of(output), List.of(row)), why);
    }

    // Ollama is given a JSON schema, so the reply cannot be malformed JSON
    private <T> T ask(String system, String user, Map<String, Object> schema, Class<T> type) {
        var body = Map.of("model", model, "stream", false, "think", false, "keep_alive", "30m", "format", schema,
                "options", Map.of("temperature", 0, "num_ctx", 2048, "num_predict", type == Understanding.class ? 100 : 500),
                "messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
        String reply = http.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(body)).retrieve().body(String.class);
        return json.readValue(json.readTree(reply).path("message").path("content").asString(), type);
    }

    private static Map<String, Object> object(Map<String, Object> props) {
        return Map.of("type", "object", "properties", props, "required", List.copyOf(props.keySet()));
    }

    private static Map<String, Object> understandingSchema() {
        Map<String, Object> number = Map.of("type", "number");
        var props = new LinkedHashMap<String, Object>();
        props.put("intent", Map.of("type", "string", "enum", INTENTS));
        for (String n : List.of("minScore", "maxLtv", "maxFoir", "minAge", "maxAge")) props.put(n, number);
        return Map.of("type", "object", "properties", props, "required", List.of("intent"));
    }

    private static Map<String, Object> draftSchema() {
        Map<String, Object> string = Map.of("type", "string");
        Map<String, Object> field = Map.of("type", "string", "enum", FieldCatalog.FIELDS.stream().map(FieldCatalog.Field::name).toList());
        Map<String, Object> condition = object(Map.of("field", field, "test", string));
        Map<String, Object> one = object(Map.of("conditions", Map.of("type", "array", "items", condition), "result", string));
        return object(Map.of("name", string, "output", string, "otherwise", string,
                "cases", Map.of("type", "array", "items", one)));
    }
}


