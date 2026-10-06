package com.rushhour;

import java.io.IOException;
import java.io.InputStream;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.Random;
import com.rushhour.game.GameEngine;
import com.rushhour.io.BoardLoader;
import com.rushhour.database.SQLiteBoardRepository;
import java.nio.file.Path;
import com.rushhour.ui.CommandInterface;

/** Wires logging, the default board and the Rush Hour console application. */
public final class Main {
    /** Prevents instantiation of the application entry point. */
    private Main() {
    }

    /**
     * Loads bundled logging configuration and runs the interactive console menu.
     *
     * @param args optional TXT level path followed by optional SQLite file path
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
        var level = Path.of(args.length > 0 ? args[0] : "levels/default.txt");
        var database = Path.of(args.length > 1 ? args[1] : "rushhour.db");
        var board = new BoardLoader().loadOrDefault(level, System.out::println);
        new CommandInterface(System.in, System.out, board, new GameEngine(), new Random(), logger,
                new SQLiteBoardRepository(database)).run();
    }
}
