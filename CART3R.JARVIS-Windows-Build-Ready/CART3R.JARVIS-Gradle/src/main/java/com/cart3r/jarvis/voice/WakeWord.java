package com.cart3r.jarvis.voice;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Detects "Hey JARVIS" in a transcript and returns whatever was said after it. */
public final class WakeWord {

    private static final Pattern WAKE = Pattern.compile("\\b(?:hey|hay) (?:jarvis|jarvas)\\b");

    private WakeWord() {
    }

    /** Empty if the wake phrase is absent; otherwise the (possibly empty) command after it. */
    public static Optional<String> extractCommand(String transcript) {
        if (transcript == null) {
            return Optional.empty();
        }
        String text = transcript.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9. ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        Matcher m = WAKE.matcher(text);
        if (!m.find()) {
            return Optional.empty();
        }
        return Optional.of(text.substring(m.end()).replaceAll("^[ .]+|[ .]+$", ""));
    }
}
