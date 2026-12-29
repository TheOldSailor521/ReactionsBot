package com.danilkarnovich.discordbot.settings;

import java.io.IOException;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONParserConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildSettingsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuildSettingsManager.class);
    private static final String REACTION_KEY = "reaction";
    private static final GuildSettings DEFAULT_SETTINGS = new GuildSettings(Emoji.fromUnicode("U+1F921"));

    private final Path settingsFile;
    private final Map<Long, GuildSettings> settingsByGuildId = new ConcurrentHashMap<>();
    private final JSONObject invalidEntries = new JSONObject();

    public GuildSettingsManager(Path file) {
        settingsFile = file.toAbsolutePath().normalize();
        LOGGER.info("Using settings file {}", settingsFile);
        try {
            if (Files.notExists(settingsFile)) {
                Files.createDirectories(settingsFile.getParent());
                Files.writeString(settingsFile, "{}", StandardOpenOption.CREATE_NEW);
                LOGGER.info("Created empty settings file");
                return;
            }
            JSONObject data =
                    new JSONObject(Files.readString(settingsFile), new JSONParserConfiguration().withStrictMode());
            for (String guildId : data.keySet()) {
                try {
                    long id = Long.parseLong(guildId);
                    if (id <= 0 || !Long.toString(id).equals(guildId))
                        throw new IllegalArgumentException("Invalid guild ID");
                    settingsByGuildId.put(id, fromJson(data.getJSONObject(guildId)));
                } catch (JSONException | IllegalArgumentException e) {
                    invalidEntries.put(guildId, data.get(guildId));
                    LOGGER.warn("Skipping invalid settings for guild {}", guildId);
                }
            }
            LOGGER.info("Loaded settings for {} guilds", settingsByGuildId.size());
        } catch (IOException | JSONException | IllegalArgumentException e) {
            LOGGER.error("Failed to initialize {}", settingsFile, e);
            throw new IllegalStateException("Cannot initialize settings", e);
        }
    }

    public GuildSettings getSettings(long guildId) {
        return settingsByGuildId.getOrDefault(guildId, DEFAULT_SETTINGS);
    }

    public synchronized void save(long guildId, GuildSettings updated) throws IOException {
        if (guildId <= 0) throw new IllegalArgumentException("Invalid guild ID");
        JSONObject data = new JSONObject();
        invalidEntries.keySet().forEach(key -> data.put(key, invalidEntries.get(key)));
        settingsByGuildId.forEach((id, value) -> data.put(id.toString(), toJson(value)));
        data.put(Long.toString(guildId), toJson(updated));

        writeSettings(data);
        settingsByGuildId.put(guildId, updated);
    }

    private void writeSettings(JSONObject data) throws IOException {
        Path temp = Files.createTempFile(settingsFile.getParent(), "settings-", ".tmp");
        try {
            Files.writeString(temp, data.toString(4));
            try {
                Files.move(temp, settingsFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                LOGGER.warn("Atomic move unavailable for {}, using regular replacement", settingsFile);
                Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static GuildSettings fromJson(JSONObject entry) {
        return entry.has(REACTION_KEY) ? GuildSettings.parse(entry.getString(REACTION_KEY)) : DEFAULT_SETTINGS;
    }

    private static JSONObject toJson(GuildSettings value) {
        return new JSONObject().put(REACTION_KEY, value.reaction().getName());
    }
}
