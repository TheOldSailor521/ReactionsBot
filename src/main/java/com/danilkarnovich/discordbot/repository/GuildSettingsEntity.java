package com.danilkarnovich.discordbot.repository;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

@DatabaseTable(tableName = "guild_settings")
public final class GuildSettingsEntity {
    @DatabaseField(columnName = "guild_id", id = true, columnDefinition = "INTEGER CHECK (guild_id > 0)")
    private long guildId;

    @DatabaseField(canBeNull = false, columnDefinition = "TEXT NOT NULL")
    private String reaction;

    // ORMLite constructs rows reflectively.
    GuildSettingsEntity() {}

    GuildSettingsEntity(long guildId, String reaction) {
        this.guildId = guildId;
        this.reaction = reaction;
    }

    long guildId() {
        return guildId;
    }

    String reaction() {
        return reaction;
    }
}
