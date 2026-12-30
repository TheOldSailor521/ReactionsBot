package com.danilkarnovich.discordbot.repository;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONParserConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class LegacySettings {
    private static final Logger LOGGER = LoggerFactory.getLogger(LegacySettings.class);

    private LegacySettings() {}

    static Map<Long, GuildSettings> read(Path file) throws IOException {
        var result = new HashMap<Long, GuildSettings>();
        if (Files.notExists(file)) return result;
        var json = new JSONObject(Files.readString(file), new JSONParserConfiguration().withStrictMode());
        for (String key : json.keySet()) {
            try {
                long id = Long.parseLong(key);
                if (id <= 0 || !Long.toString(id).equals(key)) throw new IllegalArgumentException("Invalid guild ID");
                var entry = json.getJSONObject(key);
                if (entry.has("reaction")) result.put(id, GuildSettings.parse(entry.getString("reaction")));
            } catch (JSONException | IllegalArgumentException e) {
                LOGGER.warn("Skipping invalid settings for guild {}", key);
            }
        }
        return result;
    }
}
