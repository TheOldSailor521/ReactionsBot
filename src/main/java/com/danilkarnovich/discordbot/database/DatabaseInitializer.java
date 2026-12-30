package com.danilkarnovich.discordbot.database;

import com.danilkarnovich.discordbot.repository.GuildSettingsEntity;
import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import com.j256.ormlite.misc.TransactionManager;
import com.j256.ormlite.table.TableUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteDataSource;

public final class DatabaseInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseInitializer.class);
    private static final int SCHEMA_VERSION = 1;

    private DatabaseInitializer() {}

    public static Dao<GuildSettingsEntity, Long> initialize(Path file) {
        Path database = file.toAbsolutePath().normalize();
        try {
            Files.createDirectories(database.getParent());
            var dataSource = new SQLiteDataSource();
            dataSource.setUrl("jdbc:sqlite:" + database);
            var source = new DataSourceConnectionSource(dataSource, dataSource.getUrl());
            Dao<GuildSettingsEntity, Long> dao = DaoManager.createDao(source, GuildSettingsEntity.class);
            initializeSchema(dao);
            LOGGER.info("Using SQLite database {}", database);
            return dao;
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("Cannot initialize settings in " + database, e);
        }
    }

    private static void initializeSchema(Dao<GuildSettingsEntity, Long> dao) throws SQLException {
        long version = dao.queryRawValue("PRAGMA user_version");
        if (version == SCHEMA_VERSION) return;
        if (version != 0) throw new SQLException("Unsupported settings schema " + version);
        var source = dao.getConnectionSource();
        TransactionManager.callInTransaction(source, () -> {
            TableUtils.createTable(source, GuildSettingsEntity.class);
            dao.executeRawNoArgs("PRAGMA user_version = " + SCHEMA_VERSION);
            return null;
        });
    }
}
