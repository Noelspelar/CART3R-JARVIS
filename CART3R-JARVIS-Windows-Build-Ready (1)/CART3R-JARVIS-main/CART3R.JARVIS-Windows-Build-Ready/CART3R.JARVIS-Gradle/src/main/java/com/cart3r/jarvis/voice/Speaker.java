package com.cart3r.jarvis.voice;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Spoken replies through Windows' built-in speech synthesizer (System.Speech).
 * The text is piped to PowerShell over stdin, never interpolated into the command line.
 */
public final class Speaker {

    private static final String SCRIPT =
            "[Console]::InputEncoding=[Text.Encoding]::UTF8;"
                    + "Add-Type -AssemblyName System.Speech;"
                    + "$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;"
                    + "$s.Speak([Console]::In.ReadToEnd())";

    private final boolean windows =
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    private volatile boolean speaking;

    /** True while audio is playing, so the listener can ignore JARVIS's own voice. */
    public boolean isSpeaking() {
        return speaking;
    }

    /** Blocks until the reply has been spoken. Does nothing on non-Windows systems. */
    public void speak(String text) {
        if (!windows || text == null || text.isBlank()) {
            return;
        }
        speaking = true;
        Process process = null;
        try {
            process = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", SCRIPT)
                    .redirectErrorStream(true)
                    .start();
            try (OutputStream stdin = process.getOutputStream()) {
                stdin.write(text.getBytes(StandardCharsets.UTF_8));
            }
            process.getInputStream().transferTo(OutputStream.nullOutputStream());
            if (!process.waitFor(90, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (IOException e) {
            // Speech is a nicety; the reply is still shown on the HUD.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
        } finally {
            speaking = false;
        }
    }
}
