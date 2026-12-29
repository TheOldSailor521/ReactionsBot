package com.danilkarnovich.discordbot.settings;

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

public class GuildSettingsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuildSettingsManager.class);
    private static final Emoji DEFAULT_REACTION = Emoji.fromUnicode("U+1F921");
    private static final GuildSettings DEFAULT_SETTINGS = new GuildSettings(DEFAULT_REACTION);

    private final Path settingsFile;
    private final HashMap<Long, GuildSettings> settingsByGuildId = new HashMap<>();

    public GuildSettingsManager(Dotenv dotenv) {
        String path = dotenv.get("SETTINGS_FILE_PATH", "settings.json");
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
            for (String guildId : data.keySet()) {
                JSONObject entry = data.getJSONObject(guildId);
                settingsByGuildId.put(Long.parseLong(guildId), new GuildSettings(
                        readReaction(entry, "reaction")));
            }
            LOGGER.info("Loaded settings for {} guilds", settingsByGuildId.size());
        } catch (IOException | JSONException | IllegalArgumentException e) {
            LOGGER.error("Failed to initialize {}", settingsFile, e);
            throw new IllegalStateException("Cannot initialize settings", e);
        }
    }

    private static Emoji readReaction(JSONObject entry, String key) {
        return entry.has(key) ? Emoji.fromUnicode(entry.getString(key)) : DEFAULT_REACTION;
    }

    public synchronized GuildSettings getSettings(long guildId) {
        return settingsByGuildId.getOrDefault(guildId, DEFAULT_SETTINGS);
    }

    public synchronized void save(long guildId, GuildSettings updated) throws IOException {
        JSONObject data = new JSONObject();
        settingsByGuildId.forEach((id, value) -> data.put(id.toString(), toJson(value)));
        data.put(Long.toString(guildId), toJson(updated));

        Path temp = Files.createTempFile(settingsFile.getParent(), "settings-", ".tmp");
        try {
            Files.writeString(temp, data.toString(4));
            Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        settingsByGuildId.put(guildId, updated);
    }

    private static JSONObject toJson(GuildSettings value) {
        return new JSONObject()
                .put("reaction", value.reaction().getName());
    }
}
