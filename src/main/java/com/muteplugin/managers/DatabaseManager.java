package com.muteplugin.managers;

import com.muteplugin.models.MuteData;
import com.muteplugin.models.MuteHistoryData;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * SQLite veritabanı işlemlerini yönetir.
 * Açılıştan sonraki tüm işlemler tek bir arka plan thread'inde sırayla çalışır:
 * sunucu thread'i diski beklemez, işlemler de birbirinin önüne geçemez.
 */
public class DatabaseManager {

    private final File dbFile;
    private final Logger logger;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "MutePlugin-DB");
        thread.setDaemon(true);
        return thread;
    });
    private Connection connection;

    public DatabaseManager(File dataFolder, Logger logger) {
        this.dbFile = new File(dataFolder, "mutes.db");
        this.logger = logger;
    }

    // ── Başlatma / Kapatma ────────────────────────────────────────────────────

    /** Bağlantıyı açar ve tabloları oluşturur. Hata olursa fırlatır; plugin veritabanı olmadan çalışamaz. */
    public void initialize() throws SQLException, IOException, ClassNotFoundException {
        Files.createDirectories(dbFile.getParentFile().toPath());
        // Sürücü sunucunun kendi içinden gelir (Spigot/Paper/Purpur)
        Class.forName("org.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA synchronous=NORMAL");
            st.execute("PRAGMA busy_timeout=5000");
        }
        createTables();
    }

    private void createTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            // Aktif muteler
            st.execute("CREATE TABLE IF NOT EXISTS active_mutes ("
                    + "id              INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "player_uuid     TEXT    NOT NULL UNIQUE,"
                    + "player_name     TEXT    NOT NULL,"
                    + "muted_by        TEXT    NOT NULL,"
                    + "muted_by_uuid   TEXT,"
                    + "reason          TEXT    NOT NULL,"
                    + "duration_secs   INTEGER NOT NULL,"
                    + "mute_time       INTEGER NOT NULL,"
                    + "expire_time     INTEGER NOT NULL,"
                    + "trigger_message TEXT)");

            // Tüm mute geçmişi (hiç silinmez)
            st.execute("CREATE TABLE IF NOT EXISTS mute_history ("
                    + "id              INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "player_uuid     TEXT    NOT NULL,"
                    + "player_name     TEXT    NOT NULL,"
                    + "muted_by        TEXT    NOT NULL,"
                    + "reason          TEXT    NOT NULL,"
                    + "duration_secs   INTEGER NOT NULL,"
                    + "mute_time       INTEGER NOT NULL,"
                    + "expire_time     INTEGER NOT NULL,"
                    + "unmuted_by      TEXT,"
                    + "unmute_time     INTEGER DEFAULT 0,"
                    + "trigger_message TEXT,"
                    + "unmute_reason   TEXT)");

            st.execute("CREATE INDEX IF NOT EXISTS idx_history_uuid ON mute_history (player_uuid)");
        }
    }

    /** Bekleyen yazmaları bitirir, sonra bağlantıyı kapatır. */
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.severe("Veritabanı işlemleri 10 saniyede bitmedi; son kayıtlar eksik olabilir.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) connection.close();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Veritabanı kapatılırken hata", e);
        }
    }

    // ── Açılışta okunanlar (senkron) ──────────────────────────────────────────

    public List<MuteData> loadActiveMutes() throws SQLException {
        List<MuteData> list = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM active_mutes");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapMuteData(rs));
        }
        return list;
    }

    /** Geçmişte mute yemiş oyuncular: isim → UUID. Aynı isim birden çok UUID'de varsa en yenisi kalır. */
    public Map<String, UUID> loadKnownPlayers() throws SQLException {
        Map<String, UUID> players = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT player_name, player_uuid, MAX(mute_time) AS last_mute FROM mute_history "
                        + "GROUP BY player_name, player_uuid ORDER BY last_mute");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                players.put(rs.getString("player_name"), UUID.fromString(rs.getString("player_uuid")));
            }
        }
        return players;
    }

    // ── Arka plan işlemleri ───────────────────────────────────────────────────

    /**
     * Yeni mute'u kaydeder. Yerine geçtiği bir mute varsa aynı transaction içinde geçmişe taşır.
     *
     * @param replaced Önceki mute'un geçmiş kaydı, yoksa null
     */
    public void saveMute(MuteData mute, MuteHistoryData replaced) {
        executor.execute(() -> inTransaction("Mute kaydedilirken hata", () -> {
            if (replaced != null) insertHistory(replaced);
            insertActive(mute);
        }));
    }

    /** Aktif mute'u siler ve geçmişe taşır (tek transaction: ya ikisi de olur ya hiçbiri). */
    public void closeMute(MuteHistoryData history) {
        executor.execute(() -> inTransaction("Mute kapatılırken hata", () -> {
            insertHistory(history);
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM active_mutes WHERE player_uuid = ?")) {
                ps.setString(1, history.getPlayerUUID().toString());
                ps.executeUpdate();
            }
        }));
    }

    /** Oyuncunun geçmişini (yeniden eskiye) okur; callback veritabanı thread'inde çağrılır. */
    public void loadHistory(UUID playerUUID, Consumer<List<MuteHistoryData>> callback) {
        executor.execute(() -> {
            List<MuteHistoryData> list = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT * FROM mute_history WHERE player_uuid = ? ORDER BY mute_time DESC, id DESC")) {
                ps.setString(1, playerUUID.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) list.add(mapHistoryData(rs));
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Mute geçmişi sorgulanırken hata", e);
                list = Collections.emptyList();
            }
            callback.accept(list);
        });
    }

    // ── İç yardımcılar ────────────────────────────────────────────────────────

    private interface SqlTask {
        void run() throws SQLException;
    }

    private void inTransaction(String errorMessage, SqlTask task) {
        try {
            connection.setAutoCommit(false);
            try {
                task.run();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException | RuntimeException e) {
            logger.log(Level.SEVERE, errorMessage, e);
        }
    }

    private void insertActive(MuteData data) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR REPLACE INTO active_mutes (player_uuid, player_name, muted_by, muted_by_uuid, "
                        + "reason, duration_secs, mute_time, expire_time, trigger_message) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, data.getPlayerUUID().toString());
            ps.setString(2, data.getPlayerName());
            ps.setString(3, data.getMutedBy());
            ps.setString(4, data.getMutedByUUID() != null ? data.getMutedByUUID().toString() : null);
            ps.setString(5, data.getReason());
            ps.setLong(6, data.getDurationSeconds());
            ps.setLong(7, data.getMuteTime());
            ps.setLong(8, data.getExpireTime());
            ps.setString(9, data.getTriggerMessage());
            ps.executeUpdate();
        }
    }

    private void insertHistory(MuteHistoryData data) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO mute_history (player_uuid, player_name, muted_by, reason, duration_secs, mute_time, "
                        + "expire_time, unmuted_by, unmute_time, trigger_message, unmute_reason) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, data.getPlayerUUID().toString());
            ps.setString(2, data.getPlayerName());
            ps.setString(3, data.getMutedBy());
            ps.setString(4, data.getReason());
            ps.setLong(5, data.getDurationSeconds());
            ps.setLong(6, data.getMuteTime());
            ps.setLong(7, data.getExpireTime());
            ps.setString(8, data.getUnmutedBy());
            ps.setLong(9, data.getUnmuteTime());
            ps.setString(10, data.getTriggerMessage());
            ps.setString(11, data.getUnmuteReason());
            ps.executeUpdate();
        }
    }

    private static MuteData mapMuteData(ResultSet rs) throws SQLException {
        MuteData d = new MuteData();
        d.setId(rs.getInt("id"));
        d.setPlayerUUID(UUID.fromString(rs.getString("player_uuid")));
        d.setPlayerName(rs.getString("player_name"));
        d.setMutedBy(rs.getString("muted_by"));
        String mutedByUuid = rs.getString("muted_by_uuid");
        d.setMutedByUUID(mutedByUuid != null ? UUID.fromString(mutedByUuid) : null);
        d.setReason(rs.getString("reason"));
        d.setDurationSeconds(rs.getLong("duration_secs"));
        d.setMuteTime(rs.getLong("mute_time"));
        d.setExpireTime(rs.getLong("expire_time"));
        d.setTriggerMessage(rs.getString("trigger_message"));
        return d;
    }

    private static MuteHistoryData mapHistoryData(ResultSet rs) throws SQLException {
        MuteHistoryData d = new MuteHistoryData();
        d.setId(rs.getInt("id"));
        d.setPlayerUUID(UUID.fromString(rs.getString("player_uuid")));
        d.setPlayerName(rs.getString("player_name"));
        d.setMutedBy(rs.getString("muted_by"));
        d.setReason(rs.getString("reason"));
        d.setDurationSeconds(rs.getLong("duration_secs"));
        d.setMuteTime(rs.getLong("mute_time"));
        d.setExpireTime(rs.getLong("expire_time"));
        d.setUnmutedBy(rs.getString("unmuted_by"));
        d.setUnmuteTime(rs.getLong("unmute_time"));
        d.setTriggerMessage(rs.getString("trigger_message"));
        d.setUnmuteReason(rs.getString("unmute_reason"));
        return d;
    }
}
