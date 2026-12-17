package com.muteplugin.managers;

import com.muteplugin.MutePlugin;
import com.muteplugin.models.MuteData;
import com.muteplugin.models.MuteHistoryData;
import com.muteplugin.utils.MessageUtils;
import com.muteplugin.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Mute sistemi iş mantığını yönetir.
 *
 * Aktif muteler bellekte tutulur: sohbet ve tab tamamlama veritabanına hiç gitmez.
 * Mute ekleme/kaldırma yalnızca ana thread'de yapılır; okumalar her thread'den güvenlidir.
 */
public class MuteManager {

    private static final String UNMUTED_MESSAGE = "&aMuten sona erdi, artık konuşabilirsiniz!";

    private final MutePlugin plugin;
    private final DatabaseManager db;

    private final Map<UUID, MuteData> activeMutes = new ConcurrentHashMap<>();
    /** En az bir kez mute yemiş oyuncular (anahtar: küçük harfli isim). */
    private final Map<String, KnownPlayer> knownPlayers = new ConcurrentHashMap<>();

    public MuteManager(MutePlugin plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
    }

    // ── Yükleme ve Süre Kontrolü ──────────────────────────────────────────────

    public void load() throws SQLException {
        for (Map.Entry<String, UUID> entry : db.loadKnownPlayers().entrySet()) {
            remember(entry.getKey(), entry.getValue());
        }
        for (MuteData mute : db.loadActiveMutes()) {
            activeMutes.put(mute.getPlayerUUID(), mute);
            remember(mute.getPlayerName(), mute.getPlayerUUID());
        }
    }

    public void startExpiryTask() {
        // Yalnızca belleğe baktığı için saniyede bir çalışması maliyetsizdir
        Bukkit.getScheduler().runTaskTimer(plugin, this::closeExpiredMutes, 20L, 20L);
    }

    private void closeExpiredMutes() {
        for (MuteData mute : activeMutes.values()) {
            if (!mute.isExpired()) continue;
            activeMutes.remove(mute.getPlayerUUID());
            db.closeMute(buildHistory(mute, null, 0L, "expired"));
            notifyUnmuted(mute.getPlayerUUID());
        }
    }

    // ── Mute Durumu ───────────────────────────────────────────────────────────

    /** Aktif mute verisini döner; mute yoksa veya süresi dolduysa null. */
    public MuteData getActiveMute(UUID uuid) {
        MuteData mute = activeMutes.get(uuid);
        return mute == null || mute.isExpired() ? null : mute;
    }

    // ── Mute Atma ─────────────────────────────────────────────────────────────

    /**
     * Yetkili (veya konsol) tarafından mute atar.
     *
     * @param target          Mutelenen oyuncu
     * @param muter           Komutu kullanan
     * @param durationSeconds Süre (saniye)
     * @param reason          Sebep
     */
    public void mute(Player target, CommandSender muter, long durationSeconds, String reason) {
        String muterName = senderName(muter);
        UUID muterUUID = muter instanceof Player ? ((Player) muter).getUniqueId() : null;

        boolean replaced = applyMute(target, muterName, muterUUID, durationSeconds, reason, null);
        String durationStr = TimeUtils.formatDuration(durationSeconds);

        // ── Yetkililere bildirim (sadece onlar görür) ────────────────────────
        notifyStaff(muter, MessageUtils.colorize(
                "&8[&cMute&8] &c" + target.getName() + " &fAdlı Oyuncu &c" + muterName
                        + " &fAdlı Yetkili Tarafından &c" + reason
                        + " &fSebebiyle &c" + durationStr + " &fSusturuldu."));
        if (replaced) {
            notifyStaff(muter, MessageUtils.colorize(
                    plugin.getConfig().getString("messages.already-muted-replace")));
        }

        // Muteli oyuncuya bilgi
        target.sendMessage(MessageUtils.colorize(
                "&cSusturuldunuz! &fSebep: &c" + reason + " &f| Süre: &c" + durationStr));
    }

    /**
     * Otomatik sistem tarafından mute atar.
     *
     * @param target          Mutelenen oyuncu
     * @param durationSeconds Süre (saniye)
     * @param reason          Sebep (config'den)
     * @param triggerMessage  Mute'u tetikleyen chat mesajı
     */
    public void muteAuto(Player target, long durationSeconds, String reason, String triggerMessage) {
        applyMute(target, MuteData.AUTO_MUTER, null, durationSeconds, reason, triggerMessage);

        // ── Herkese görünen otomatik mute formatı ────────────────────────────
        String line = "&8&m                                        &r";
        Bukkit.broadcastMessage(MessageUtils.colorize(
                "\n" + line + "\n" +
                        " &c&lOtomatik Mute Sistemi\n" +
                        line + "\n" +
                        " &fOyuncu: &c" + target.getName() + "\n" +
                        " &fSüre:   &c" + TimeUtils.formatDuration(durationSeconds) + "\n" +
                        " &fSebep:  &c" + reason + "\n" +
                        " &fYetkili: &c" + MuteData.AUTO_MUTER + "\n" +
                        line));
    }

