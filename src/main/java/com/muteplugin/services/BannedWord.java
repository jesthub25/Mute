package com.muteplugin.services;

import com.muteplugin.utils.TextUtils;

import java.util.regex.Pattern;

/**
 * Config'deki tek bir yasaklı kelime kaydı. Deseni bir kez derlenir, her mesajda yeniden kullanılır.
 */
public final class BannedWord {

    private final String word;
    private final long durationSeconds;
    private final String reason;
    private final Pattern pattern;

    public BannedWord(String word, long durationSeconds, String reason) {
        this.word = TextUtils.normalize(word).trim();
        this.durationSeconds = durationSeconds;
        this.reason = reason;
        // Önünde/arkasında harf veya rakam olmamalı: "am!" eşleşir, "arabam" eşleşmez
        this.pattern = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(this.word) + "(?![\\p{L}\\p{N}])");
    }

    public String getWord() { return word; }
    public long getDurationSeconds() { return durationSeconds; }
    public String getReason() { return reason; }

    /** @param normalizedMessage {@link TextUtils#normalize(String)} uygulanmış mesaj */
    boolean matches(String normalizedMessage) {
        return pattern.matcher(normalizedMessage).find();
    }
}
