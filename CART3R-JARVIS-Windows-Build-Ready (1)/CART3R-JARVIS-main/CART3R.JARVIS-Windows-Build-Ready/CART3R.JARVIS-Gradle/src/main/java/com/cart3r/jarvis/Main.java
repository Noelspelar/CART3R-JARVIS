package com.cart3r.jarvis;

import javafx.application.Application;

/**
 * Plain launcher. JavaFX refuses to start from a fat jar when the main class
 * itself extends Application, so the jar's entry point lives here.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        Application.launch(JarvisApp.class, args);
    }
}
