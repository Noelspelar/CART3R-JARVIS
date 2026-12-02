package com.cart3r.jarvis;

import com.cart3r.jarvis.ai.AnthropicClient;
import com.cart3r.jarvis.config.Config;
import com.cart3r.jarvis.control.SystemActionExecutor;
import com.cart3r.jarvis.core.Assistant;
import com.cart3r.jarvis.core.Greeting;
import com.cart3r.jarvis.ui.HudView;
import com.cart3r.jarvis.voice.Speaker;
import com.cart3r.jarvis.voice.SpeechListener;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.time.LocalTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** CART3R.JARVIS: wires the HUD, voice, AI and approved PC actions together. */
public class JarvisApp extends Application {

    private static final int APPROVAL_TIMEOUT_SECONDS = 20;

    private final Config config = Config.fromEnv();
    private final Speaker speaker = new Speaker();
    private final AtomicBoolean micOff = new AtomicBoolean(false);
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "jarvis-worker");
        t.setDaemon(true);
        return t;
    });

    private volatile boolean voiceAvailable = true;
    private HudView hud;
    private Assistant assistant;
    private SpeechListener listener;

    @Override
    public void start(Stage stage) {
        hud = new HudView();
        assistant = new Assistant(
                new AnthropicClient(config.apiKey(), config.model(), config.address()),
                new SystemActionExecutor(),
                this::askApproval);
        hud.setOnSubmit(this::process);
        hud.setOnMicToggle(this::onMicToggle);
        hud.setAiLink(config.hasApiKey() ? "ONLINE" : "NO KEY");
        hud.setVoiceLink("STARTING");

        Scene scene = new Scene(hud.root(), 1180, 720, Color.web("#02060f"));
        stage.setTitle("CART3R.JARVIS");
        stage.setMinWidth(1020);
        stage.setMinHeight(660);
        stage.setScene(scene);
        stage.show();

        hud.log("SYSTEM", "Say \"Hey JARVIS\" or type below. Try: open notepad, system status, or ask anything.");
        if (!config.hasApiKey()) {
            hud.log("SYSTEM", "Set the ANTHROPIC_API_KEY environment variable to enable online conversation.");
        }
        startVoice();

        String greeting = Greeting.forHour(LocalTime.now().getHour(), config.address());
        worker.submit(() -> deliver(greeting));
    }

    @Override
    public void stop() {
        if (listener != null) {
            listener.close();
        }
        worker.shutdownNow();
    }

    private void onMicToggle(boolean on) {
        if (!voiceAvailable) {
            hud.log("SYSTEM", "The speech engine isn't running, so the microphone can't be used.");
            return;
        }
        micOff.set(!on);
        hud.setVoiceLink(on ? "ACTIVE" : "MUTED");
        hud.log("SYSTEM", on ? "Microphone on." : "Microphone muted.");
    }

    /** Runs on the worker thread; blocks until the user answers on the HUD or the prompt times out. */
    private boolean askApproval(String description) {
        CompletableFuture<Boolean> answer = new CompletableFuture<>();
        Platform.runLater(() -> hud.showApproval(description, answer));
        try {
            return answer.get(APPROVAL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            Platform.runLater(() -> hud.resolveApproval(false));
            return false;
        }
    }

    private void process(String text) {
        hud.log("YOU", text);
        hud.setState("THINKING");
        worker.submit(() -> {
            String reply;
            try {
                reply = assistant.handle(text);
            } catch (RuntimeException e) {
                reply = "Something went wrong: " + e.getMessage();
            }
            deliver(reply);
        });
    }

    /** Shows the reply on the HUD, speaks it, then returns to standby. Runs on the worker thread. */
    private void deliver(String reply) {
        Platform.runLater(() -> {
            hud.log("JARVIS", reply);
            hud.setState("SPEAKING");
        });
        speaker.speak(reply);
        Platform.runLater(() -> hud.setState("STANDBY"));
    }

    private void startVoice() {
        listener = new SpeechListener(
                config.voskModelPath(),
                () -> speaker.isSpeaking() || micOff.get(),
                new SpeechListener.Callback() {
                    @Override
                    public void onStatus(String status) {
                        Platform.runLater(() -> {
                            hud.setState(status);
                            if ("STANDBY".equals(status)) {
                                hud.setVoiceLink(micOff.get() ? "MUTED" : "ACTIVE");
                            }
                        });
                    }

                    @Override
                    public void onWake() {
                        Platform.runLater(() -> hud.setState("LISTENING"));
                    }

                    @Override
                    public void onCommand(String text) {
                        Platform.runLater(() -> process(text));
                    }

                    @Override
                    public void onError(String message) {
                        voiceAvailable = false;
                        Platform.runLater(() -> {
                            hud.setVoiceLink("OFFLINE");
                            hud.log("SYSTEM", message);
                        });
                    }
                });
        listener.start();
    }
}
