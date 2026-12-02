package com.cart3r.jarvis.control;

/**
 * A single, pre-defined thing JARVIS is allowed to do on the PC.
 * The target is never free text from the user or the AI: it is either a
 * hard-coded executable name or a validated https URL.
 */
public record PcAction(Type type, String target, String description, boolean needsApproval) {

    public enum Type {
        OPEN_APP,
        OPEN_URL,
        TELL_TIME,
        SYSTEM_STATUS
    }
}
