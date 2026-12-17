package com.muteplugin;

import com.muteplugin.commands.MuteCommand;
import com.muteplugin.commands.MuteSebebCommand;
import com.muteplugin.commands.MutelerCommand;
import com.muteplugin.commands.UnmuteCommand;
import com.muteplugin.gui.MuteHistoryGUI;
import com.muteplugin.listeners.ChatListener;
import com.muteplugin.listeners.GUIListener;
import com.muteplugin.managers.DatabaseManager;
import com.muteplugin.managers.MuteManager;
import com.muteplugin.services.AIService;
import com.muteplugin.utils.MessageUtils;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

public final class MutePlugin extends JavaPlugin {

    private DatabaseManager databaseManager;
    private MuteHistoryGUI historyGUI;

    @Override
    public void onEnable() {
        // ── Config ────────────────────────────────────────────────────────────
        saveDefaultConfig();

        // ── Veritabanı ────────────────────────────────────────────────────────
        databaseManager = new DatabaseManager(getDataFolder(), getLogger());
        MuteManager muteManager = new MuteManager(this, databaseManager);
        try {
            databaseManager.initialize();
            muteManager.load();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Veritabanı başlatılamadı, plugin kapatılıyor!", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        muteManager.startExpiryTask();

        // ── Servisler ─────────────────────────────────────────────────────────
        AIService aiService = new AIService(getConfig(), getLogger());
        historyGUI = new MuteHistoryGUI(this);

        // ── Komutlar ──────────────────────────────────────────────────────────
        registerCommand("mute",      new MuteCommand(this, muteManager));
        registerCommand("unmute",    new UnmuteCommand(this, muteManager));
        registerCommand("mutesebep", new MuteSebebCommand(this, muteManager));
        registerCommand("muteler",   new MutelerCommand(this, muteManager, historyGUI));

        // ── Dinleyiciler ──────────────────────────────────────────────────────
        getServer().getPluginManager().registerEvents(new ChatListener(this, muteManager, aiService), this);
        getServer().getPluginManager().registerEvents(new GUIListener(historyGUI), this);

        getLogger().info("MutePlugin v" + getDescription().getVersion() + " etkinleştirildi! Veritabanı: SQLite | AI: "
                + (aiService.isAiEnabled() ? "Aktif" : "Devre Dışı (Yerel filtre)"));
    }

    @Override
    public void onDisable() {
        if (historyGUI != null) historyGUI.closeAll();
        if (databaseManager != null) databaseManager.close();
        getLogger().info("MutePlugin devre dışı bırakıldı.");
    }

    private <T extends CommandExecutor & TabCompleter> void registerCommand(String name, T handler) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().severe("Komut bulunamadı: " + name + " — plugin.yml kontrol edin!");
            return;
        }
        command.setExecutor(handler);
        command.setTabCompleter(handler);
        // Yetki kontrolünü önce Bukkit yapar; ayarlanmazsa kendi İngilizce mesajını gösterir
        command.setPermissionMessage(MessageUtils.colorize(getConfig().getString("messages.no-permission")));
    }
}
