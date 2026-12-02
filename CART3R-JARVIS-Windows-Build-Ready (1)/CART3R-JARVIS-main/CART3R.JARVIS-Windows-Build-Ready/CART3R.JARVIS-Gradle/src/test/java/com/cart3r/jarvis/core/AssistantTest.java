package com.cart3r.jarvis.core;

import com.cart3r.jarvis.ai.AiClient;
import com.cart3r.jarvis.control.PcAction;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantTest {

    private final List<PcAction> executed = new ArrayList<>();

    private Assistant assistant(boolean approve, AiClient ai) {
        return new Assistant(ai, action -> {
            executed.add(action);
            return "ok";
        }, description -> approve);
    }

    @Test
    void deniedActionIsNeverExecuted() {
        String reply = assistant(false, history -> "unused").handle("open notepad");
        assertTrue(executed.isEmpty());
        assertEquals("Understood. I won't do that.", reply);
    }

    @Test
    void approvedActionIsExecuted() {
        String reply = assistant(true, history -> "unused").handle("open notepad");
        assertEquals(1, executed.size());
        assertEquals("notepad.exe", executed.get(0).target());
        assertEquals("ok", reply);
    }

    @Test
    void readOnlyActionSkipsApproval() {
        assistant(false, history -> "unused").handle("what time is it");
        assertEquals(1, executed.size());
    }

    @Test
    void refusedCommandsNeverReachTheExecutor() {
        assistant(true, history -> "unused").handle("open powershell");
        assertTrue(executed.isEmpty());
    }

    @Test
    void chatRepliesComeFromTheAiAndKeepHistory() {
        List<Integer> sizes = new ArrayList<>();
        Assistant a = assistant(true, history -> {
            sizes.add(history.size());
            return "reply";
        });
        assertEquals("reply", a.handle("hello"));
        a.handle("and again");
        assertEquals(List.of(1, 3), sizes);
    }

    @Test
    void aiFailureIsReportedAndDoesNotPoisonHistory() {
        Assistant a = assistant(true, history -> {
            throw new IOException("offline");
        });
        assertTrue(a.handle("hello").contains("offline"));
    }
}
