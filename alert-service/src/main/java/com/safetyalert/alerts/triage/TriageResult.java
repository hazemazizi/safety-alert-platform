package com.safetyalert.alerts.triage;

import com.safetyalert.alerts.alert.AlertType;
import com.safetyalert.alerts.alert.Severity;
import java.util.List;

/** A suggestion only: the citizen confirms or changes the type and severity before reporting. */
public record TriageResult(AlertType type, Severity severity, List<String> facts, TriageSource source) {

    public static final int MAX_FACTS = 5;
    public static final int MAX_FACT_LENGTH = 60;

    public TriageResult {
        facts = List.copyOf(facts);
    }

    /** True when the facts fit the limits that the report form and the database expect. */
    public static boolean factsAreValid(List<String> facts) {
        return facts.size() <= MAX_FACTS && facts.stream()
                .allMatch(fact -> fact != null && !fact.isBlank() && fact.length() <= MAX_FACT_LENGTH
                        && fact.indexOf('\n') < 0 && fact.indexOf('\r') < 0);
    }
}
