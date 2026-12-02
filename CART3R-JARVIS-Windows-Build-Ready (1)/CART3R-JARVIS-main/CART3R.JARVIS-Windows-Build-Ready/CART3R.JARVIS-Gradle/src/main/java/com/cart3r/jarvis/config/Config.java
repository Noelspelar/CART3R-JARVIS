package com.cart3r.jarvis.config;

/** Runtime settings, read from environment variables so no secret is ever stored in code. */
public record Config(String apiKey, String model, String voskModelPath, String address) {

    public static Config fromEnv() {
        return new Config(
                env("ANTHROPIC_API_KEY", ""),
                env("JARVIS_MODEL", "claude-sonnet-5-5"),
                env("JARVIS_VOSK_MODEL", "models/vosk-model-small-en-us-0.15"),
                env("JARVIS_ADDRESS", "sir"));
    }

    public boolean hasApiKey() {
        return !apiKey.isBlank();
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
