package com.danilkarnovich.discordbot.database;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseInitializerTest {
    @Test
    void generatedSchemaEnforcesGuildAndReactionConstraints(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        DatabaseInitializer.initialize(file);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO guild_settings VALUES (1, '👍')");
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO guild_settings VALUES (1, '🔥')"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO guild_settings VALUES (0, '🔥')"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO guild_settings VALUES (2, NULL)"));
        }
    }

    @Test
    void rejectsNewerSchema(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
            sql.executeUpdate("PRAGMA user_version = 2");
        }
        var error = assertThrows(IllegalStateException.class, () -> DatabaseInitializer.initialize(file));
        assertTrue(error.getCause().getMessage().contains("Unsupported settings schema 2"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement();
                var version = sql.executeQuery("PRAGMA user_version")) {
            assertTrue(version.next());
            assertEquals(2, version.getInt(1));
        }
    }

    @Test
    void initializesOnceAndPreservesData(@TempDir Path directory) throws Exception {
        var file = directory.resolve("data/settings.db");
        var dao = DatabaseInitializer.initialize(file);
        assertEquals(1, dao.queryRawValue("PRAGMA user_version"));
        dao.executeRawNoArgs("INSERT INTO guild_settings VALUES (1, '👍')");

        var reopened = DatabaseInitializer.initialize(file);
        assertEquals(1, reopened.countOf());
    }
}
