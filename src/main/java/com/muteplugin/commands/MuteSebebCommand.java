package com.muteplugin.commands;

import com.muteplugin.MutePlugin;
import com.muteplugin.managers.MuteManager;
import com.muteplugin.models.MuteData;
import com.muteplugin.utils.MessageUtils;
import com.muteplugin.utils.TimeUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * /mutesebep <oyuncu>
 * Tab complete: şu an muteli oyuncular
 * Sadece komutu yazan görür.
 */
public class MuteSebebCommand implements CommandExecutor, TabCompleter {

    private static final String SEPARATOR = "&8&m----------------------------------------";

    private final MutePlugin plugin;
    private final MuteManager muteManager;

    public MuteSebebCommand(MutePlugin plugin, MuteManager muteManager) {
        this.plugin = plugin;
        this.muteManager = muteManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("muteplugin.sebep")) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.usage-mutesebep")));
            return true;
        }

        UUID targetUUID = muteManager.resolveUUID(args[0]);
        if (targetUUID == null) {
            send(sender, "&cOyuncu bulunamadı!");
            return true;
        }
        MuteData mute = muteManager.getActiveMute(targetUUID);
        if (mute == null) {
            send(sender, "&c" + args[0] + " adlı oyuncunun aktif bir mutesi yok!");
            return true;
        }

        // ── Bilgi paneli (sadece komutu yazan görür) ─────────────────────────
        send(sender, SEPARATOR);
        send(sender, "   &c&lMUTE BİLGİSİ");
        send(sender, SEPARATOR);
        send(sender, " &fOyuncu:      &c" + mute.getPlayerName());
        send(sender, " &fMute Atan:   &c" + mute.getMutedBy()
                + (mute.isAutoMute() ? " &7(Otomatik Sistem)" : ""));
        send(sender, " &fSebep:       &c" + mute.getReason());
        send(sender, " &fToplam Süre: &c" + TimeUtils.formatDuration(mute.getDurationSeconds()));
        send(sender, " &fMute Tarihi: &c" + TimeUtils.formatTimestamp(mute.getMuteTime()));
        send(sender, " &fBitiş Tarihi: &c" + TimeUtils.formatTimestamp(mute.getExpireTime()));
        send(sender, " &fKalan Süre:  &a" + TimeUtils.formatRemaining(mute.getExpireTime()));

        // Otomatik mute ise tetikleyen mesajı göster (oyuncu metnindeki '&' kodları renge çevrilmez)
        if (mute.isAutoMute() && !mute.getTriggerMessage().isEmpty()) {
            send(sender, SEPARATOR);
            send(sender, " &fTetikleyen Mesaj:");
            sender.sendMessage(MessageUtils.colorize(" &7\"&f")
                    + MessageUtils.strip(mute.getTriggerMessage()) + MessageUtils.colorize("&7\""));
        }
        send(sender, SEPARATOR);
        return true;
    }

    private static void send(CommandSender sender, String message) {
        sender.sendMessage(MessageUtils.colorize(message));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !sender.hasPermission("muteplugin.sebep")) return Collections.emptyList();
        return MuteCommand.filter(muteManager.getMutedPlayerNames(), args[0]);
    }
}
