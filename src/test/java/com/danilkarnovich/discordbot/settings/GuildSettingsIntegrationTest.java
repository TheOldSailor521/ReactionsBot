package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;

import com.danilkarnovich.discordbot.database.DatabaseInitializer;
import com.danilkarnovich.discordbot.repository.SqliteGuildSettingsRepository;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

class GuildSettingsIntegrationTest {
    @Test
    void concurrentWritesToDifferentGuildsSurviveRestart() throws Exception {
        var service = openSettings();
        var first = GuildSettings.parse("👍");
        var second = GuildSettings.parse("❤️");
        saveTogether(service, 1, first, 2, second);

        var restarted = openSettings();
        assertEquals(first, service.getSettings(1));
        assertEquals(second, service.getSettings(2));
        assertEquals(first, restarted.getSettings(1));
        assertEquals(second, restarted.getSettings(2));
    }

    @Test
    void concurrentUpdatesToOneGuildKeepCacheAndDatabaseInSync() throws Exception {
        var service = openSettings();
        service.save(42, GuildSettings.parse("🔥"));
        var first = GuildSettings.parse("👍");
        var second = GuildSettings.parse("❤️");
        saveTogether(service, 42, first, 42, second);

        var cached = service.getSettings(42);
        assertTrue(Set.of(first, second).contains(cached));
        assertEquals(cached, openSettings().getSettings(42));
    }

    private static void saveTogether(
            GuildSettingsService service, long id1, GuildSettings first, long id2, GuildSettings second)
            throws Exception {
        var start = new CyclicBarrier(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                service.save(id1, first);
                return null;
            });
            var b = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                service.save(id2, second);
                return null;
            });
            a.get(15, TimeUnit.SECONDS);
            b.get(15, TimeUnit.SECONDS);
        }
    }

    @Test
    void lockedDatabasePreservesCachedAndStoredReactionUntilRetry() throws Exception {
        var service = openSettings();
        var previous = GuildSettings.parse("👍");
        var updated = GuildSettings.parse("❤️");
        service.save(42, previous);
        try (var writer = DriverManager.getConnection("jdbc:sqlite:" + database);
                var sql = writer.createStatement()) {
            sql.execute("BEGIN IMMEDIATE");
            var error = assertThrows(IOException.class, () -> service.save(42, updated));
            Throwable cause = error;
            while (cause.getCause() != null) cause = cause.getCause();
            assertEquals(
                    SQLiteErrorCode.SQLITE_BUSY,
                    assertInstanceOf(SQLiteException.class, cause).getResultCode());
            assertEquals(previous, service.getSettings(42));
            sql.execute("ROLLBACK");
        }
        assertEquals(previous, openSettings().getSettings(42));
        service.save(42, updated);
        assertEquals(updated, service.getSettings(42));
        assertEquals(updated, openSettings().getSettings(42));
    }

    @Test
    void skipsInvalidStoredReactionAndAllowsCorrection() throws Exception {
        openSettings().save(1, GuildSettings.parse("👍"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO guild_settings (guild_id, reaction) VALUES (2, 'bad')");
        }
        var service = openSettings();
        assertEquals(GuildSettings.parse("👍"), service.getSettings(1));
        assertEquals(GuildSettings.parse("🤡"), service.getSettings(2));
        service.save(2, GuildSettings.parse("❤️"));
        assertEquals(GuildSettings.parse("❤️"), openSettings().getSettings(2));
    }

    @TempDir
    Path directory;

    private Path database;

    private GuildSettingsService openSettings() {
        return new GuildSettingsService(new SqliteGuildSettingsRepository(DatabaseInitializer.initialize(database)));
    }

    @BeforeEach
    void configureStorage() {
        database = directory.resolve("data/settings.db");
    }

    @Test
    void createsEmptyDatabase() throws Exception {
        openSettings();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT count(*) FROM guild_settings")) {
            assertTrue(rows.next());
            assertEquals(0, rows.getInt(1));
        }
    }

    @Test
    void restoresUnicodeReactionAfterRestart() throws IOException {
        GuildSettings settings = new GuildSettings(Emoji.fromUnicode("👩🏽‍💻"));
        openSettings().save(42, settings);

        assertEquals(settings, openSettings().getSettings(42));
    }

    @Test
    void updatingOneGuildPreservesOtherGuilds() throws IOException {
        GuildSettingsService service = openSettings();
        GuildSettings first = new GuildSettings(Emoji.fromUnicode("👍"));
        GuildSettings second = new GuildSettings(Emoji.fromUnicode("❤️"));
        service.save(1, second);
        service.save(2, second);
        service.save(1, first);

        GuildSettingsService restarted = openSettings();
        assertEquals(first, restarted.getSettings(1));
        assertEquals(second, restarted.getSettings(2));
    }

    @Test
    void failedSaveKeepsPreviousReactionInMemoryAndOnDisk() throws Exception {
        var service = openSettings();
        var previous = GuildSettings.parse("👍");
        service.save(42, previous);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TRIGGER reject_update BEFORE UPDATE ON guild_settings
                    BEGIN SELECT RAISE(ABORT, 'write rejected'); END
                    """);
        }
        var error = assertThrows(IOException.class, () -> service.save(42, GuildSettings.parse("❤️")));
        assertInstanceOf(SQLException.class, error.getCause());
        assertEquals(previous, service.getSettings(42));
        assertEquals(previous, openSettings().getSettings(42));
    }
}
