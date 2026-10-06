package com.rushhour;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.DriverManager;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/** Checks the external dependency and resource wiring required by later stages. */
class ProjectSetupTest {
    /** Verifies that the SQLite JDBC driver connects and executes SQL. */
    @Test
    void sqliteDriverExecutesQuery() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT sqlite_version(), 17")) {
            assertTrue(result.next());
            assertNotNull(result.getString(1));
            assertEquals(17, result.getInt(2));
        }
    }

    /** Verifies the runtime classpath includes the intended JUL configuration. */
    @Test
    void loggingConfigurationIsBundled() throws Exception {
        try (var input = Main.class.getResourceAsStream("/logging.properties")) {
            assertNotNull(input);
            var properties = new Properties();
            properties.load(input);
            assertEquals("java.util.logging.ConsoleHandler", properties.getProperty("handlers"));
            assertEquals("INFO", properties.getProperty(".level"));
        }
    }
}
