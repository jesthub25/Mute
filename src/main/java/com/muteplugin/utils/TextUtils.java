package com.muteplugin.utils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Sunucunun sistem dilinden bağımsız, Türkçe farkında metin yardımcıları.
 */
public final class TextUtils {

    private static final Locale TURKISH = new Locale("tr", "TR");

    /** Harfin üstünde kalan ayrı nokta ve görünmez (sıfır genişlikli) karakterler. */
    private static final Pattern INVISIBLE = Pattern.compile("[\\u0307\\u200B-\\u200D\\u2060\\uFEFF]");

    private TextUtils() {}

    /**
     * Türkçe kurallarıyla küçük harfe çevirir: İ→i, I→ı.
     * "ı" ile "i" ayrı harf kalır; yoksa "sık sık" gibi masum yazılar yasaklı kelime sanılır.
     */
    public static String normalize(String text) {
        if (text == null) return "";
        String lower = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(TURKISH);
        return INVISIBLE.matcher(lower).replaceAll("");
    }

    /** Tab tamamlama için: büyük/küçük harf ve i/ı farkını yok sayar. */
    public static boolean startsWithIgnoreCase(String text, String prefix) {
        return fold(text).startsWith(fold(prefix));
    }

    private static String fold(String text) {
        return normalize(text).replace('ı', 'i');
    }
}
