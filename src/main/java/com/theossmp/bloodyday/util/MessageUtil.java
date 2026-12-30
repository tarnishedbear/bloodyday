package com.theossmp.bloodyday.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class MessageUtil {

    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.legacyAmpersand();

    private MessageUtil() {}

    public static Component color(String text) {
        if (text == null) return Component.empty();
        return LEGACY.deserialize(text);
    }

    public static void broadcast(String text) {
        Bukkit.getServer().sendMessage(color(text));
    }

    public static void playSound(Player player, String soundName) {
        if (player == null || soundName == null || soundName.isBlank()) return;
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase());
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
    }

    public static String formatDuration(long seconds) {
        long clamped = Math.max(0, seconds);
        long mins = clamped / 60;
        long secs = clamped % 60;
        if (mins > 0 && secs > 0) return mins + "m " + secs + "s";
        if (mins > 0) return mins + " minute" + (mins == 1 ? "" : "s");
        return secs + "s";
    }
}
