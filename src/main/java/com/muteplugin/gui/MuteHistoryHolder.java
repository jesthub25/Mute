package com.muteplugin.gui;

import com.muteplugin.models.MuteHistoryData;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

/**
 * Bir mute geçmişi penceresinin sahibi ve durumu (kimin geçmişi, hangi sayfa).
 * Pencere başlığa göre değil bu sınıfa göre tanınır; aynı başlıklı bir sandık karışıklık yaratamaz.
 */
public final class MuteHistoryHolder implements InventoryHolder {

    final String targetName;
    final List<MuteHistoryData> history;
    final int page;
    final int totalPages;
    private Inventory inventory;

    MuteHistoryHolder(String targetName, List<MuteHistoryData> history, int page, int totalPages) {
        this.targetName = targetName;
        this.history = history;
        this.page = page;
        this.totalPages = totalPages;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** Envanter bir mute geçmişi penceresiyse sahibini, değilse null döner. */
    public static MuteHistoryHolder of(Inventory inventory) {
        // Boyut önce: getHolder() bazı bloklarda pahalıdır, alakasız tıklamalarda hiç çağrılmaz
        if (inventory == null || inventory.getSize() != MuteHistoryGUI.SIZE) return null;
        InventoryHolder holder = inventory.getHolder();
        return holder instanceof MuteHistoryHolder ? (MuteHistoryHolder) holder : null;
    }
}
