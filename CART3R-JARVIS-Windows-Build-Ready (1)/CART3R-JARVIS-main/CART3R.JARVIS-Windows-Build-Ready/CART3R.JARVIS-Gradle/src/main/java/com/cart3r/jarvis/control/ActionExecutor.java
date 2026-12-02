package com.cart3r.jarvis.control;

/** Carries out an already-approved action and returns a sentence to speak back. */
public interface ActionExecutor {
    String execute(PcAction action);
}
