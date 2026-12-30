package com.danilkarnovich.discordbot.repository;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import com.j256.ormlite.misc.TransactionManager;
import com.j256.ormlite.table.TableUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteDataSource;

public final class SqliteGuildSettingsRepository implements GuildSettingsRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger(SqliteGuildSettingsRepository.class);
    private final Dao<GuildSettingsEntity, Long> dao;

    public SqliteGuildSettingsRepository(Path file) {
        Path database = file.toAbsolutePath().normalize();
        try {
            Files.createDirectories(database.getParent());
            var dataSource = new SQLiteDataSource();
            dataSource.setUrl("jdbc:sqlite:" + database);
            var source = new DataSourceConnectionSource(dataSource, dataSource.getUrl());
            dao = DaoManager.createDao(source, GuildSettingsEntity.class);
            initialize(source);
            LOGGER.info("Using SQLite database {}", database);
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("Cannot initialize settings in " + database, e);
        }
    }

    private void initialize(DataSourceConnectionSource source) throws SQLException {
        long version = dao.queryRawValue("PRAGMA user_version");
        if (version == 1) return;
        if (version != 0) throw new SQLException("Unsupported settings schema " + version);
        TransactionManager.callInTransaction(source, () -> {
            TableUtils.createTable(source, GuildSettingsEntity.class);
            dao.executeRawNoArgs("PRAGMA user_version = 1");
            return null;
        });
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
