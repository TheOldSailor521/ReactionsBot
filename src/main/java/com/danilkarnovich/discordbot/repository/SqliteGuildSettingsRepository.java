package com.danilkarnovich.discordbot.repository;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SqliteGuildSettingsRepository implements GuildSettingsRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger(SqliteGuildSettingsRepository.class);
    private static final String UPSERT = """
            INSERT INTO guild_settings (guild_id, reaction) VALUES (?, ?)
            ON CONFLICT(guild_id) DO UPDATE SET reaction = excluded.reaction
            """;

    private final String url;

    public SqliteGuildSettingsRepository(Path file, Path legacy) {
        Path database = file.toAbsolutePath().normalize();
        url = "jdbc:sqlite:" + database;
        try {
            if (database.equals(legacy.toAbsolutePath().normalize())
                    || (Files.exists(database) && Files.exists(legacy) && Files.isSameFile(database, legacy))) {
                throw new IllegalArgumentException("SQLite and legacy JSON paths must be different");
            }
            Files.createDirectories(database.getParent());
            try (Connection connection = DriverManager.getConnection(url)) {
                initialize(connection, legacy);
            }
            LOGGER.info("Using SQLite database {}", database);
        } catch (IOException | SQLException | JSONException e) {
            throw new IllegalStateException("Cannot initialize settings in " + database, e);
        }
    }

    private static void initialize(Connection connection, Path legacy) throws SQLException, IOException {
        try (Statement statement = connection.createStatement()) {
            try (ResultSet version = statement.executeQuery("PRAGMA user_version")) {
                version.next();
                int schema = version.getInt(1);
                if (schema == 1) return;
                if (schema != 0) throw new SQLException("Unsupported settings schema " + schema);
            }
            // Commit the migration marker together with the schema and all imported rows.
            connection.setAutoCommit(false);
            try {
                statement.executeUpdate("""
                        CREATE TABLE guild_settings (
                            guild_id INTEGER PRIMARY KEY CHECK (guild_id > 0),
                            reaction TEXT NOT NULL
                        )
                        """);
                try (PreparedStatement insert = connection.prepareStatement(UPSERT)) {
                    for (var entry : LegacySettings.read(legacy).entrySet()) {
                        upsert(insert, entry.getKey(), entry.getValue());
                    }
                }
                statement.executeUpdate("PRAGMA user_version = 1");
                connection.commit();
            } catch (SQLException | IOException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    @Override
    public Map<Long, GuildSettings> findAll() throws IOException {
        var settings = new HashMap<Long, GuildSettings>();
        try (Connection connection = DriverManager.getConnection(url);
                Statement query = connection.createStatement();
                ResultSet rows = query.executeQuery("SELECT guild_id, reaction FROM guild_settings")) {
            while (rows.next()) {
                long id = rows.getLong(1);
                try {
                    settings.put(id, GuildSettings.parse(rows.getString(2)));
                } catch (IllegalArgumentException e) {
                    LOGGER.warn("Skipping invalid reaction for guild {}", id);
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
        try (Connection connection = DriverManager.getConnection(url);
                PreparedStatement statement = connection.prepareStatement(UPSERT)) {
            upsert(statement, guildId, updated);
        } catch (SQLException e) {
            throw new IOException("Cannot save settings for guild " + guildId, e);
        }
    }

    private static void upsert(PreparedStatement statement, long guildId, GuildSettings settings) throws SQLException {
        statement.setLong(1, guildId);
        statement.setString(2, settings.reaction().getName());
        statement.executeUpdate();
    }
}
