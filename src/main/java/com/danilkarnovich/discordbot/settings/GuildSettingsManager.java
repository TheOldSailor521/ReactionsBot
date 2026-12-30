package com.danilkarnovich.discordbot.settings;

import com.danilkarnovich.discordbot.repository.GuildSettingsRepository;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildSettingsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuildSettingsManager.class);
    private static final GuildSettings DEFAULT_SETTINGS = GuildSettings.parse("🤡");

    private final GuildSettingsRepository repository;
    private final Map<Long, GuildSettings> settingsByGuildId;

    public GuildSettingsManager(GuildSettingsRepository repository) {
        this.repository = repository;
        try {
            settingsByGuildId = new ConcurrentHashMap<>(repository.findAll());
            LOGGER.info("Loaded settings for {} guilds", settingsByGuildId.size());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load guild settings", e);
        }
    }

    public GuildSettings getSettings(long guildId) {
        return settingsByGuildId.getOrDefault(guildId, DEFAULT_SETTINGS);
    }

    public synchronized void save(long guildId, GuildSettings updated) throws IOException {
        repository.save(guildId, updated);
        settingsByGuildId.put(guildId, updated);
    }
}
