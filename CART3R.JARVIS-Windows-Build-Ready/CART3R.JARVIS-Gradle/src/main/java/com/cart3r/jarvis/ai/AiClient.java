package com.cart3r.jarvis.ai;

import java.io.IOException;
import java.util.List;

/** Anything that can answer a conversation. Kept as an interface so tests can fake it. */
public interface AiClient {
    String ask(List<ChatMessage> history) throws IOException;
}
