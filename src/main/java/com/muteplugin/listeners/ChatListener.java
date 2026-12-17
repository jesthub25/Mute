package com.muteplugin.listeners;

import com.muteplugin.MutePlugin;
import com.muteplugin.managers.MuteManager;
import com.muteplugin.models.MuteData;
import com.muteplugin.services.AIService;
import com.muteplugin.services.BannedWord;
import com.muteplugin.utils.MessageUtils;
import com.muteplugin.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * Chat listener:
 *  1) Muteli oyuncuların mesajlarını engeller.
 *  2) Otomatik mute sistemi — config'deki yasaklı kelimeleri tespit eder.
 *
 *  AsyncPlayerChatEvent kullanılır (1.16.5–1.21.x arası tüm Spigot/Paper sürümlerinde çalışır).
 */
public class ChatListener implements Listener {

    private final MutePlugin plugin;
    private final MuteManager muteManager;
    private final AIService aiService;

    public ChatListener(MutePlugin plugin, MuteManager muteManager, AIService aiService) {
        this.plugin = plugin;
        this.muteManager = muteManager;
        this.aiService = aiService;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();

        // ── 1) Bypass yetkisi varsa hiçbir şey yapma ─────────────────────────
        if (player.hasPermission("muteplugin.bypass")) return;

        // ── 2) Muteli oyuncuyu engelle ───────────────────────────────────────
        MuteData mute = muteManager.getActiveMute(player.getUniqueId());
        if (mute != null) {
            event.setCancelled(true);
            String text = plugin.getConfig().getString("messages.muted-notify", "");
            player.sendMessage(MessageUtils.colorize(text
                    .replace("{reason}", mute.getReason())
                    .replace("{time}", TimeUtils.formatRemaining(mute.getExpireTime()))));
            return;
        }

        // ── 3) Otomatik mute kelime kontrolü ─────────────────────────────────
        // Başka bir plugin oyuncuyu ana thread'de konuşturursa AI beklemesi sunucuyu dondurmasın
        String message = event.getMessage();
        BannedWord detected = aiService.analyze(message, event.isAsynchronous());
        if (detected == null) return;

        event.setCancelled(true);
        if (!plugin.isEnabled()) return;

        // Mute işlemi ana thread'de yapılır
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Aynı anda gelen ikinci mesaj yeni bir mute başlatmasın
            if (muteManager.getActiveMute(player.getUniqueId()) != null) return;
            muteManager.muteAuto(player, detected.getDurationSeconds(), detected.getReason(), message);
        });
    }
}
