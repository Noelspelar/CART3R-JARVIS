package com.cart3r.jarvis.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/** Online AI backend using the Anthropic Messages API. */
public final class AnthropicClient implements AiClient {

    private static final URI ENDPOINT = URI.create("https://api.anthropic.com/v1/messages");

    private static final String SYSTEM_PROMPT = """
            You are J.A.R.V.I.S., a refined, quietly witty British-style butler AI running on the
            user's PC. Address the user as "%s" now and then, not in every sentence.
            Your replies are spoken aloud, so answer in one to three short sentences of plain text.
            Never use markdown, lists, or emoji. Be warm, precise and a little dry.
            You cannot control the computer yourself. The app handles a small set of approved
            actions separately (opening a few apps and websites, the time, system status), so if
            asked to do anything else on the PC, say you can't do that.
            """;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiKey;
    private final String model;
    private final String systemPrompt;

    public AnthropicClient(String apiKey, String model, String address) {
        this.apiKey = apiKey;
        this.model = model;
        this.systemPrompt = SYSTEM_PROMPT.formatted(address);
    }

    @Override
    public String ask(List<ChatMessage> history) throws IOException {
        if (apiKey.isBlank()) {
            throw new IOException("No ANTHROPIC_API_KEY is set.");
        }

        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", 400);
        body.put("system", systemPrompt);
        ArrayNode messages = body.putArray("messages");
        for (ChatMessage m : history) {
            messages.addObject().put("role", m.role()).put("content", m.content());
        }

        HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(Duration.ofSeconds(30))
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();

        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("The AI service returned HTTP " + response.statusCode() + ".");
            }
            JsonNode text = mapper.readTree(response.body()).path("content").path(0).path("text");
            if (text.isMissingNode()) {
                throw new IOException("The AI service sent an unexpected response.");
            }
            return text.asText().trim();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("The request was interrupted.");
        }
    }
}
