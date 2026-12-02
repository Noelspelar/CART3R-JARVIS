package com.cart3r.jarvis.core;

import com.cart3r.jarvis.ai.AiClient;
import com.cart3r.jarvis.ai.ChatMessage;
import com.cart3r.jarvis.control.ActionExecutor;
import com.cart3r.jarvis.control.ApprovalGate;
import com.cart3r.jarvis.control.Intent;
import com.cart3r.jarvis.control.IntentRouter;
import com.cart3r.jarvis.control.PcAction;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Brain of the app: routes text to an approved PC action or to the online AI. UI-free and testable. */
public final class Assistant {

    private static final int MAX_HISTORY = 20;

    private final AiClient ai;
    private final ActionExecutor executor;
    private final ApprovalGate gate;
    private final IntentRouter router = new IntentRouter();
    private final Deque<ChatMessage> history = new ArrayDeque<>();

    public Assistant(AiClient ai, ActionExecutor executor, ApprovalGate gate) {
        this.ai = ai;
        this.executor = executor;
        this.gate = gate;
    }

    public synchronized String handle(String text) {
        Intent intent = router.route(text);
        if (intent instanceof Intent.Action a) {
            return run(a.action());
        }
        if (intent instanceof Intent.Refused r) {
            return r.reason();
        }
        return chat(((Intent.Chat) intent).text());
    }

    private String run(PcAction action) {
        if (action.needsApproval() && !gate.approve(action.description())) {
            return "Understood. I won't do that.";
        }
        return executor.execute(action);
    }

    private String chat(String text) {
        if (text.isBlank()) {
            return "Yes?";
        }
        history.addLast(ChatMessage.user(text));
        trimHistory();
        try {
            String reply = ai.ask(List.copyOf(history));
            history.addLast(ChatMessage.assistant(reply));
            trimHistory();
            return reply;
        } catch (IOException e) {
            history.removeLast();
            return "I couldn't reach the AI service. " + e.getMessage();
        }
    }

    private void trimHistory() {
        while (history.size() > MAX_HISTORY) {
            history.removeFirst();
        }
        while (!history.isEmpty() && history.peekFirst().role().equals("assistant")) {
            history.removeFirst();
        }
    }
}
