package com.cart3r.jarvis.voice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.TargetDataLine;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Offline speech recognition (Vosk) on the default microphone.
 * Waits for "Hey JARVIS", then forwards the command that follows it.
 * Audio is only processed locally; nothing is recorded to disk or sent anywhere.
 */
public final class SpeechListener implements AutoCloseable {

    public interface Callback {
        void onStatus(String status);

        void onWake();

        void onCommand(String text);

        void onError(String message);
    }

    private static final long COMMAND_WINDOW_MS = 8_000;

    private final String modelPath;
    private final BooleanSupplier muted;
    private final Callback callback;
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile boolean running;
    private Thread thread;

    public SpeechListener(String modelPath, BooleanSupplier muted, Callback callback) {
        this.modelPath = modelPath;
        this.muted = muted;
        this.callback = callback;
    }

    public void start() {
        running = true;
        thread = new Thread(this::loop, "jarvis-listener");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void close() {
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
    }

    private void loop() {
        if (!Files.isDirectory(Path.of(modelPath))) {
            callback.onError("Speech model not found at '" + modelPath
                    + "'. Voice is off; typing still works. See the README to add a Vosk model.");
            return;
        }
        LibVosk.setLogLevel(LogLevel.WARNINGS);
        AudioFormat format = new AudioFormat(16_000f, 16, 1, true, false);

        try (Model model = new Model(modelPath);
             Recognizer recognizer = new Recognizer(model, 16_000f);
             TargetDataLine line = AudioSystem.getTargetDataLine(format)) {

            line.open(format);
            line.start();
            callback.onStatus("STANDBY");

            byte[] buffer = new byte[4096];
            boolean awaitingCommand = false;
            long deadline = 0;

            while (running) {
                int read = line.read(buffer, 0, buffer.length);
                if (read <= 0) {
                    continue;
                }
                if (muted.getAsBoolean()) {
                    recognizer.reset();
                    continue;
                }

                boolean utteranceEnded = recognizer.acceptWaveForm(buffer, read);
                if (!utteranceEnded) {
                    if (awaitingCommand && System.currentTimeMillis() > deadline) {
                        awaitingCommand = false;
                        callback.onStatus("STANDBY");
                    }
                    continue;
                }

                String text = transcript(recognizer.getResult());
                if (text.isBlank()) {
                    continue;
                }
                if (awaitingCommand) {
                    awaitingCommand = false;
                    callback.onCommand(text);
                    continue;
                }

                Optional<String> command = WakeWord.extractCommand(text);
                if (command.isEmpty()) {
                    continue;
                }
                callback.onWake();
                if (command.get().isBlank()) {
                    awaitingCommand = true;
                    deadline = System.currentTimeMillis() + COMMAND_WINDOW_MS;
                    callback.onStatus("LISTENING");
                } else {
                    callback.onCommand(command.get());
                }
            }
        } catch (Exception e) {
            if (running) {
                callback.onError("Microphone or speech engine error: " + e.getMessage());
            }
        }
    }

    private String transcript(String json) throws IOException {
        return mapper.readTree(json).path("text").asText("");
    }
}
