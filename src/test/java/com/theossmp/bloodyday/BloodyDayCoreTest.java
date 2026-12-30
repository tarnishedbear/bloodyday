package com.theossmp.bloodyday;

import com.theossmp.bloodyday.database.DatabaseManager;
import com.theossmp.bloodyday.manager.TargetManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class BloodyDayCoreTest {

    @TempDir
    Path tempDir;
    private DatabaseManager db;

    @BeforeEach
    void setup() throws Exception {
        db = new DatabaseManager(tempDir.resolve("test.db").toFile(), Logger.getLogger("Test"));
        db.connect();
    }

    @AfterEach
    void teardown() {
        db.close();
    }

    @Test
    void normalKillAndOneTimeRestriction() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        db.setHearts(a, 5);
        db.setHearts(b, 10);

        assertTrue(db.processKillTransaction(a, b, 6, 9));
        assertEquals(6, db.getHearts(a, 10));
        assertEquals(9, db.getHearts(b, 10));

        assertFalse(db.processKillTransaction(a, b, 7, 8));
        assertTrue(db.processKillTransaction(b, a, 10, 5));
    }

    @Test
    void targetAssignmentPreventsSelfTargeting() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();
        Map<UUID, String> pool = new LinkedHashMap<>();
        pool.put(p1, "Alice");
        pool.put(p2, "Bob");
        pool.put(p3, "Charlie");

        Map<UUID, Map.Entry<UUID, String>> assigned = TargetManager.computeAssignments(
                List.of(p1, p2, p3), pool, true, new Random(42));

        assertEquals(3, assigned.size());
        for (Map.Entry<UUID, Map.Entry<UUID, String>> e : assigned.entrySet()) {
            assertNotEquals(e.getKey(), e.getValue().getKey());
        }
    }

    @Test
    void eventStatePersists() {
        db.saveEventState(true, true, 1234L);
        DatabaseManager.EventState state = db.loadEventState();
        assertTrue(state.active());
        assertTrue(state.economyActive());
        assertEquals(1234L, state.protectionRemainingSeconds());
    }
}
