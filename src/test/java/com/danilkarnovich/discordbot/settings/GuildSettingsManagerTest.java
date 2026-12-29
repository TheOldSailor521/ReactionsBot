package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuildSettingsManagerTest {
    @TempDir
    Path directory;

    private Path file;

    @BeforeEach
    void configureStorage() {
        file = directory.resolve("data/settings.json");
    }

    @Test
    void createsMissingDirectoriesAndEmptyFile() throws IOException {
        new GuildSettingsManager(file);

        assertTrue(new JSONObject(Files.readString(file)).isEmpty());
    }

    @Test
    void usesDefaultReactionForUnknownGuild() {
        GuildSettingsManager manager = new GuildSettingsManager(file);

        assertEquals("🤡", manager.getSettings(42).reaction().getName());
    }

    @Test
    void usesDefaultReactionWhenStoredGuildHasNoReaction() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"42\": {}}");

        assertEquals(
                "🤡", new GuildSettingsManager(file).getSettings(42).reaction().getName());
    }

    @Test
    void restoresUnicodeReactionAfterRestart() throws IOException {
        GuildSettings settings = new GuildSettings(Emoji.fromUnicode("👩🏽‍💻"));
        new GuildSettingsManager(file).save(42, settings);

        JSONObject data = new JSONObject(Files.readString(file));
        assertEquals("👩🏽‍💻", data.getJSONObject("42").getString("reaction"));
        assertEquals(settings, new GuildSettingsManager(file).getSettings(42));
    }

    @Test
    void updatingOneGuildPreservesOtherGuilds() throws IOException {
        GuildSettingsManager manager = new GuildSettingsManager(file);
        GuildSettings first = new GuildSettings(Emoji.fromUnicode("👍"));
        GuildSettings second = new GuildSettings(Emoji.fromUnicode("❤️"));
        manager.save(1, second);
        manager.save(2, second);
        manager.save(1, first);

        GuildSettingsManager restarted = new GuildSettingsManager(file);
        assertEquals(first, restarted.getSettings(1));
        assertEquals(second, restarted.getSettings(2));
    }

    @Test
    void rejectsMalformedJsonWithoutOverwritingIt() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{");

        var error = assertThrows(IllegalStateException.class, () -> new GuildSettingsManager(file));
        assertInstanceOf(JSONException.class, error.getCause());
        assertEquals("{", Files.readString(file));
    }

    @Test
    void failedSaveKeepsPreviousReactionAndCleansUpTemporaryFile() throws IOException {
        GuildSettingsManager manager = new GuildSettingsManager(file);
        GuildSettings previous = new GuildSettings(Emoji.fromUnicode("👍"));
        manager.save(42, previous);

        // A non-empty directory cannot be replaced by the temporary file.
        Files.delete(file);
        Files.createDirectory(file);
        Files.createFile(file.resolve("blocker"));

        assertThrows(IOException.class, () -> manager.save(42, new GuildSettings(Emoji.fromUnicode("❤️"))));
        assertEquals(previous, manager.getSettings(42));
        try (var files = Files.list(file.getParent())) {
            assertEquals(1, files.count());
        }
    }
}
