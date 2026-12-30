package com.danilkarnovich.discordbot.repository;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import java.io.IOException;
import java.util.Map;

public interface GuildSettingsRepository {
    Map<Long, GuildSettings> findAll() throws IOException;

    void save(long guildId, GuildSettings settings) throws IOException;
}
