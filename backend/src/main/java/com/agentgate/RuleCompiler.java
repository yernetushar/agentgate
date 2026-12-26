package com.agentgate;

import org.drools.io.ByteArrayResource;
import org.kie.dmn.api.core.DMNContext;
import org.kie.dmn.api.core.DMNRuntime;
import org.kie.dmn.core.internal.utils.DMNRuntimeBuilder;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Turns the JSON spec into DMN XML and refuses anything outside the allowed list. */
public class RuleCompiler {
    public record Row(List<String> when, List<String> then) {}
    public record Spec(String name, List<String> inputs, List<String> outputs, List<Row> rules) {}

    private static final Set<String> WORDS =
            Set.of("and", "or", "not", "max", "min", "true", "false", "if", "then", "else", "decimal");
    private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,39}");

    public static String toXml(Spec s) {
        require(s != null && s.name() != null && NAME.matcher(s.name()).matches(), "Invalid rule name");
        require(s.inputs() != null && !s.inputs().isEmpty() && s.inputs().stream().allMatch(FieldCatalog::has), "Unknown input");
        require(s.outputs() != null && !s.outputs().isEmpty()
                && s.outputs().stream().allMatch(o -> NAME.matcher(o).matches()), "Invalid output");
        require(s.rules() != null && !s.rules().isEmpty() && s.rules().size() <= 20, "Need 1 to 20 rules");

        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<definitions xmlns=\"https://www.omg.org/spec/DMN/20191111/MODEL/\" id=\"r\" name=\""
                + s.name() + "\" namespace=\"https://agentgate/rules\">\n");
        for (int i = 0; i < s.inputs().size(); i++) {
            String n = s.inputs().get(i);
            x.append("<inputData id=\"i" + i + "\" name=\"" + n + "\"><variable name=\"" + n + "\" typeRef=\"number\"/></inputData>\n");
        }
        x.append("<decision id=\"d\" name=\"Result\"><variable name=\"Result\"/>\n");
        for (int i = 0; i < s.inputs().size(); i++) {
            x.append("<informationRequirement><requiredInput href=\"#i" + i + "\"/></informationRequirement>\n");
        }
        x.append("<decisionTable id=\"t\" hitPolicy=\"FIRST\">\n");
        s.inputs().forEach(n -> x.append("<input><inputExpression typeRef=\"number\"><text>" + n + "</text></inputExpression></input>\n"));
        s.outputs().forEach(n -> x.append("<output name=\"" + n + "\"/>\n"));
        for (Row row : s.rules()) {
            require(row.when() != null && row.when().size() == s.inputs().size()
                    && row.then() != null && row.then().size() == s.outputs().size(), "Row size does not match");
            x.append("<rule>");
            row.when().forEach(e -> x.append("<inputEntry><text>" + safe(e, s) + "</text></inputEntry>"));
            row.then().forEach(e -> x.append("<outputEntry><text>" + safe(e, s) + "</text></outputEntry>"));
            x.append("</rule>\n");
        }
        return x.append("</decisionTable></decision></definitions>\n").toString();
    }

    private static String safe(String expr, Spec s) {
        require(expr != null && expr.length() <= 250 && expr.matches("[A-Za-z0-9_ .+*/()<>=,\\[\\]\"-]+"),
                "Unsupported characters in: " + expr);
        var words = Pattern.compile("(?<![A-Za-z0-9_])[A-Za-z_][A-Za-z0-9_]*")
                .matcher(expr.replaceAll("\"[^\"]*\"", ""));
        while (words.find()) {
            require(WORDS.contains(words.group()) || s.inputs().contains(words.group()), "Unknown word: " + words.group());
        }
        return expr.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static Object evaluate(String xml, Map<String, ?> values) {
        DMNRuntime runtime = DMNRuntimeBuilder.fromDefaults().buildConfiguration()
                .fromResources(List.of(new ByteArrayResource(xml.getBytes(StandardCharsets.UTF_8)).setSourcePath("rule.dmn")))
                .getOrElseThrow(RuntimeException::new);
        DMNContext context = runtime.newContext();
        values.forEach(context::set);
        var result = runtime.evaluateAll(runtime.getModels().get(0), context);
        require(!result.hasErrors(), "DMN error: " + result.getMessages());
        Object value = result.getDecisionResultByName("Result").getResult();
        require(value != null, "No rule matched. Check the input values.");
        return value;
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }
}
