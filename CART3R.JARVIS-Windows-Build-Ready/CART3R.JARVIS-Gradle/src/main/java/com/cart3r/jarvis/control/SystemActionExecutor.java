package com.cart3r.jarvis.control;

import com.cart3r.jarvis.system.SystemStats;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Real executor. No shell is ever involved: apps start directly, URLs go to the default browser. */
public final class SystemActionExecutor implements ActionExecutor {

    @Override
    public String execute(PcAction action) {
        return switch (action.type()) {
            case TELL_TIME -> "It's " + LocalTime.now()
                    .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)) + ".";
            case SYSTEM_STATUS -> SystemStats.spoken(SystemStats.snapshot());
            case OPEN_APP -> openApp(action);
            case OPEN_URL -> openUrl(action);
        };
    }

    private String openApp(PcAction action) {
        try {
            new ProcessBuilder(action.target()).start();
            return "Done. " + action.description() + ".";
        } catch (IOException e) {
            return "I couldn't start that application on this system.";
        }
    }

    private String openUrl(PcAction action) {
        String url = action.target();
        if (!url.startsWith("https://")) {
            return "I only open secure https addresses.";
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return "Done. Opening " + url.substring("https://".length()) + ".";
            }
            return "This system can't open a browser from here.";
        } catch (IOException | RuntimeException e) {
            return "I couldn't open that address.";
        }
    }
}
