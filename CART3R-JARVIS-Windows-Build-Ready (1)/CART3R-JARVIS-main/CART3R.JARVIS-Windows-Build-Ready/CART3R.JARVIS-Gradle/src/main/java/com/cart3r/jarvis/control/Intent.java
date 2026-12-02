package com.cart3r.jarvis.control;

/** What the router decided a piece of text means. */
public sealed interface Intent {

    /** A recognised, allow-listed PC action. */
    record Action(PcAction action) implements Intent {
    }

    /** Looked like a PC command, but it is not on the allow-list. */
    record Refused(String reason) implements Intent {
    }

    /** Anything else: hand it to the online AI. */
    record Chat(String text) implements Intent {
    }
}
