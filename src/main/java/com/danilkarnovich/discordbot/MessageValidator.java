package com.danilkarnovich.discordbot;

import net.dv8tion.jda.api.entities.Message;

public class MessageValidator {
    public static boolean hasAttachment(Message message) {
        return !message.getAttachments().isEmpty();
    }

    public static boolean hasLink(Message message) {
        for (String item : message.getContentRaw().split(" ")) {
            if (isLink(item)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isLink(String string) {
        return string.matches("https?://(www\\.)?[-a-zA-Z0-9@:%._+~#=]{1,256}\\.[a-zA-Z0-9()]{1,6}\\b([-a-zA-Z0-9()@:%_+.~#?&/=]*)");
    }
}
