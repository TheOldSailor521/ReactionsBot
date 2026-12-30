package com.danilkarnovich.discordbot.repository;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.misc.TransactionManager;
import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SqliteGuildSettingsRepository implements GuildSettingsRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger(SqliteGuildSettingsRepository.class);
    private final Dao<GuildSettingsEntity, Long> dao;

    public SqliteGuildSettingsRepository(Dao<GuildSettingsEntity, Long> dao) {
        this.dao = dao;
    }

    @Override
    public Map<Long, GuildSettings> findAll() throws IOException {
        var settings = new HashMap<Long, GuildSettings>();
        try {
            for (var row : dao.queryForAll()) {
                try {
                    settings.put(row.guildId(), GuildSettings.parse(row.reaction()));
                } catch (IllegalArgumentException e) {
                    LOGGER.warn("Skipping invalid reaction for guild {}", row.guildId());
                }
            }
            return settings;
        } catch (SQLException e) {
            throw new IOException("Cannot load guild settings", e);
        }
    }

    @Override
    public void save(long guildId, GuildSettings updated) throws IOException {
        if (guildId <= 0) throw new IllegalArgumentException("Invalid guild ID");
        try {
            var row = new GuildSettingsEntity(guildId, updated.reaction().getName());
            // Keep ORMLite's existence check and write in the same SQLite transaction.
            TransactionManager.callInTransaction(dao.getConnectionSource(), () -> dao.createOrUpdate(row));
        } catch (SQLException e) {
            throw new IOException("Cannot save settings for guild " + guildId, e);
        }
    }
}
