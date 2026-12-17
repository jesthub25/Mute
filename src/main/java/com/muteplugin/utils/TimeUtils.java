package com.muteplugin.utils;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TimeUtils {

    /** Üst sınır (100 yıl): daha büyük değerler zaman hesabını taşırabilir. */
    private static final long MAX_SECONDS = TimeUnit.DAYS.toSeconds(36500);

    // DateTimeFormatter thread-safe'tir (SimpleDateFormat değildir)
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    // En fazla 10 hane: Long.parseLong taşamaz
    private static final Pattern DURATION_PART = Pattern.compile("(\\d{1,10})([smhd])");
    private static final Pattern DURATION_FULL = Pattern.compile("(?:\\d{1,10}[smhd]){1,4}");

    private TimeUtils() {}

    /**
     * "1d", "12h", "30m", "60s", "1d12h" gibi süre string'ini saniyeye çevirir.
     * Geçersiz format veya aşırı büyük değer için -1 döner.
     */
    public static long parseDuration(String input) {
        if (input == null) return -1;
        String value = input.trim().toLowerCase(Locale.ROOT);
        if (!DURATION_FULL.matcher(value).matches()) return -1;

        long totalSeconds = 0;
        Matcher matcher = DURATION_PART.matcher(value);
        while (matcher.find()) {
            totalSeconds += Long.parseLong(matcher.group(1)) * unitSeconds(matcher.group(2).charAt(0));
        }
        return totalSeconds > 0 && totalSeconds <= MAX_SECONDS ? totalSeconds : -1;
    }

    private static long unitSeconds(char unit) {
        switch (unit) {
            case 'd': return 86400L;
            case 'h': return 3600L;
            case 'm': return 60L;
            default:  return 1L;
        }
    }

    /**
     * Saniyeyi "X Gün Y Saat Z Dakika A Saniye" formatına çevirir.
     */
    public static String formatDuration(long seconds) {
        if (seconds <= 0) return "0 Saniye";
        long days    = seconds / 86400L;
        long hours   = seconds % 86400L / 3600L;
        long minutes = seconds % 3600L / 60L;
        long secs    = seconds % 60L;

        StringBuilder sb = new StringBuilder();
        if (days    > 0) sb.append(days).append(" Gün ");
        if (hours   > 0) sb.append(hours).append(" Saat ");
        if (minutes > 0) sb.append(minutes).append(" Dakika ");
        if (secs    > 0) sb.append(secs).append(" Saniye");
        return sb.toString().trim();
    }

    /**
     * Milisaniye timestamp'i "dd/MM/yyyy HH:mm:ss" formatına çevirir.
     */
    public static String formatTimestamp(long timestamp) {
        if (timestamp <= 0) return "Bilinmiyor";
        return DATE_FORMAT.format(Instant.ofEpochMilli(timestamp));
    }

    /**
     * Bitiş zamanından kalan süreyi formatlar (yukarı yuvarlar, son saniyede "1 Saniye" görünür).
     */
    public static String formatRemaining(long expireTimeMs) {
        long remainingMs = expireTimeMs - System.currentTimeMillis();
        if (remainingMs <= 0) return "Süresi Doldu";
        return formatDuration((remainingMs + 999L) / 1000L);
    }
}
