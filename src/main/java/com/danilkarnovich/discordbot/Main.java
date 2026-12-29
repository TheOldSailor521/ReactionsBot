package com.danilkarnovich.discordbot;

import com.danilkarnovich.discordbot.Settings.SettingsManager;
import io.github.cdimascio.dotenv.Dotenv;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.requests.GatewayIntent;

import java.util.EnumSet;

public class Main {
    public static JDA api;
    public static SettingsManager settings;

    public static void main(String[] args) {
        Dotenv env = Dotenv.configure().ignoreIfMissing().load();
        settings = new SettingsManager(env);

        EnumSet<GatewayIntent> intents = EnumSet.of(
                GatewayIntent.GUILD_MESSAGES,
                GatewayIntent.MESSAGE_CONTENT,
                GatewayIntent.GUILD_MESSAGE_REACTIONS
        );

        api = JDABuilder.createDefault(env.get("BOT_TOKEN"), intents)
                .setActivity(Activity.watching("Your Messages"))
                .build();

        api.addEventListener(new MessageHandler());
        api.addEventListener(new CommandHandler());
    }
}
