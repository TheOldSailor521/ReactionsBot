package com.danilkarnovich.discordbot.Settings;

import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;

public class SettingsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(SettingsManager.class);
    private static final String SETTINGS_FILE = "settings.json";
    private static final Emoji DEFAULT_REACTION = Emoji.fromUnicode("U+1F921");

    private final HashMap<Long, Settings> settings;

    public SettingsManager() {
        this.settings = new HashMap<>();

        try {
            JSONObject loadedSetting = new JSONObject(new String(Files.readAllBytes(Path.of(SETTINGS_FILE))));

            loadedSetting.keySet().forEach(id -> {
                JSONObject o = loadedSetting.getJSONObject(id);

                settings.put(Long.parseLong(id), new Settings(this,
                        o.has("plainTextReaction") ? Emoji.fromUnicode(o.getString("plainTextReaction")) : DEFAULT_REACTION,
                        o.has("attachmentReaction") ? Emoji.fromUnicode(o.getString("attachmentReaction")) : DEFAULT_REACTION,
                        o.has("linkReaction") ? Emoji.fromUnicode(o.getString("linkReaction")) : DEFAULT_REACTION
                ));
            });
        } catch (NoSuchFileException e) {
            LOGGER.info("Creating empty settings file");
            try {
                Files.write(Path.of(SETTINGS_FILE), new JSONObject().toString(4).getBytes());
            } catch (IOException ex) {
                LOGGER.error("Failed to create settings file " + e);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to load settings " + e);
        }

        LOGGER.info("Settings loaded successfully");
    }

    public Settings getSettings(Long guildId) {
        return settings.computeIfAbsent(guildId, id -> createDefaultSettings());
    }

    public Settings getSettings(Guild guild) {
        return getSettings(guild.getIdLong());
    }

    private Settings createDefaultSettings() {
        return new Settings(this, DEFAULT_REACTION, DEFAULT_REACTION, DEFAULT_REACTION);
    }

    protected void writeSettings() {
        JSONObject object = new JSONObject();
        settings.keySet().forEach(key -> {
            JSONObject o = new JSONObject();
            Settings s = settings.get(key);

            if (s.getPlainTextReaction() != DEFAULT_REACTION) {
                o.put("plainTextReaction", s.getPlainTextReaction());
            }
            if (s.getAttachmentReaction() != DEFAULT_REACTION) {
                o.put("attachmentReaction", s.getAttachmentReaction());
            }
            if (s.getLinkReaction() != DEFAULT_REACTION) {
                o.put("linkReaction", s.getLinkReaction());
            }
        });

        try {
            Files.write(Path.of(SETTINGS_FILE), object.toString(4).getBytes());
        } catch (IOException e) {
            LOGGER.error("Failed to write settings " + e);
        }
    }
}
