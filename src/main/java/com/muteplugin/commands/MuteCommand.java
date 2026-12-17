package com.muteplugin.commands;

import com.muteplugin.MutePlugin;
import com.muteplugin.managers.MuteManager;
import com.muteplugin.utils.MessageUtils;
import com.muteplugin.utils.TextUtils;
import com.muteplugin.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * /mute <oyuncu> <sure> <sebep>
 * Tab complete: online oyuncular → önceden tanımlı süreler → sebepler
 */
public class MuteCommand implements CommandExecutor, TabCompleter {

    private static final List<String> DURATION_SUGGESTIONS =
            Arrays.asList("1m", "5m", "10m", "30m", "1h", "3h", "6h", "12h", "1d", "3d", "7d", "30d");

    private static final List<String> REASON_SUGGESTIONS =
            Arrays.asList("Küfür", "Hakaret", "Kışkırtma", "Spam", "Reklam",
                    "Ailevi Küfür", "Irkçılık", "Sunucu Kuralları İhlali");

    private final MutePlugin plugin;
    private final MuteManager muteManager;

    public MuteCommand(MutePlugin plugin, MuteManager muteManager) {
        this.plugin = plugin;
        this.muteManager = muteManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("muteplugin.mute")) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.usage-mute")));
            return true;
        }

        // ── Hedef oyuncu ─────────────────────────────────────────────────────
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.player-not-found")));
            return true;
        }
        if (target.equals(sender)) {
            sender.sendMessage(MessageUtils.colorize("&cKendinizi susturmaya çalışıyorsunuz!"));
            return true;
        }
        if (target.hasPermission("muteplugin.bypass")) {
            sender.sendMessage(MessageUtils.colorize("&cBu oyuncuya mute atamazsınız!"));
            return true;
        }

        // ── Süre ve sebep ────────────────────────────────────────────────────
        long durationSeconds = TimeUtils.parseDuration(args[1]);
        if (durationSeconds <= 0) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.invalid-duration")));
            return true;
        }
        String reason = String.join(" ", Arrays.asList(args).subList(2, args.length)).trim();
        if (reason.isEmpty()) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.usage-mute")));
            return true;
        }

        muteManager.mute(target, sender, durationSeconds, reason);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("muteplugin.mute")) return Collections.emptyList();

        switch (args.length) {
            case 1:
                return filter(Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName).collect(Collectors.toList()), args[0]);
            case 2:
                return filter(DURATION_SUGGESTIONS, args[1]);
            case 3:
                return filter(REASON_SUGGESTIONS, args[2]);
            default:
                return Collections.emptyList();
        }
    }

    /** Yazılan önekle başlayan seçenekleri döner; diğer komutlar da kullanır. */
    static List<String> filter(List<String> options, String prefix) {
        return options.stream()
                .filter(option -> TextUtils.startsWithIgnoreCase(option, prefix))
                .collect(Collectors.toList());
    }
}
