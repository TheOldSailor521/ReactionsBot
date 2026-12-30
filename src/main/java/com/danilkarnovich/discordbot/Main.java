package com.danilkarnovich.discordbot;

import com.danilkarnovich.discordbot.handler.CommandHandler;
import com.danilkarnovich.discordbot.handler.MessageHandler;
import com.danilkarnovich.discordbot.repository.SqliteGuildSettingsRepository;
import com.danilkarnovich.discordbot.settings.GuildSettingsManager;
import io.github.cdimascio.dotenv.Dotenv;
import java.nio.file.Path;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {
    private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String token = requireToken(dotenv.get("BOT_TOKEN"));
        String path = dotenv.get("SETTINGS_FILE_PATH", "");
        Path legacy = Path.of(path.isBlank() ? "settings.json" : path);
        String database = dotenv.get("SETTINGS_DB_PATH", "");
        Path file = database.isBlank() ? defaultDatabase(legacy) : Path.of(database);
        var repository = new SqliteGuildSettingsRepository(file, legacy);
        var settingsManager = new GuildSettingsManager(repository);

        JDA jda = JDABuilder.createDefault(token, GatewayIntent.GUILD_MESSAGES)
                .setActivity(Activity.watching("Your Messages"))
                .addEventListeners(new MessageHandler(settingsManager), new CommandHandler(settingsManager))
                .build();

        registerCommands(jda);
    }

    static Path defaultDatabase(Path legacy) {
        String name = legacy.getFileName().toString();
        return legacy.resolveSibling((name.endsWith(".json") ? name.substring(0, name.length() - 5) : name) + ".db");
    }

    static String requireToken(String token) {
        if (token == null || token.isBlank()) throw new IllegalStateException("BOT_TOKEN is required");
        return token;
    }

    private static void registerCommands(JDA jda) {
        jda.updateCommands()
                .addCommands(CommandHandler.configureCommand())
                .queue(null, error -> LOGGER.error("Failed to register commands", error));
    }
}
