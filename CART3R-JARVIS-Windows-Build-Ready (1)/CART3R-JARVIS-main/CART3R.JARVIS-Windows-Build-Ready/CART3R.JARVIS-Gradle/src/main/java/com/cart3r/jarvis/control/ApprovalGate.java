package com.cart3r.jarvis.control;

/** Asks the human to confirm an action. Blocks until answered; denial is the default. */
public interface ApprovalGate {
    boolean approve(String description);
}
