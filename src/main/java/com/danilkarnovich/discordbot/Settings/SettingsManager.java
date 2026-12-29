package com.danilkarnovich.discordbot.Settings;

import io.github.cdimascio.dotenv.Dotenv;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;

public class SettingsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(SettingsManager.class);
    private static final Emoji DEFAULT_REACTION = Emoji.fromUnicode("U+1F921");
    private static final Settings DEFAULTS = new Settings(DEFAULT_REACTION);

    private final Path settingsFile;
    private final HashMap<Long, Settings> settings = new HashMap<>();

    public SettingsManager(Dotenv env) {
        String path = env.get("SETTINGS_FILE_PATH", "settings.json");
        settingsFile = Path.of(path.isBlank() ? "settings.json" : path).toAbsolutePath().normalize();
        LOGGER.info("Using settings file {}", settingsFile);
        try {
            if (Files.notExists(settingsFile)) {
                Files.createDirectories(settingsFile.getParent());
                Files.writeString(settingsFile, "{}", java.nio.file.StandardOpenOption.CREATE_NEW);
                LOGGER.info("Created empty settings file");
                return;
            }
            JSONObject data = new JSONObject(Files.readString(settingsFile));
            for (String id : data.keySet()) {
                JSONObject entry = data.getJSONObject(id);
                settings.put(Long.parseLong(id), new Settings(
                        reaction(entry, "reaction")));
            }
            LOGGER.info("Loaded settings for {} guilds", settings.size());
        } catch (IOException | JSONException | IllegalArgumentException e) {
            LOGGER.error("Failed to initialize {}", settingsFile, e);
            throw new IllegalStateException("Cannot initialize settings", e);
        }
    }

    private static Emoji reaction(JSONObject entry, String key) {
        return entry.has(key) ? Emoji.fromUnicode(entry.getString(key)) : DEFAULT_REACTION;
    }

    public synchronized Settings getSettings(long guildId) {
        return settings.getOrDefault(guildId, DEFAULTS);
    }

    public synchronized void save(long guildId, Settings updated) throws IOException {
        JSONObject data = new JSONObject();
        settings.forEach((id, value) -> data.put(id.toString(), toJson(value)));
        data.put(Long.toString(guildId), toJson(updated));

        Path temp = Files.createTempFile(settingsFile.getParent(), "settings-", ".tmp");
        try {
            Files.writeString(temp, data.toString(4));
            Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        settings.put(guildId, updated);
    }

    private static JSONObject toJson(Settings value) {
        return new JSONObject()
                .put("reaction", value.reaction().getName());
    }
}
