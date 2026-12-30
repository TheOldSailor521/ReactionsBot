package com.danilkarnovich.discordbot.repository;

import static org.junit.jupiter.api.Assertions.*;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteGuildSettingsRepositoryTest {
    @Test
    void readsAndUpdatesExistingVersionOneDatabase(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        long id = 123456789012345678L;
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    CREATE TABLE guild_settings (
                        guild_id INTEGER PRIMARY KEY CHECK (guild_id > 0),
                        reaction TEXT NOT NULL
                    )
                    """);
            sql.executeUpdate("PRAGMA user_version = 1");
            sql.executeUpdate("INSERT INTO guild_settings VALUES (123456789012345678, '👍')");
        }

        GuildSettingsRepository repository = new SqliteGuildSettingsRepository(file);
        assertEquals(Map.of(id, GuildSettings.parse("👍")), repository.findAll());
        var updated = GuildSettings.parse("👩🏽‍💻");
        repository.save(id, updated);
        assertEquals(Map.of(id, updated), new SqliteGuildSettingsRepository(file).findAll());
    }

    @Test
    void generatedSchemaEnforcesGuildAndReactionConstraints(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        new SqliteGuildSettingsRepository(file).save(1, GuildSettings.parse("👍"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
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
        var error = assertThrows(IllegalStateException.class, () -> new SqliteGuildSettingsRepository(file));
        assertTrue(error.getCause().getMessage().contains("Unsupported settings schema 2"));
    }
}
