package com.muteplugin.models;

import java.util.UUID;

/**
 * Geçmiş mute kaydını temsil eder (süresi dolmuş, el ile kaldırılmış ya da GUI için aktif mute).
 */
public class MuteHistoryData {

    private int id;
    private UUID playerUUID;
    private String playerName;
    private String mutedBy;
    private String reason;
    private long durationSeconds;
    private long muteTime;           // Mute atıldığı zaman (ms)
    private long expireTime;         // Biteceği zaman (ms)
    private String unmutedBy;        // Kim kaldırdı? null ise süre doldu
    private long unmuteTime;         // Manuel kaldırıldığı zaman (ms), 0 ise süre doldu
    private String triggerMessage;   // Otomatik mute mesajı
    private String unmuteReason;     // "expired" | "manual" | "replaced" | "active"

    public MuteHistoryData() {}

    // ── Getters / Setters ─────────────────────────────────────────────────────

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public UUID getPlayerUUID() { return playerUUID; }
    public void setPlayerUUID(UUID playerUUID) { this.playerUUID = playerUUID; }

    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }

    public String getMutedBy() { return mutedBy; }
    public void setMutedBy(String mutedBy) { this.mutedBy = mutedBy; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(long durationSeconds) { this.durationSeconds = durationSeconds; }

    public long getMuteTime() { return muteTime; }
    public void setMuteTime(long muteTime) { this.muteTime = muteTime; }

    public long getExpireTime() { return expireTime; }
    public void setExpireTime(long expireTime) { this.expireTime = expireTime; }

    public String getUnmutedBy() { return unmutedBy; }
    public void setUnmutedBy(String unmutedBy) { this.unmutedBy = unmutedBy; }

    public long getUnmuteTime() { return unmuteTime; }
    public void setUnmuteTime(long unmuteTime) { this.unmuteTime = unmuteTime; }

    public String getTriggerMessage() { return triggerMessage; }
    public void setTriggerMessage(String triggerMessage) { this.triggerMessage = triggerMessage; }

    public String getUnmuteReason() { return unmuteReason; }
    public void setUnmuteReason(String unmuteReason) { this.unmuteReason = unmuteReason; }

    public boolean isAutoMute() {
        return MuteData.AUTO_MUTER.equals(mutedBy) && triggerMessage != null;
    }

    /**
     * Manuel unmute sırasında kalan süreyi hesaplar (saniye).
     * Yalnızca unmuteReason == "manual" ise anlamlıdır.
     */
    public long getRemainingSecondsAtUnmute() {
        if (unmuteTime <= 0 || expireTime <= 0) return 0;
        long diff = expireTime - unmuteTime;
        return Math.max(0L, diff / 1000L);
    }
}