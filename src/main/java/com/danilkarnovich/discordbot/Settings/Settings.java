package com.danilkarnovich.discordbot.Settings;

import net.dv8tion.jda.api.entities.emoji.Emoji;

public class Settings {
    private final SettingsManager manager;
    private Emoji plainTextReaction;
    private Emoji attachmentReaction;
    private Emoji linkReaction;

    public Settings(SettingsManager manager, Emoji plainTextReaction, Emoji attachmentReaction, Emoji linkReaction) {
        this.manager = manager;
        this.plainTextReaction = plainTextReaction;
        this.attachmentReaction = attachmentReaction;
        this.linkReaction = linkReaction;
    }

    public SettingsManager getManager() {
        return manager;
    }

    public Emoji getPlainTextReaction() {
        return plainTextReaction;
    }

    public void setPlainTextReaction(Emoji plainTextReaction) {
        this.plainTextReaction = plainTextReaction;
        manager.writeSettings();
    }

    public Emoji getAttachmentReaction() {
        return attachmentReaction;
    }

    public void setAttachmentReaction(Emoji attachmentReaction) {
        this.attachmentReaction = attachmentReaction;
        manager.writeSettings();
    }

    public Emoji getLinkReaction() {
        return linkReaction;
    }

    public void setLinkReaction(Emoji linkReaction) {
        this.linkReaction = linkReaction;
        manager.writeSettings();
    }
}
