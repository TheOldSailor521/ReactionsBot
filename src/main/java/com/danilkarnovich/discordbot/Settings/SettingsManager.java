package com.danilkarnovich.discordbot.Settings;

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
    private static final Path SETTINGS_FILE = Path.of("settings.json");
    private static final Emoji DEFAULT_REACTION = Emoji.fromUnicode("U+1F921");
    private static final Settings DEFAULTS = new Settings(DEFAULT_REACTION, DEFAULT_REACTION, DEFAULT_REACTION);

    private final HashMap<Long, Settings> settings = new HashMap<>();

    public SettingsManager() {
        try {
            if (Files.notExists(SETTINGS_FILE)) {
                Files.writeString(SETTINGS_FILE, "{}", java.nio.file.StandardOpenOption.CREATE_NEW);
                LOGGER.info("Created empty settings file");
                return;
            }
            JSONObject data = new JSONObject(Files.readString(SETTINGS_FILE));
            for (String id : data.keySet()) {
                JSONObject entry = data.getJSONObject(id);
                settings.put(Long.parseLong(id), new Settings(
                        reaction(entry, "plainTextReaction"),
                        reaction(entry, "attachmentReaction"),
                        reaction(entry, "linkReaction")));
            }
            LOGGER.info("Loaded settings for {} guilds", settings.size());
        } catch (IOException | JSONException | IllegalArgumentException e) {
            LOGGER.error("Failed to initialize {}", SETTINGS_FILE, e);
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

        Path temp = Files.createTempFile(Path.of("."), "settings-", ".tmp");
        try {
            Files.writeString(temp, data.toString(4));
            Files.move(temp, SETTINGS_FILE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        settings.put(guildId, updated);
    }

    private static JSONObject toJson(Settings value) {
        return new JSONObject()
                .put("plainTextReaction", value.plainTextReaction().getName())
                .put("attachmentReaction", value.attachmentReaction().getName())
                .put("linkReaction", value.linkReaction().getName());
    }
}
