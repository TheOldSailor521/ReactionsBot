package com.danilkarnovich.discordbot.Settings;

import io.github.cdimascio.dotenv.Dotenv;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SettingsManagerTest {
    @TempDir
    Path directory;

    private Path file;
    private Dotenv env;

    @BeforeEach
    void configureStorage() throws IOException {
        file = directory.resolve("data/settings.json");
        Files.writeString(directory.resolve(".env"), "SETTINGS_FILE_PATH=\"" + file.toString().replace('\\', '/') + "\"");
        env = Dotenv.configure().directory(directory.toString()).load();
        assertEquals(file, Path.of(env.get("SETTINGS_FILE_PATH")));
    }

    @Test
    void createsMissingDirectoriesAndEmptyFile() throws IOException {
        new SettingsManager(env);

        assertTrue(new JSONObject(Files.readString(file)).isEmpty());
    }

    @Test
    void usesDefaultReactionForUnknownGuild() {
        SettingsManager manager = new SettingsManager(env);

        assertEquals("🤡", manager.getSettings(42).reaction().getName());
    }

    @Test
    void restoresUnicodeReactionAfterRestart() throws IOException {
        Settings settings = new Settings(Emoji.fromUnicode("👩🏽‍💻"));
        new SettingsManager(env).save(42, settings);

        JSONObject data = new JSONObject(Files.readString(file));
        assertEquals("👩🏽‍💻", data.getJSONObject("42").getString("reaction"));
        assertEquals(settings, new SettingsManager(env).getSettings(42));
    }

    @Test
    void updatingOneGuildPreservesOtherGuilds() throws IOException {
        SettingsManager manager = new SettingsManager(env);
        Settings first = new Settings(Emoji.fromUnicode("👍"));
        Settings second = new Settings(Emoji.fromUnicode("❤️"));
        manager.save(1, second);
        manager.save(2, second);
        manager.save(1, first);

        SettingsManager restarted = new SettingsManager(env);
        assertEquals(first, restarted.getSettings(1));
        assertEquals(second, restarted.getSettings(2));
    }

    @Test
    void rejectsMalformedJsonWithoutOverwritingIt() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{");

        var error = assertThrows(IllegalStateException.class, () -> new SettingsManager(env));
        assertInstanceOf(JSONException.class, error.getCause());
        assertEquals("{", Files.readString(file));
    }

    @Test
    void failedSaveKeepsPreviousReactionAndCleansUpTemporaryFile() throws IOException {
        SettingsManager manager = new SettingsManager(env);
        Settings previous = new Settings(Emoji.fromUnicode("👍"));
        manager.save(42, previous);

        // A non-empty directory cannot be replaced by the temporary file.
        Files.delete(file);
        Files.createDirectory(file);
        Files.createFile(file.resolve("blocker"));

        assertThrows(IOException.class, () -> manager.save(42, new Settings(Emoji.fromUnicode("❤️"))));
        assertEquals(previous, manager.getSettings(42));
        try (var files = Files.list(file.getParent())) {
            assertEquals(1, files.count());
        }
    }
}
