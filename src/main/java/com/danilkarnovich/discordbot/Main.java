package com.danilkarnovich.discordbot;

import com.danilkarnovich.discordbot.handler.CommandHandler;
import com.danilkarnovich.discordbot.handler.MessageHandler;
import com.danilkarnovich.discordbot.settings.GuildSettingsManager;
import io.github.cdimascio.dotenv.Dotenv;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.requests.GatewayIntent;

public class Main {
    public static void main(String[] args) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        GuildSettingsManager settingsManager = new GuildSettingsManager(dotenv);

        JDA jda = JDABuilder.createDefault(dotenv.get("BOT_TOKEN"), GatewayIntent.GUILD_MESSAGES)
                .setActivity(Activity.watching("Your Messages"))
                .build();

        jda.addEventListener(new MessageHandler(settingsManager));
        jda.addEventListener(new CommandHandler(jda, settingsManager));
    }
}