    /** @return Oyuncunun önceki aktif mutesi yenisiyle değiştirildiyse true */
    private boolean applyMute(Player target, String muterName, UUID muterUUID,
                              long durationSeconds, String reason, String triggerMessage) {
        long now = System.currentTimeMillis();
        MuteData mute = new MuteData();
        mute.setPlayerUUID(target.getUniqueId());
        mute.setPlayerName(target.getName());
        mute.setMutedBy(muterName);
        mute.setMutedByUUID(muterUUID);
        mute.setReason(reason);
        mute.setDurationSeconds(durationSeconds);
        mute.setMuteTime(now);
        mute.setExpireTime(now + durationSeconds * 1000L);
        mute.setTriggerMessage(triggerMessage);

        MuteData previous = activeMutes.put(target.getUniqueId(), mute);
        remember(target.getName(), target.getUniqueId());

        MuteHistoryData history = null;
        boolean replaced = false;
        if (previous != null) {
            replaced = !previous.isExpired();
            history = replaced
                    ? buildHistory(previous, muterName, now, "replaced")
                    : buildHistory(previous, null, 0L, "expired");
        }
        db.saveMute(mute, history);
        return replaced;
    }

    // ── Unmute ────────────────────────────────────────────────────────────────

    /**
     * Muteli oyuncunun mutesini kaldırır.
     *
     * @return false ise oyuncunun aktif mutesi yok
     */
    public boolean unmute(UUID targetUUID, CommandSender unmuter) {
        MuteData mute = getActiveMute(targetUUID);
        if (mute == null) return false;

        String unmutedBy = senderName(unmuter);
        activeMutes.remove(targetUUID);
        db.closeMute(buildHistory(mute, unmutedBy, System.currentTimeMillis(), "manual"));

        // Oyuncuya bildirim (süre bitmiş gibi göster)
        notifyUnmuted(targetUUID);

        // Yetkililere bildirim
        notifyStaff(unmuter, MessageUtils.colorize(
                "&8[&aMute Kaldırıldı&8] &a" + mute.getPlayerName()
                        + " &fAdlı Oyuncu &a" + unmutedBy
                        + " &fAdlı Yetkili Tarafından Mutesi Açıldı."));
        return true;
    }

    // ── Sorgular ──────────────────────────────────────────────────────────────

    public List<String> getMutedPlayerNames() {
        List<String> names = new ArrayList<>();
        for (MuteData mute : activeMutes.values()) {
            if (!mute.isExpired()) names.add(mute.getPlayerName());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** Şu an muteli olanlar dahil, en az bir kez mute yiyen tüm oyuncular. */
    public List<String> getEverMutedPlayerNames() {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (KnownPlayer known : knownPlayers.values()) names.add(known.name);
        return new ArrayList<>(names);
    }

    /**
     * Geçmişi arka planda okur ve callback'i ana thread'de çağırır.
     * Devam eden mute varsa "active" durumuyla listenin başında yer alır.
     */
    public void loadMuteHistory(UUID uuid, Consumer<List<MuteHistoryData>> callback) {
        db.loadHistory(uuid, history -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                List<MuteHistoryData> all = new ArrayList<>(history.size() + 1);
                MuteData active = getActiveMute(uuid);
                if (active != null) all.add(buildHistory(active, null, 0L, "active"));
                all.addAll(history);
                callback.accept(all);
            });
        });
    }

    /** İsimden UUID bulur: çevrimiçi oyuncu → şu an muteli oyuncu → geçmiş. Bulunamazsa null. */
    public UUID resolveUUID(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online.getUniqueId();
        for (MuteData mute : activeMutes.values()) {
            if (!mute.isExpired() && mute.getPlayerName().equalsIgnoreCase(name)) return mute.getPlayerUUID();
        }
        KnownPlayer known = knownPlayers.get(name.toLowerCase(Locale.ROOT));
        return known == null ? null : known.uuid;
    }

    // ── Yardımcı Metodlar ─────────────────────────────────────────────────────

    private void remember(String name, UUID uuid) {
        knownPlayers.put(name.toLowerCase(Locale.ROOT), new KnownPlayer(name, uuid));
    }

    private static String senderName(CommandSender sender) {
        return sender instanceof Player ? sender.getName() : "Konsol";
    }

    private void notifyUnmuted(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) player.sendMessage(MessageUtils.colorize(UNMUTED_MESSAGE));
    }

    /** Bildirim yetkisi olanlara, komutu kullanana ve konsola gönderir. */
    private void notifyStaff(CommandSender actor, String message) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.equals(actor) || p.hasPermission("muteplugin.notify")) p.sendMessage(message);
        }
        if (!(actor instanceof Player) && !(actor instanceof ConsoleCommandSender)) {
            actor.sendMessage(message); // RCON vb.
        }
        plugin.getLogger().info(MessageUtils.strip(message));
    }

    // MuteData → MuteHistoryData dönüşümü
    private static MuteHistoryData buildHistory(MuteData mute, String unmutedBy,
                                                long unmuteTime, String reason) {
        MuteHistoryData h = new MuteHistoryData();
        h.setPlayerUUID(mute.getPlayerUUID());
        h.setPlayerName(mute.getPlayerName());
        h.setMutedBy(mute.getMutedBy());
        h.setReason(mute.getReason());
        h.setDurationSeconds(mute.getDurationSeconds());
        h.setMuteTime(mute.getMuteTime());
        h.setExpireTime(mute.getExpireTime());
        h.setUnmutedBy(unmutedBy);
        h.setUnmuteTime(unmuteTime);
        h.setTriggerMessage(mute.getTriggerMessage());
        h.setUnmuteReason(reason);
        return h;
    }

    private static final class KnownPlayer {
        private final String name;
        private final UUID uuid;

        private KnownPlayer(String name, UUID uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }
}
