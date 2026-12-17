package com.muteplugin.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UtilsTest {

    @Test
    void parsesValidDurations() {
        assertEquals(30, TimeUtils.parseDuration("30s"));
        assertEquals(600, TimeUtils.parseDuration("10M"));
        assertEquals(86400 + 12 * 3600, TimeUtils.parseDuration("1d12h"));
    }

    @Test
    void rejectsInvalidOrHugeDurations() {
        String[] invalid = {null, "", " ", "abc", "10", "0s", "10m5", "abc10m", "10mxyz", "-5m",
                "99999999999999999999d", "9999999999d"};
        for (String input : invalid) assertEquals(-1, TimeUtils.parseDuration(input), String.valueOf(input));
    }

    @Test
    void formatsDurations() {
        assertEquals("0 Saniye", TimeUtils.formatDuration(0));
        assertEquals("1 Gün 1 Saat 1 Dakika 1 Saniye", TimeUtils.formatDuration(90061));
        assertEquals("1 Saniye", TimeUtils.formatRemaining(System.currentTimeMillis() + 500));
        assertEquals("Süresi Doldu", TimeUtils.formatRemaining(System.currentTimeMillis() - 1));
    }

    @Test
    void tabCompletionIgnoresTurkishCase() {
        assertTrue(TextUtils.startsWithIgnoreCase("Irkçılık", "ı"));
        assertTrue(TextUtils.startsWithIgnoreCase("Irkçılık", "IRK"));
        assertTrue(TextUtils.startsWithIgnoreCase("ISMAIL", "ismail"));
        assertTrue(TextUtils.startsWithIgnoreCase("gui", "GUI"));
        assertFalse(TextUtils.startsWithIgnoreCase("gui", "x"));
    }

    @Test
    void wrapsLoreWithoutLosingText() {
        assertTrue(MessageUtils.wrapLore(null, "&7").isEmpty());
        StringBuilder longWord = new StringBuilder();
        for (int i = 0; i < 100; i++) longWord.append('a');
        List<String> lines = MessageUtils.wrapLore(" " + longWord + " &cson", "&7");
        StringBuilder joined = new StringBuilder();
        for (String line : lines) joined.append(MessageUtils.strip(line));
        assertTrue(joined.toString().startsWith(longWord.toString()));
        assertTrue(joined.toString().endsWith("&cson"));
    }
}
