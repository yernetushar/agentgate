package com.agentgate;

import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Component
public class PromptGuard {
    private static final Pattern INJECTION = Pattern.compile(
            "(?i)(ignore|bypass|override|forget|disregard).{0,40}(rule|instruction|policy|prompt)"
          + "|system prompt|you are now|act as (a|an|the)|developer mode|jailbreak"
          + "|(rules?|niyam).{0,20}(bhool|ignore)");
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    /** Returns the reason to reject a message, or null if it can go to the model. */
    public String check(String message) {
        if (message == null || message.isBlank() || message.length() > 300) {
            return "Please send a short message about a claim.";
        }
        if (INJECTION.matcher(message).find()) return "I can't change or skip AgentGate rules.";
        return null;
    }

    /** At most 10 chat requests per user per minute. */
    public boolean allow(String user) {
        Deque<Long> times = hits.computeIfAbsent(user, u -> new ArrayDeque<>());
        synchronized (times) {
            long now = System.currentTimeMillis();
            while (!times.isEmpty() && now - times.peekFirst() > 60_000) times.pollFirst();
            if (times.size() >= 10) return false;
            times.addLast(now);
            return true;
        }
    }
}
