package com.muteplugin.utils;

import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;

public final class MessageUtils {

    private static final int LORE_WIDTH = 40;

    private MessageUtils() {}

    /**
     * '&' renk kodlarını Minecraft renk kodlarına çevirir.
     */
    public static String colorize(String message) {
        if (message == null) return "";
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * Tüm renk kodlarını kaldırır (düz metin).
     */
    public static String strip(String message) {
        if (message == null) return "";
        return ChatColor.stripColor(message);
    }

    /**
     * Uzun metni Minecraft lore için en fazla 40 karakterlik satırlara böler.
     * Metin oyuncudan geldiği için içindeki '&' kodları bilerek renge çevrilmez.
     */
    public static List<String> wrapLore(String text, String colorCode) {
        List<String> lines = new ArrayList<>();
        String rest = strip(text).trim();
        String color = colorize(colorCode);
        while (rest.length() > LORE_WIDTH) {
            int splitAt = rest.lastIndexOf(' ', LORE_WIDTH);
            if (splitAt <= 0) splitAt = LORE_WIDTH;
            lines.add(color + rest.substring(0, splitAt));
            rest = rest.substring(splitAt).trim();
        }
        if (!rest.isEmpty()) lines.add(color + rest);
        return lines;
    }
}
