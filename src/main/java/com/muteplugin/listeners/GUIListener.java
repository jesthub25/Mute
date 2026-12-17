package com.muteplugin.listeners;

import com.muteplugin.gui.MuteHistoryGUI;
import com.muteplugin.gui.MuteHistoryHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * Mute geçmişi GUI'sinin tüm envanter etkileşimlerini yönetir.
 * Hiçbir item alınamaz/koyulamaz — yalnızca navigasyon çalışır.
 *
 * Not: InventoryView 1.21'de sınıftan arayüze dönüştü; sürüm uyumu için event.getView() kullanılmaz.
 */
public class GUIListener implements Listener {

    private final MuteHistoryGUI historyGUI;

    public GUIListener(MuteHistoryGUI historyGUI) {
        this.historyGUI = historyGUI;
    }

    /** Tıklamayı tamamen engelle ve navigasyonu işle. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        MuteHistoryHolder holder = MuteHistoryHolder.of(event.getInventory());
        if (holder == null) return;

        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player) {
            historyGUI.handleClick((Player) event.getWhoClicked(), holder, event.getRawSlot());
        }
    }

    /** Sürükle-bırak tamamen engellendi. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (MuteHistoryHolder.of(event.getInventory()) != null) event.setCancelled(true);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        MuteHistoryHolder holder = MuteHistoryHolder.of(event.getInventory());
        if (holder != null) historyGUI.handleClose(holder);
    }
}
