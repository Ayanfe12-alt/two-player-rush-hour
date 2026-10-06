package com.rushhour;

import java.io.IOException;
import java.io.InputStream;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.Random;
import com.rushhour.game.GameEngine;
import com.rushhour.io.DefaultBoard;
import com.rushhour.ui.CommandInterface;

/** Wires logging, the default board and the Rush Hour console application. */
public final class Main {
    /** Prevents instantiation of the application entry point. */
    private Main() {
    }

    /**
     * Loads bundled logging configuration and runs the interactive console menu.
     *
     * @param args command-line arguments; currently unused
     * @throws IOException if the bundled logging configuration cannot be read
     */
    public static void main(String[] args) throws IOException {
        try (InputStream configuration = Main.class.getResourceAsStream("/logging.properties")) {
            if (configuration == null) {
                throw new IOException("Missing logging.properties resource");
            }
            LogManager.getLogManager().readConfiguration(configuration);
        }
        var logger = Logger.getLogger("com.rushhour");
        logger.info("Rush Hour application started");
        new CommandInterface(System.in, System.out, DefaultBoard.create(), new GameEngine(), new Random(), logger).run();
    }
}
