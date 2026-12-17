package com.muteplugin.commands;

import com.muteplugin.MutePlugin;
import com.muteplugin.gui.MuteHistoryGUI;
import com.muteplugin.managers.MuteManager;
import com.muteplugin.utils.MessageUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * /muteler gui <oyuncu>
 * Tab complete: "gui" → en az bir kez mute yiyen tüm oyuncular
 */
public class MutelerCommand implements CommandExecutor, TabCompleter {

    private final MutePlugin plugin;
    private final MuteManager muteManager;
    private final MuteHistoryGUI historyGUI;

    public MutelerCommand(MutePlugin plugin, MuteManager muteManager, MuteHistoryGUI historyGUI) {
        this.plugin = plugin;
        this.muteManager = muteManager;
        this.historyGUI = historyGUI;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("muteplugin.gecmis")) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage(MessageUtils.colorize("&cBu komut sadece oyuncular tarafından kullanılabilir!"));
            return true;
        }
        if (args.length < 2 || !args[0].equalsIgnoreCase("gui")) {
            sender.sendMessage(MessageUtils.colorize(plugin.getConfig().getString("messages.usage-muteler")));
            return true;
        }

        Player viewer = (Player) sender;
        String typedName = args[1];
        UUID targetUUID = muteManager.resolveUUID(typedName);
        if (targetUUID == null) {
            viewer.sendMessage(MessageUtils.colorize("&cOyuncu bulunamadı ya da hiç mute yememiş!"));
            return true;
        }

        muteManager.loadMuteHistory(targetUUID, history -> {
            if (!viewer.isOnline()) return;
            if (history.isEmpty()) {
                viewer.sendMessage(MessageUtils.colorize(
                        "&c" + typedName + " adlı oyuncunun mute geçmişi bulunamadı!"));
                return;
            }
            historyGUI.open(viewer, history.get(0).getPlayerName(), history, 0);
        });
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("muteplugin.gecmis")) return Collections.emptyList();
        if (args.length == 1) return MuteCommand.filter(Collections.singletonList("gui"), args[0]);
        if (args.length == 2 && args[0].equalsIgnoreCase("gui")) {
            return MuteCommand.filter(muteManager.getEverMutedPlayerNames(), args[1]);
        }
        return Collections.emptyList();
    }
}
