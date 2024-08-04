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
    public static SettingsManager settings = new SettingsManager();

    public static void main(String[] args) {
        EnumSet<GatewayIntent> intents = EnumSet.of(
                // Enables MessageReceivedEvent for guild (also known as servers)
                GatewayIntent.GUILD_MESSAGES,
                // Enables access to message.getContentRaw()
                GatewayIntent.MESSAGE_CONTENT,
                // Enables MessageReactionAddEvent for guild
                GatewayIntent.GUILD_MESSAGE_REACTIONS

        );

        api = JDABuilder.createDefault(Dotenv.load().get("BOT_TOKEN"), intents)
                .setActivity(Activity.watching("Your Messages"))
                .build();

        api.addEventListener(new MessageHandler());
        api.addEventListener(new CommandHandler());
    }
}
