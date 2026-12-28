package com.safetyalert.alerts.triage;

import java.util.regex.Pattern;

/** Removes contact details from a description before it leaves the platform. */
final class Redactor {

    static final String REMOVED = "[removed]";

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    /** Tunisian numbers: 8 digits, maybe split by spaces, dots or dashes, maybe after 216, +216 or 00216. */
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\d+])(?:(?:(?:\\+|00)\\s?)?216[\\s.-]?)?\\d{2}(?:[\\s.-]?\\d){6}(?!\\d)",
            Pattern.UNICODE_CHARACTER_CLASS); // so that Arabic digits count too

    private Redactor() {
    }

    static String redact(String text) {
        String withoutEmails = EMAIL.matcher(text).replaceAll(REMOVED);
        return PHONE.matcher(withoutEmails).replaceAll(REMOVED);
    }
}
