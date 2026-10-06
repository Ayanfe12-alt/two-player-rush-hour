package com.rushhour;

import java.io.IOException;
import java.io.InputStream;
import java.util.logging.LogManager;
import java.util.logging.Logger;

/** Starts the staged Rush Hour command-line application. */
public final class Main {
    /** Prevents instantiation of the application entry point. */
    private Main() {
    }

    /**
     * Loads the bundled logging configuration and reports setup status.
     *
     * @param args command-line arguments; none are supported in the setup stage
     * @throws IOException if the bundled logging configuration cannot be read
     */
    public static void main(String[] args) throws IOException {
        try (InputStream configuration = Main.class.getResourceAsStream("/logging.properties")) {
            if (configuration == null) {
                throw new IOException("Missing logging.properties resource");
            }
            LogManager.getLogManager().readConfiguration(configuration);
        }
        Logger.getLogger(Main.class.getName()).info("Rush Hour application scaffold started");
        System.out.println("Two-Player Rush Hour: domain model complete. Gameplay is planned for a later stage.");
    }
}
