package com.rushhour.io;

import com.rushhour.factory.VehicleFactory;
import com.rushhour.model.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Loads documented line-based TXT levels with explicit or legacy-derived exits. */
public final class BoardLoader {
    /** Creates a stateless loader. */
    public BoardLoader() { }

    /**
     * Parses a UTF-8 file into a complete playable board, accepting an optional
     * leading byte-order mark produced by some text editors.
     * @param path level file
     * @return validated playable layout
     * @throws IOException if file I/O or level syntax/validation fails
     * @throws NullPointerException if path is null
     */
    public Board load(Path path) throws IOException {
        var lines = Files.readAllLines(Objects.requireNonNull(path, "path"), StandardCharsets.UTF_8);
        int rows = 0;
        int columns = 0;
        boolean header = false;
        var vehicles = new ArrayList<Vehicle>();
        var exits = new ArrayList<Exit>();
        int number = 0;
        try {
            for (String raw : lines) {
                number++;
                if (number == 1 && raw.startsWith("\uFEFF")) { raw = raw.substring(1); }
                String line = raw.split("#", 2)[0].strip();
                if (line.isEmpty()) { continue; }
                String[] tokens = line.split("\\s+");
                if (!header) {
                    if (tokens.length != 2) { throw new IllegalArgumentException("First record must be rows columns"); }
                    rows = Integer.parseInt(tokens[0]); columns = Integer.parseInt(tokens[1]); header = true;
                } else if (tokens[0].equals("EXIT")) {
                    if (tokens.length != 4) { throw new IllegalArgumentException("Use EXIT A|B LEFT|RIGHT|TOP|BOTTOM index"); }
                    exits.add(new Exit(PlayerType.valueOf(tokens[1]), Exit.Side.valueOf(tokens[2]), Integer.parseInt(tokens[3])));
                } else {
                    if (tokens.length != 6) { throw new IllegalArgumentException("Vehicle record needs id row column length H|V role"); }
                    vehicles.add(VehicleFactory.create(tokens[0], Integer.parseInt(tokens[1]), Integer.parseInt(tokens[2]),
                            Integer.parseInt(tokens[3]), parseOrientation(tokens[4]), VehicleType.valueOf(tokens[5])));
                }
            }
            if (!header) { throw new IllegalArgumentException("Missing dimensions"); }
            if (exits.isEmpty()) {
                // Legacy: A goes RIGHT/BOTTOM, B goes LEFT/TOP, using each hero's fixed lane.
                for (var v : vehicles) {
                    v.type().owner().ifPresent(owner -> exits.add(new Exit(owner,
                            v.orientation() == Orientation.HORIZONTAL
                                    ? (owner == PlayerType.A ? Exit.Side.RIGHT : Exit.Side.LEFT)
                                    : (owner == PlayerType.A ? Exit.Side.BOTTOM : Exit.Side.TOP),
                            v.orientation() == Orientation.HORIZONTAL ? v.row() : v.column())));
                }
            }
            return Board.playable(rows, columns, vehicles, exits);
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid level at line " + number + ": " + failure.getMessage(), failure);
        }
    }

    /**
     * Loads or reports a helpful failure and returns the matching hardcoded default.
     * @param path requested file
     * @param message destination for failure explanation
     * @return loaded level or validated default
     * @throws NullPointerException if path or message is null
     */
    public Board loadOrDefault(Path path, Consumer<String> message) {
        Objects.requireNonNull(message, "message");
        try { return load(path); }
        catch (IOException failure) {
            message.accept("Could not load level '" + path + "': " + failure.getMessage() + ". Using the hardcoded default board.");
            return DefaultBoard.create();
        }
    }

    /**
     * Parses the exact handover orientation tokens.
     * @param token H or V
     * @return corresponding immutable axis
     * @throws IllegalArgumentException if token is neither H nor V
     * @throws NullPointerException if token is null
     */
    public static Orientation parseOrientation(String token) {
        return switch (token) { case "H" -> Orientation.HORIZONTAL; case "V" -> Orientation.VERTICAL;
            default -> throw new IllegalArgumentException("Orientation must be H or V"); };
    }
}
