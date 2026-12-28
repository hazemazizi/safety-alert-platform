package com.safetyalert.alerts.triage;

import com.safetyalert.alerts.alert.AlertType;
import com.safetyalert.alerts.alert.Severity;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Keyword rules in English, French and Arabic (Tunisian words too). Used when the language model is not set up,
 * slow, down or gives an answer that isn't valid, so reporting never depends on it.
 */
@Component
public class RuleTriage {

    /** Checked in this order, so the first type wins a tie. */
    private static final Map<AlertType, List<String>> TYPE_WORDS = new LinkedHashMap<>();

    static {
        TYPE_WORDS.put(AlertType.FIRE, List.of(
                "fire", "smoke", "flame", "burning", "gas leak", "explosion",
                "feu", "fumee", "flamme", "incendie", "brule", "fuite de gaz",
                "حريق", "نار", "دخان", "تشعل", "شعلت", "انفجار"));
        TYPE_WORDS.put(AlertType.MEDICAL, List.of(
                "unconscious", "fainted", "chest pain", "heart", "not breathing", "seizure", "ambulance",
                "collapsed", "pregnant", "overdose", "diabet",
                "malaise", "evanoui", "inconscient", "ne respire", "crise", "coeur", "enceinte",
                "مريض", "مغمى", "قلب", "اسعاف", "يتنفس", "مايتنفس", "طاح"));
        TYPE_WORDS.put(AlertType.ACCIDENT, List.of(
                "accident", "crash", "collision", "overturned", "hit by a car", "motorbike", "car",
                "voiture", "moto", "renverse", "camion",
                "كسيدة", "حادث", "كرهبة", "موتور", "دهس"));
        TYPE_WORDS.put(AlertType.THREAT, List.of(
                "fight", "weapon", "knife", "gun", "attack", "robbery", "stolen", "suspicious", "threat",
                "harass", "agression", "couteau", "arme", "voleur", "vol ", "menace", "suspect", "bagarre",
                "ضربوه", "سكين", "سرقة", "سارق", "براكاج", "هجوم", "تهديد", "عركة", "سلاح"));
    }

    /** Words that point to a life in danger now, with the fact a responder should see first. */
    private static final Map<String, String> CRITICAL = new LinkedHashMap<>();
    /** Words that point to a serious injury or a danger that can grow quickly. */
    private static final Map<String, String> HIGH = new LinkedHashMap<>();

    static {
        critical("Someone may be trapped", "trapped", "stuck inside", "people inside", "coince",
                "bloque dans", "bloquee dans", "bloques dans", "bloquees dans", "محاصر", "محبوس");
        critical("Someone unconscious", "unconscious", "passed out", "inconscient", "evanoui", "مغمى", "فاقد الوعي");
        critical("Not breathing", "not breathing", "no pulse", "ne respire", "ما يتنفسش", "مايتنفسش");
        critical("Weapon mentioned", "gun", "knife", "weapon", "arme", "couteau", "سكين", "سلاح");
        critical("Explosion", "explosion", "انفجار");
        high("Bleeding", "bleeding", "blood", "saigne", "sang", "نزيف", "دم ");
        high("Injured person", "injured", "hurt", "blesse", "مجروح", "متضرر");
        high("Chest pain", "chest pain", "douleur thoracique", "poitrine", "قلب");
        high("Child involved", "child", "kid", "baby", "enfant", "bebe", "صغار", "طفل", "رضيع");
        high("Elderly person", "elderly", "old man", "old woman", "old lady", "vieux monsieur",
                "vieil homme", "vieille dame", "vieille femme", "personne agee", "personnes agees", "عجوز", "شيخ");
        high("Smoke", "smoke", "fumee", "دخان");
    }

    private static final List<String> MINOR = List.of(
            "no one hurt", "nobody hurt", "no one is hurt", "nobody is hurt", "no one injured", "nobody injured",
            "no injuries", "minor", "personne n'est blesse", "pas de blesse", "aucun blesse", "rien de grave", "ما فما حد", "مافما حد");

    private static final Pattern FLOOR = Pattern.compile(
            "(\\d{1,2})\\s*(?:st|nd|rd|th|e|eme|er)?\\s*(?:floor|etage)");

    private static void critical(String fact, String... words) {
        for (String word : words) {
            CRITICAL.put(word, fact);
        }
    }

    private static void high(String fact, String... words) {
        for (String word : words) {
            HIGH.put(word, fact);
        }
    }

    public TriageResult suggest(String description) {
        String text = normalize(description);
        AlertType type = AlertType.OTHER;
        int best = 0;
        for (var entry : TYPE_WORDS.entrySet()) {
            int found = (int) entry.getValue().stream().filter(word -> has(text, word)).count();
            if (found > best) {
                best = found;
                type = entry.getKey();
            }
        }

        // "Nobody hurt" must not count as "hurt".
        boolean minor = false;
        String withoutMinor = text;
        for (String phrase : MINOR) {
            if (has(withoutMinor, phrase)) {
                minor = true;
                withoutMinor = withoutMinor.replace(phrase, " ");
            }
        }
        List<String> facts = new ArrayList<>();
        boolean critical = addFacts(withoutMinor, CRITICAL, facts);
        boolean high = addFacts(withoutMinor, HIGH, facts);
        Matcher floor = FLOOR.matcher(text);
        if (floor.find() && facts.size() < TriageResult.MAX_FACTS) {
            facts.add("Floor " + floor.group(1));
        }

        Severity severity;
        if (critical) {
            severity = Severity.CRITICAL;
        } else if (high) {
            severity = Severity.HIGH;
        } else if (minor) {
            severity = Severity.LOW;
        } else {
            severity = Severity.MEDIUM; // Also when no word is known: that doesn't mean it is minor.
        }
        return new TriageResult(type, severity, facts, TriageSource.RULES);
    }

    private static boolean addFacts(String text, Map<String, String> words, List<String> facts) {
        boolean found = false;
        for (var entry : words.entrySet()) {
            if (has(text, entry.getKey())) {
                found = true;
                if (!facts.contains(entry.getValue()) && facts.size() < TriageResult.MAX_FACTS) {
                    facts.add(entry.getValue());
                }
            }
        }
        return found;
    }

    private static final Map<String, Pattern> PATTERNS = new ConcurrentHashMap<>();

    /** Arabic joins "and", "in", "with", "like", "for" and "the" to the front of a word. */
    private static final String ARABIC_PREFIX = "[وفبك]?(?:ال|لل|ل)?";

    /**
     * A word must start where a word of the text starts, so "car" doesn't match "scared" and "نار" (fire) doesn't
     * match "المنار" (a part of Tunis). Endings such as plurals still match.
     */
    private static boolean has(String text, String word) {
        return PATTERNS.computeIfAbsent(word, RuleTriage::startOfWord).matcher(text).find();
    }

    private static Pattern startOfWord(String word) {
        boolean arabic = Character.UnicodeScript.of(word.charAt(0)) == Character.UnicodeScript.ARABIC;
        return Pattern.compile("(?<!\\p{L})" + (arabic ? ARABIC_PREFIX : "") + Pattern.quote(word));
    }

    /** Lower case, without French accents, with single spaces, and a space at the end for word endings. */
    private static String normalize(String text) {
        String withoutAccents = Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('’', '\'');
        return withoutAccents.replaceAll("\\s+", " ").trim() + " ";
    }
}
