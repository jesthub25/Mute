package com.muteplugin.gui;

import com.muteplugin.MutePlugin;
import com.muteplugin.models.MuteHistoryData;
import com.muteplugin.utils.MessageUtils;
import com.muteplugin.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Oyuncu mute geçmişini gösteren 54 slotluk, sayfalı GUI.
 * Envanter işlemi (item alma/koyma) tamamen engellenir.
 */
public class MuteHistoryGUI {

    static final int SIZE = 54;
    private static final int ITEMS_PER_PAGE = 45;  // Slot 0-44
    private static final int PREV_SLOT = 45;
    private static final int INFO_SLOT = 49;
    private static final int NEXT_SLOT = 53;

    private final MutePlugin plugin;
    private final Set<MuteHistoryHolder> openWindows = new HashSet<>();

    public MuteHistoryGUI(MutePlugin plugin) {
        this.plugin = plugin;
    }

    // ── Açma / Kapama ─────────────────────────────────────────────────────────

    /** Yalnızca ana thread'den çağrılmalıdır. */
    public void open(Player viewer, String targetName, List<MuteHistoryData> history, int requestedPage) {
        int totalPages = Math.max(1, (history.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));

        MuteHistoryHolder holder = new MuteHistoryHolder(targetName, history, page, totalPages);
        Inventory inv = Bukkit.createInventory(holder, SIZE, MessageUtils.colorize(
                "&c&lMute Geçmişi » &e" + targetName + "&7 (" + (page + 1) + "/" + totalPages + ")"));
        holder.setInventory(inv);

        // ── Mute kayıtları ────────────────────────────────────────────────────
        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, history.size());
        for (int i = start; i < end; i++) {
            inv.setItem(i - start, buildMuteItem(history.get(i), i + 1));
        }

        // ── Navigasyon satırı (slot 45-53) ────────────────────────────────────
        ItemStack filler = buildItem(Material.GRAY_STAINED_GLASS_PANE, " ", Collections.<String>emptyList());
        for (int slot = ITEMS_PER_PAGE; slot < SIZE; slot++) {
            inv.setItem(slot, filler);
        }
        if (page > 0) {
            inv.setItem(PREV_SLOT, buildItem(Material.RED_STAINED_GLASS_PANE, "&c&l← Önceki Sayfa",
                    Collections.singletonList(MessageUtils.colorize("&7Sayfa " + page + " / " + totalPages))));
        }
        if (page < totalPages - 1) {
            inv.setItem(NEXT_SLOT, buildItem(Material.GREEN_STAINED_GLASS_PANE, "&a&lSonraki Sayfa →",
                    Collections.singletonList(MessageUtils.colorize("&7Sayfa " + (page + 2) + " / " + totalPages))));
        }
        List<String> info = new ArrayList<>();
        info.add(MessageUtils.colorize("&fToplam Mute: &c" + history.size()));
        info.add(MessageUtils.colorize("&fSayfa: &e" + (page + 1) + " / " + totalPages));
        inv.setItem(INFO_SLOT, buildItem(Material.BOOK, "&e&l" + targetName + " &f- Mute Geçmişi", info));

        if (viewer.openInventory(inv) != null) openWindows.add(holder);
    }

    /** Tıklama event'i içinde pencere açmak güvenli değildir; sayfa bir sonraki tick'te değişir. */
    public void handleClick(Player viewer, MuteHistoryHolder holder, int slot) {
        int target;
        if (slot == PREV_SLOT) target = holder.page - 1;
        else if (slot == NEXT_SLOT) target = holder.page + 1;
        else return;
        if (target < 0 || target >= holder.totalPages) return;

        Bukkit.getScheduler().runTask(plugin, () -> {
            // Bu arada pencereyi kapattıysa veya çift tıkladıysa tekrar açma
            if (viewer.isOnline() && openWindows.contains(holder)) {
                open(viewer, holder.targetName, holder.history, target);
            }
        });
    }

    public void handleClose(MuteHistoryHolder holder) {
        openWindows.remove(holder);
    }

    /** Plugin kapanırken: koruma kalktığı için açık kalan pencereden item alınabilirdi. */
    public void closeAll() {
        for (MuteHistoryHolder holder : new ArrayList<>(openWindows)) {
            for (HumanEntity viewer : new ArrayList<>(holder.getInventory().getViewers())) {
                viewer.closeInventory();
            }
        }
        openWindows.clear();
    }

    // ── Item Oluşturma ────────────────────────────────────────────────────────

    private ItemStack buildMuteItem(MuteHistoryData h, int index) {
        List<String> lore = new ArrayList<>();
        String sep = MessageUtils.colorize("&8&m────────────────────────");

        lore.add(sep);
        lore.add(MessageUtils.colorize(" &fYetkili:      &c" + h.getMutedBy()
                + (h.isAutoMute() ? " &7(Otomatik)" : "")));
        lore.add(MessageUtils.colorize(" &fSebep:        &c" + h.getReason()));
        lore.add(MessageUtils.colorize(" &fSüre:         &c" + TimeUtils.formatDuration(h.getDurationSeconds())));
        lore.add(MessageUtils.colorize(" &fMute Tarihi:  &c" + TimeUtils.formatTimestamp(h.getMuteTime())));
        lore.add(MessageUtils.colorize(" &fBitiş Tarihi: &c" + TimeUtils.formatTimestamp(h.getExpireTime())));
        lore.add(sep);

        // Kapanış durumu
        switch (String.valueOf(h.getUnmuteReason())) {
            case "active":
                lore.add(MessageUtils.colorize(" &fDurum: &cDevam Ediyor"));
                lore.add(MessageUtils.colorize(" &fKalan Süre: &c" + TimeUtils.formatRemaining(h.getExpireTime())));
                break;
            case "expired":
                lore.add(MessageUtils.colorize(" &fDurum: &aSüresi Doldu"));
                break;
            case "manual":
                lore.add(MessageUtils.colorize(" &fDurum: &eManuel Açıldı"));
                lore.add(MessageUtils.colorize(" &fAçan Yetkili:     &e" + h.getUnmutedBy()));
                lore.add(MessageUtils.colorize(" &fAçılma Tarihi:    &e" + TimeUtils.formatTimestamp(h.getUnmuteTime())));
                lore.add(MessageUtils.colorize(" &fAçılırken Kalan:  &e"
                        + TimeUtils.formatDuration(h.getRemainingSecondsAtUnmute())));
                break;
            case "replaced":
                lore.add(MessageUtils.colorize(" &fDurum: &6Yeni Mute İle Değiştirildi"));
                break;
            default:
                lore.add(MessageUtils.colorize(" &fDurum: &7Bilinmiyor"));
        }

        // Otomatik mute'u tetikleyen mesaj
        if (h.isAutoMute() && !h.getTriggerMessage().isEmpty()) {
            lore.add(sep);
            lore.add(MessageUtils.colorize(" &fTetikleyen Mesaj:"));
            lore.addAll(MessageUtils.wrapLore(h.getTriggerMessage(), " &7"));
        }
        lore.add(sep);

        return buildItem(Material.PAPER, "&6#" + index + " &f| &c" + h.getPlayerName()
                + " &7- " + TimeUtils.formatTimestamp(h.getMuteTime()), lore);
    }

    private static ItemStack buildItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(MessageUtils.colorize(name));
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
