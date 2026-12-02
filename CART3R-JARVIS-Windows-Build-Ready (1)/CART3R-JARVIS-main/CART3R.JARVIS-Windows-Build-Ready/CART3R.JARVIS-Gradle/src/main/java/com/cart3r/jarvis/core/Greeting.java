package com.cart3r.jarvis.core;

/** The spoken line JARVIS opens with. */
public final class Greeting {

    private Greeting() {
    }

    public static String forHour(int hour, String address) {
        String part;
        if (hour >= 5 && hour < 12) {
            part = "Good morning";
        } else if (hour >= 12 && hour < 18) {
            part = "Good afternoon";
        } else {
            part = "Good evening";
        }
        return part + ", " + address + ". All systems are online.";
    }
}
