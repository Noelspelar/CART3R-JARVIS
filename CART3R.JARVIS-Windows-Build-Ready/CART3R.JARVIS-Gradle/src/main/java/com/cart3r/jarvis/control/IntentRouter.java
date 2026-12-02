package com.cart3r.jarvis.control;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Maps spoken or typed text onto the small allow-list of PC actions.
 * Anything not matched here is treated as conversation and never touches the system.
 */
public final class IntentRouter {

    /** Spoken name -> executable. Add entries here to widen what JARVIS may launch. */
    private static final Map<String, String> APPS = new LinkedHashMap<>();

    static {
        APPS.put("notepad", "notepad.exe");
        APPS.put("calculator", "calc.exe");
        APPS.put("calc", "calc.exe");
        APPS.put("paint", "mspaint.exe");
        APPS.put("file explorer", "explorer.exe");
        APPS.put("explorer", "explorer.exe");
        APPS.put("task manager", "taskmgr.exe");
    }

    private static final Set<String> EXECUTABLE_SUFFIXES =
            Set.of("exe", "bat", "cmd", "msi", "ps1", "vbs", "js", "jar", "sh", "dll", "scr", "lnk");

    private static final Pattern TIME =
            Pattern.compile("\\b(what time|current time|tell me the time|what is the time)\\b");
    private static final Pattern STATUS =
            Pattern.compile("\\b(system status|status report|how is the system|system report)\\b");
    private static final Pattern SITE = Pattern.compile(
            "^(?:please )?(?:open|go to|visit) (?:the )?(?:website |site )?((?:[a-z0-9-]+\\.)+([a-z]{2,}))$");
    private static final Pattern OPEN =
            Pattern.compile("^(?:please )?(?:open|launch) (?:the )?(.+?)(?: app| application)?$");

    public Intent route(String rawText) {
        String text = normalize(rawText);

        if (TIME.matcher(text).find()) {
            return new Intent.Action(new PcAction(PcAction.Type.TELL_TIME, "", "Tell the time", false));
        }
        if (STATUS.matcher(text).find()) {
            return new Intent.Action(
                    new PcAction(PcAction.Type.SYSTEM_STATUS, "", "Report system status", false));
        }

        Matcher site = SITE.matcher(text);
        if (site.matches()) {
            String host = site.group(1);
            if (EXECUTABLE_SUFFIXES.contains(site.group(2)) || host.length() > 253) {
                return refusal();
            }
            String url = "https://" + host;
            return new Intent.Action(new PcAction(
                    PcAction.Type.OPEN_URL, url, "Open " + url + " in your browser", true));
        }

        Matcher open = OPEN.matcher(text);
        if (open.matches()) {
            String exe = APPS.get(open.group(1).trim());
            if (exe == null) {
                return refusal();
            }
            return new Intent.Action(new PcAction(
                    PcAction.Type.OPEN_APP, exe, "Open " + open.group(1).trim(), true));
        }

        return new Intent.Chat(rawText == null ? "" : rawText.trim());
    }

    private static Intent refusal() {
        return new Intent.Refused("I'm only approved to open: " + String.join(", ", APPS.keySet())
                + ", or a website by its address.");
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.toLowerCase(Locale.ROOT)
                .replace(" dot ", ".")
                .replaceAll("[^a-z0-9. -]", " ")
                .replace("what s ", "what is ")
                .replace("how s ", "how is ")
                .replaceAll("\\s+", " ")
                .replaceAll("^[ .]+|[ .]+$", "");
    }
}
