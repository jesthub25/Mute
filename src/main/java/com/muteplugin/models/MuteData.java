package com.muteplugin.models;

import java.util.UUID;

/**
 * Aktif (süresi devam eden) mute kaydını temsil eder.
 */
public class MuteData {

    /** Otomatik mutelerde "mute atan" olarak yazılan ad. */
    public static final String AUTO_MUTER = "Sunucu";

    private int id;
    private UUID playerUUID;
    private String playerName;
    private String mutedBy;          // Yetkili adı, otomatik ise "Sunucu"
    private UUID mutedByUUID;        // Null ise otomatik mute
    private String reason;
    private long durationSeconds;    // Toplam süre (saniye)
    private long muteTime;           // Mute atıldığı UNIX timestamp (ms)
    private long expireTime;         // Bitiş UNIX timestamp (ms)
    private String triggerMessage;   // Otomatik mute'u tetikleyen mesaj

    public MuteData() {}

    // ── Getters / Setters ─────────────────────────────────────────────────────

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public UUID getPlayerUUID() { return playerUUID; }
    public void setPlayerUUID(UUID playerUUID) { this.playerUUID = playerUUID; }

    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }

    public String getMutedBy() { return mutedBy; }
    public void setMutedBy(String mutedBy) { this.mutedBy = mutedBy; }

    public UUID getMutedByUUID() { return mutedByUUID; }
    public void setMutedByUUID(UUID mutedByUUID) { this.mutedByUUID = mutedByUUID; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(long durationSeconds) { this.durationSeconds = durationSeconds; }

    public long getMuteTime() { return muteTime; }
    public void setMuteTime(long muteTime) { this.muteTime = muteTime; }

    public long getExpireTime() { return expireTime; }
    public void setExpireTime(long expireTime) { this.expireTime = expireTime; }

    public String getTriggerMessage() { return triggerMessage; }
    public void setTriggerMessage(String triggerMessage) { this.triggerMessage = triggerMessage; }

    public boolean isAutoMute() {
        // İsim tek başına yetmez: "Sunucu" adlı bir yetkili de olabilir
        return AUTO_MUTER.equals(mutedBy) && triggerMessage != null;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= expireTime;
    }
}
