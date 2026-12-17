package com.muteplugin.managers;

import com.muteplugin.models.MuteData;
import com.muteplugin.models.MuteHistoryData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseManagerTest {

    @TempDir
    File folder;

    private DatabaseManager open() throws Exception {
        DatabaseManager db = new DatabaseManager(new File(folder, "MutePlugin"), Logger.getLogger("test"));
        db.initialize();
        return db;
    }

    private static MuteData mute(UUID uuid, String name, long time) {
        MuteData m = new MuteData();
        m.setPlayerUUID(uuid);
        m.setPlayerName(name);
        m.setMutedBy("Konsol");
        m.setReason("Küfür");
        m.setDurationSeconds(60);
        m.setMuteTime(time);
        m.setExpireTime(time + 60_000);
        return m;
    }

    private static MuteHistoryData history(UUID uuid, String name, long time, String status) {
        MuteHistoryData h = new MuteHistoryData();
        h.setPlayerUUID(uuid);
        h.setPlayerName(name);
        h.setMutedBy("Konsol");
        h.setReason("Küfür");
        h.setMuteTime(time);
        h.setUnmuteReason(status);
        return h;
    }

    @Test
    void mutesSurviveRestartAndMoveToHistory() throws Exception {
        UUID uuid = UUID.randomUUID();
        DatabaseManager db = open();
        db.saveMute(mute(uuid, "Ali", 1000), null);
        db.saveMute(mute(uuid, "Ali", 2000), history(uuid, "Ali", 1000, "replaced"));
        db.close(); // bekleyen yazmalar kaybolmamalı

        db = open();
        List<MuteData> active = db.loadActiveMutes();
        assertEquals(1, active.size());
        assertEquals(2000, active.get(0).getMuteTime());
        assertEquals("Küfür", active.get(0).getReason());

        db.closeMute(history(uuid, "Ali", 2000, "manual"));
        CompletableFuture<List<MuteHistoryData>> result = new CompletableFuture<>();
        db.loadHistory(uuid, result::complete);
        List<MuteHistoryData> list = result.get(10, TimeUnit.SECONDS);
        assertEquals(2, list.size());
        assertEquals("manual", list.get(0).getUnmuteReason());
        assertEquals("replaced", list.get(1).getUnmuteReason());
        db.close();

        db = open();
        assertTrue(db.loadActiveMutes().isEmpty());
        db.close();
    }

    @Test
    void failedTransactionChangesNothing() throws Exception {
        UUID uuid = UUID.randomUUID();
        DatabaseManager db = open();
        db.saveMute(mute(uuid, "Ali", 1000), null);
        MuteHistoryData broken = history(uuid, "Ali", 1000, "manual");
        broken.setReason(null); // NOT NULL ihlali
        db.closeMute(broken);
        db.close();

        db = open();
        assertEquals(1, db.loadActiveMutes().size());
        db.close();
    }

    @Test
    void reusedNameResolvesToLatestPlayer() throws Exception {
        UUID oldOwner = UUID.randomUUID();
        UUID newOwner = UUID.randomUUID();
        DatabaseManager db = open();
        db.closeMute(history(newOwner, "Veli", 5000, "expired"));
        db.closeMute(history(oldOwner, "Veli", 1000, "expired"));
        db.close();

        db = open();
        assertEquals(newOwner, db.loadKnownPlayers().get("Veli"));
        db.close();
    }
}
