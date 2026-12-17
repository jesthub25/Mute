package com.muteplugin.commands;

import com.muteplugin.MutePlugin;
import com.muteplugin.managers.MuteManager;
import com.muteplugin.utils.MessageUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * /unmute <oyuncu>
 * Tab complete: sadece şu an muteli olan oyuncular
 */
public class UnmuteCommand implements CommandExecutor, TabCompleter {

    private final MutePlugin plugin;
    private final MuteManager muteManager;

    public UnmuteCommand(MutePlugin plugin, MuteManager muteManager) {
        this.plugin = plugin;
        this.muteManager = muteManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("muteplugin.unmute")) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.usage-unmute")));
            return true;
        }

        // Çevrimdışı oyuncunun mutesi de açılabilir
        UUID targetUUID = muteManager.resolveUUID(args[0]);
        if (targetUUID == null) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.player-not-found")));
        } else if (!muteManager.unmute(targetUUID, sender)) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.not-muted")));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !sender.hasPermission("muteplugin.unmute")) return Collections.emptyList();
        return MuteCommand.filter(muteManager.getMutedPlayerNames(), args[0]);
    }
}
