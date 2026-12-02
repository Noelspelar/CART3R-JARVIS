package com.cart3r.jarvis.ui;

import com.cart3r.jarvis.system.SystemStats;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The blue holographic HUD: hex-grid backdrop, animated arc reactor, voice waveform,
 * live system telemetry, comm log, input line and the approval prompt.
 * Every public method must be called on the JavaFX application thread.
 */
public final class HudView {

    private static final String CYAN = "#00c8ff";
    private static final String ICE = "#d6f6ff";
    private static final String DIM = "#5b86a8";
    private static final String PANEL_STYLE = "-fx-border-color: rgba(0,200,255,0.55); -fx-border-radius: 12;"
            + "-fx-background-color: rgba(0,40,70,0.35); -fx-background-radius: 12;";
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.ENGLISH);
    private static final int BAR_COUNT = 32;
    private static final int MAX_LOG_ENTRIES = 200;

    private final StackPane root = new StackPane();
    private final Label stateLabel = new Label("STANDBY");
    private final Circle core = new Circle(42);
    private final VBox logBox = new VBox(8);
    private final ScrollPane logScroll = new ScrollPane(logBox);
    private final TextField input = new TextField();
    private final VBox approvalBox = new VBox(14);
    private final Label approvalText = new Label();
    private final Label clockLabel = new Label();
    private final Label dateLabel = new Label();
    private final ProgressBar cpuBar = new ProgressBar(0);
    private final ProgressBar memBar = new ProgressBar(0);
    private final Label cpuValue = readout("0%");
    private final Label memValue = readout("0%");
    private final Label sessionValue = readout("00:00:00");
    private final Label aiLink = readout("--");
    private final Label voiceLink = readout("--");
    private final Rectangle[] bars = new Rectangle[BAR_COUNT];
    private final Button micButton = hudButton("MIC  ON");
    private final long startMillis = System.currentTimeMillis();

    private String state = "STANDBY";
    private double phase;
    private boolean micOn = true;
    private Consumer<String> onSubmit = text -> { };
    private Consumer<Boolean> onMicToggle = on -> { };
    private CompletableFuture<Boolean> pendingApproval;

    public HudView() {
        BorderPane main = new BorderPane();
        main.setPadding(new Insets(0, 20, 20, 20));
        VBox telemetry = buildTelemetryPanel();
        VBox side = buildSidePanel();
        main.setTop(buildHeader());
        main.setLeft(telemetry);
        main.setCenter(buildCenter());
        main.setRight(side);
        BorderPane.setMargin(telemetry, new Insets(12, 12, 0, 0));
        BorderPane.setMargin(side, new Insets(12, 0, 0, 12));

        buildApprovalBox();
        root.getChildren().addAll(buildGrid(), main, approvalBox);
        root.setStyle("-fx-background-color: radial-gradient(center 50% 45%, radius 80%, #07203a, #02060f);");

        startTimers();
        setState("STANDBY");
    }

    public Pane root() {
        return root;
    }

    public void setOnSubmit(Consumer<String> handler) {
        this.onSubmit = handler;
    }

    public void setOnMicToggle(Consumer<Boolean> handler) {
        this.onMicToggle = handler;
    }

    public void setAiLink(String text) {
        aiLink.setText(text);
    }

    public void setVoiceLink(String text) {
        voiceLink.setText(text);
    }

    public void setState(String newState) {
        state = newState;
        stateLabel.setText(newState);
        core.setOpacity("STANDBY".equals(newState) ? 0.6 : 1.0);
    }

    public void log(String who, String text) {
        Label entry = new Label(who + " > " + text);
        entry.setWrapText(true);
        entry.maxWidthProperty().bind(logBox.widthProperty());
        entry.setFont(Font.font("Consolas", 13));
        entry.setTextFill(Color.web(switch (who) {
            case "YOU" -> "#9fe6ff";
            case "JARVIS" -> CYAN;
            default -> DIM;
        }));
        logBox.getChildren().add(entry);
        if (logBox.getChildren().size() > MAX_LOG_ENTRIES) {
            logBox.getChildren().remove(0);
        }
    }

    /** Shows the APPROVE / DENY prompt. The future completes when the user answers. */
    public void showApproval(String description, CompletableFuture<Boolean> answer) {
        resolveApproval(false);
        pendingApproval = answer;
        approvalText.setText(description);
        approvalBox.setManaged(true);
        approvalBox.setVisible(true);
    }

    /** Safe to call when nothing is pending. */
    public void resolveApproval(boolean approved) {
        if (pendingApproval != null) {
            pendingApproval.complete(approved);
            pendingApproval = null;
        }
        approvalBox.setVisible(false);
        approvalBox.setManaged(false);
    }

    // ------------------------------------------------------------------ layout

    private HBox buildHeader() {
        Label title = new Label("CART3R.JARVIS");
        title.setFont(Font.font("Consolas", FontWeight.BOLD, 26));
        title.setTextFill(Color.web(CYAN));
        title.setEffect(glow(14));
        Label subtitle = new Label("ONLINE AI ASSISTANT  |  VOICE  |  APPROVED ACTIONS ONLY");
        subtitle.setFont(Font.font("Consolas", 12));
        subtitle.setTextFill(Color.web(DIM));
        VBox left = new VBox(2, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        clockLabel.setFont(Font.font("Consolas", FontWeight.BOLD, 24));
        clockLabel.setTextFill(Color.web(ICE));
        clockLabel.setEffect(glow(10));
        dateLabel.setFont(Font.font("Consolas", 12));
        dateLabel.setTextFill(Color.web(DIM));
        VBox right = new VBox(2, clockLabel, dateLabel);
        right.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(left, spacer, right);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(18, 4, 10, 4));
        header.setStyle("-fx-border-color: transparent transparent rgba(0,200,255,0.35) transparent;"
                + "-fx-border-width: 0 0 1 0;");
        return header;
    }

    private VBox buildTelemetryPanel() {
        VBox panel = new VBox(12,
                heading("SYSTEM"),
                meter("CPU", cpuBar, cpuValue),
                meter("MEMORY", memBar, memValue),
                heading("LINKS"),
                row("AI LINK", aiLink),
                row("VOICE", voiceLink),
                row("SESSION", sessionValue));
        panel.setPrefWidth(230);
        panel.setMinWidth(230);
        panel.setMaxWidth(230);
        panel.setPadding(new Insets(14));
        panel.setStyle(PANEL_STYLE);
        return panel;
    }

    private VBox buildCenter() {
        StackPane reactor = buildReactor();

        HBox wave = new HBox(4);
        wave.setAlignment(Pos.CENTER);
        wave.setMinHeight(90);
        wave.setPrefHeight(90);
        wave.setMaxHeight(90);
        for (int i = 0; i < BAR_COUNT; i++) {
            Rectangle bar = new Rectangle(5, 4);
            bar.setArcWidth(3);
            bar.setArcHeight(3);
            bar.setFill(Color.web(CYAN, 0.85));
            bar.setEffect(glow(6));
            bars[i] = bar;
            wave.getChildren().add(bar);
        }

        VBox center = new VBox(10, reactor, wave);
        center.setAlignment(Pos.CENTER);
        return center;
    }

    private StackPane buildReactor() {
        Circle outer = new Circle(172);
        outer.setFill(null);
        outer.setStroke(Color.web(CYAN, 0.25));

        Circle ticks = new Circle(158);
        ticks.setFill(null);
        ticks.setStroke(Color.web(CYAN, 0.55));
        ticks.setStrokeWidth(6);
        ticks.getStrokeDashArray().addAll(2.0, 14.0);

        Pane arcA = arcRing(134, 20, 250, 4, 0.9);
        Pane arcB = arcRing(106, 200, 120, 3, 0.7);
        Pane hexagon = polyRing(84, 6, 0, 2, 0.6);
        Pane triangle = polyRing(62, 3, -90, 2, 0.9);

        core.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#e6fbff", 0.98)), new Stop(1, Color.web(CYAN, 0.25))));
        core.setEffect(glow(30));

        stateLabel.setFont(Font.font("Consolas", FontWeight.BOLD, 11));
        stateLabel.setTextFill(Color.web("#02253d"));

        spin(ticks, 60, 360);
        spin(arcA, 14, 360);
        spin(arcB, 9, -360);
        spin(hexagon, 30, 360);
        spin(triangle, 18, -360);

        ScaleTransition pulse = new ScaleTransition(Duration.seconds(1.6), core);
        pulse.setFromX(1.0);
        pulse.setFromY(1.0);
        pulse.setToX(1.08);
        pulse.setToY(1.08);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();

        StackPane reactor = new StackPane(outer, ticks, arcA, arcB, hexagon, triangle, core, stateLabel);
        reactor.setMinSize(360, 360);
        reactor.setPrefSize(360, 360);
        reactor.setMaxSize(360, 360);
        return reactor;
    }

    private VBox buildSidePanel() {
        logBox.setPadding(new Insets(8));
        logScroll.setFitToWidth(true);
        logScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        logScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        logBox.heightProperty().addListener((obs, oldValue, newValue) -> logScroll.setVvalue(1.0));
        VBox.setVgrow(logScroll, Priority.ALWAYS);

        input.setPromptText("Type a command or question...");
        input.setFont(Font.font("Consolas", 13));
        input.setStyle("-fx-background-color: rgba(0,200,255,0.08); -fx-text-fill: #d6f6ff;"
                + "-fx-prompt-text-fill: #3d6a8a; -fx-border-color: #00c8ff; -fx-border-radius: 8;"
                + "-fx-background-radius: 8; -fx-padding: 9;");
        input.setOnAction(e -> {
            String text = input.getText().trim();
            input.clear();
            if (!text.isEmpty()) {
                onSubmit.accept(text);
            }
        });

        micButton.setOnAction(e -> {
            micOn = !micOn;
            micButton.setText(micOn ? "MIC  ON" : "MIC  OFF");
            onMicToggle.accept(micOn);
        });
        Button clear = hudButton("CLEAR LOG");
        clear.setOnAction(e -> logBox.getChildren().clear());
        HBox buttons = new HBox(8, micButton, clear);

        VBox side = new VBox(8, heading("COMM LOG"), logScroll, input, buttons);
        side.setPrefWidth(380);
        side.setMinWidth(380);
        side.setMaxWidth(380);
        side.setPadding(new Insets(14));
        side.setStyle(PANEL_STYLE);
        return side;
    }

    private void buildApprovalBox() {
        Label title = new Label("APPROVAL REQUIRED");
        title.setFont(Font.font("Consolas", FontWeight.BOLD, 16));
        title.setTextFill(Color.web(CYAN));
        title.setEffect(glow(10));

        approvalText.setFont(Font.font("Consolas", 14));
        approvalText.setTextFill(Color.web(ICE));
        approvalText.setWrapText(true);

        Button approve = hudButton("APPROVE");
        approve.setOnAction(e -> resolveApproval(true));
        Button deny = hudButton("DENY");
        deny.setOnAction(e -> resolveApproval(false));
        HBox buttons = new HBox(12, approve, deny);
        buttons.setAlignment(Pos.CENTER);

        approvalBox.getChildren().addAll(title, approvalText, buttons);
        approvalBox.setAlignment(Pos.CENTER);
        approvalBox.setPadding(new Insets(22));
        approvalBox.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        approvalBox.setPrefWidth(440);
        approvalBox.setStyle("-fx-background-color: rgba(2,12,24,0.95); -fx-border-color: #00c8ff;"
                + "-fx-border-width: 1.5; -fx-border-radius: 14; -fx-background-radius: 14;");
        approvalBox.setVisible(false);
        approvalBox.setManaged(false);
    }

    // --------------------------------------------------------------- animation

    private void startTimers() {
        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
        tick();

        Timeline wave = new Timeline(new KeyFrame(Duration.millis(70), e -> animateBars()));
        wave.setCycleCount(Animation.INDEFINITE);
        wave.play();
    }

    private void tick() {
        clockLabel.setText(LocalTime.now().format(CLOCK));
        dateLabel.setText(LocalDate.now().format(DATE).toUpperCase(Locale.ROOT));

        SystemStats.Snapshot stats = SystemStats.snapshot();
        cpuBar.setProgress(stats.cpu());
        memBar.setProgress(stats.memory());
        cpuValue.setText(Math.round(stats.cpu() * 100) + "%");
        memValue.setText(Math.round(stats.memory() * 100) + "%");

        long seconds = (System.currentTimeMillis() - startMillis) / 1000;
        sessionValue.setText(String.format("%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60));
    }

    private void animateBars() {
        phase += 0.35;
        for (int i = 0; i < BAR_COUNT; i++) {
            double height = switch (state) {
                case "STANDBY" -> 4 + 4 * (Math.sin(phase * 0.4 + i * 0.5) + 1) / 2;
                case "THINKING" -> 6 + 28 * Math.max(0, Math.sin(phase * 0.8 - i * 0.35));
                default -> 6 + 38 * Math.random();
            };
            bars[i].setHeight(height);
        }
    }

    // ----------------------------------------------------------------- helpers

    private static Pane buildGrid() {
        Canvas canvas = new Canvas();
        Pane layer = new Pane(canvas);
        layer.setMouseTransparent(true);
        canvas.widthProperty().bind(layer.widthProperty());
        canvas.heightProperty().bind(layer.heightProperty());
        canvas.widthProperty().addListener((obs, oldValue, newValue) -> drawHexGrid(canvas));
        canvas.heightProperty().addListener((obs, oldValue, newValue) -> drawHexGrid(canvas));
        return layer;
    }

    private static void drawHexGrid(Canvas canvas) {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        g.setStroke(Color.web(CYAN, 0.07));
        g.setLineWidth(1);

        double size = 34;
        double stepX = 1.5 * size;
        double stepY = Math.sqrt(3) * size;
        for (int col = 0; col * stepX < width + size; col++) {
            for (int row = -1; row * stepY < height + stepY; row++) {
                double cx = col * stepX;
                double cy = row * stepY + (col % 2 == 0 ? 0 : stepY / 2);
                double[] xs = new double[6];
                double[] ys = new double[6];
                for (int i = 0; i < 6; i++) {
                    double angle = Math.toRadians(60 * i);
                    xs[i] = cx + size * Math.cos(angle);
                    ys[i] = cy + size * Math.sin(angle);
                }
                g.strokePolygon(xs, ys, 6);
            }
        }
    }

    /** Arcs only rotate about their true centre inside a fixed-size pane. */
    private static Pane arcRing(double radius, double start, double length, double width, double opacity) {
        double c = radius + width;
        Arc arc = new Arc(c, c, radius, radius, start, length);
        arc.setType(ArcType.OPEN);
        arc.setFill(null);
        arc.setStroke(Color.web(CYAN, opacity));
        arc.setStrokeWidth(width);
        arc.setStrokeLineCap(StrokeLineCap.ROUND);
        arc.setEffect(glow(12));
        return fixedPane(arc, 2 * c);
    }

    private static Pane polyRing(double radius, int sides, double rotationDegrees, double width, double opacity) {
        double c = radius + width;
        Polygon polygon = new Polygon();
        for (int i = 0; i < sides; i++) {
            double angle = Math.toRadians(rotationDegrees + i * 360.0 / sides);
            polygon.getPoints().addAll(c + radius * Math.cos(angle), c + radius * Math.sin(angle));
        }
        polygon.setFill(null);
        polygon.setStroke(Color.web(CYAN, opacity));
        polygon.setStrokeWidth(width);
        polygon.setEffect(glow(10));
        return fixedPane(polygon, 2 * c);
    }

    private static Pane fixedPane(Node node, double size) {
        Pane pane = new Pane(node);
        pane.setMinSize(size, size);
        pane.setPrefSize(size, size);
        pane.setMaxSize(size, size);
        pane.setMouseTransparent(true);
        return pane;
    }

    private static void spin(Node node, double seconds, double degrees) {
        RotateTransition rotation = new RotateTransition(Duration.seconds(seconds), node);
        rotation.setByAngle(degrees);
        rotation.setCycleCount(Animation.INDEFINITE);
        rotation.setInterpolator(Interpolator.LINEAR);
        rotation.play();
    }

    private static DropShadow glow(double radius) {
        return new DropShadow(BlurType.GAUSSIAN, Color.web(CYAN, 0.85), radius, 0.3, 0, 0);
    }

    private static Label heading(String text) {
        Label label = new Label(text);
        label.setFont(Font.font("Consolas", FontWeight.BOLD, 12));
        label.setTextFill(Color.web(DIM));
        return label;
    }

    private static Label readout(String text) {
        Label label = new Label(text);
        label.setFont(Font.font("Consolas", FontWeight.BOLD, 13));
        label.setTextFill(Color.web(ICE));
        return label;
    }

    private static HBox row(String name, Label value) {
        Label key = new Label(name);
        key.setFont(Font.font("Consolas", 12));
        key.setTextFill(Color.web(DIM));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return new HBox(key, spacer, value);
    }

    private static VBox meter(String name, ProgressBar bar, Label value) {
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setStyle("-fx-accent: #00c8ff; -fx-control-inner-background: rgba(0,200,255,0.12);");
        return new VBox(4, row(name, value), bar);
    }

    private static Button hudButton(String text) {
        Button button = new Button(text);
        button.setFont(Font.font("Consolas", FontWeight.BOLD, 12));
        button.setStyle("-fx-background-color: rgba(0,200,255,0.15); -fx-text-fill: #d6f6ff;"
                + "-fx-border-color: #00c8ff; -fx-border-radius: 8; -fx-background-radius: 8;"
                + "-fx-padding: 8 18 8 18; -fx-cursor: hand;");
        return button;
    }
}
