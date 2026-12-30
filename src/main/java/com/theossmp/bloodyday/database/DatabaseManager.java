package com.theossmp.bloodyday.database;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.logging.Logger;

public class DatabaseManager {

    private final File dbFile;
    private final Logger logger;
    private Connection connection;

    public DatabaseManager(File dbFile, Logger logger) {
        this.dbFile = dbFile;
        this.logger = logger;
    }

    public synchronized void connect() throws SQLException {
        if (dbFile.getParentFile() != null && !dbFile.getParentFile().exists()) {
            dbFile.getParentFile().mkdirs();
        }
        String url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        connection = DriverManager.getConnection(url);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL;");
            st.execute("PRAGMA foreign_keys=ON;");
        }
        initializeSchema();
    }

    private void initializeSchema() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS players (
                    uuid TEXT PRIMARY KEY,
                    hearts INTEGER NOT NULL
                );
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS kill_history (
                    killer_uuid TEXT NOT NULL,
                    victim_uuid TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    PRIMARY KEY (killer_uuid, victim_uuid)
                );
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS target_pool (
                    uuid TEXT PRIMARY KEY,
                    name TEXT NOT NULL
                );
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS target_assignments (
                    player_uuid TEXT PRIMARY KEY,
                    target_uuid TEXT NOT NULL,
                    target_name TEXT NOT NULL
                );
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS event_state (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    active INTEGER NOT NULL,
                    economy_active INTEGER NOT NULL,
                    protection_remaining_seconds INTEGER NOT NULL
                );
                """);
            st.execute("""
                INSERT OR IGNORE INTO event_state (id, active, economy_active, protection_remaining_seconds)
                VALUES (1, 0, 0, 0);
                """);
        }
    }

    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                logger.warning("Failed to close SQLite database: " + e.getMessage());
            }
        }
    }

    public synchronized int getHearts(UUID uuid, int defaultHearts) {
        String sql = "SELECT hearts FROM players WHERE uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("hearts");
                }
            }
        } catch (SQLException e) {
            logger.severe("DB error reading hearts for " + uuid + ": " + e.getMessage());
        }
        setHearts(uuid, defaultHearts);
        return defaultHearts;
    }

    public synchronized void setHearts(UUID uuid, int hearts) {
        String sql = """
            INSERT INTO players (uuid, hearts) VALUES (?, ?)
            ON CONFLICT(uuid) DO UPDATE SET hearts = excluded.hearts
            """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, hearts);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.severe("DB error saving hearts for " + uuid + ": " + e.getMessage());
        }
    }

    public synchronized boolean hasKilled(UUID killer, UUID victim) {
        String sql = "SELECT 1 FROM kill_history WHERE killer_uuid = ? AND victim_uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, killer.toString());
            ps.setString(2, victim.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            logger.severe("DB error checking kill history: " + e.getMessage());
            return true;
        }
    }

    public synchronized boolean processKillTransaction(
            UUID killer,
            UUID victim,
            int killerNewHearts,
            int victimNewHearts
    ) {
        try {
            connection.setAutoCommit(false);

            try (PreparedStatement check = connection.prepareStatement(
                    "SELECT 1 FROM kill_history WHERE killer_uuid = ? AND victim_uuid = ?")) {
                check.setString(1, killer.toString());
                check.setString(2, victim.toString());
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        connection.rollback();
                        return false;
                    }
                }
            }

            try (PreparedStatement insertKill = connection.prepareStatement(
                    "INSERT INTO kill_history (killer_uuid, victim_uuid, timestamp) VALUES (?, ?, ?)")) {
                insertKill.setString(1, killer.toString());
                insertKill.setString(2, victim.toString());
                insertKill.setLong(3, System.currentTimeMillis());
                insertKill.executeUpdate();
            }

            try (PreparedStatement upsert = connection.prepareStatement("""
                    INSERT INTO players (uuid, hearts) VALUES (?, ?)
                    ON CONFLICT(uuid) DO UPDATE SET hearts = excluded.hearts
                    """)) {
                upsert.setString(1, killer.toString());
                upsert.setInt(2, killerNewHearts);
                upsert.executeUpdate();

                upsert.setString(1, victim.toString());
                upsert.setInt(2, victimNewHearts);
                upsert.executeUpdate();
            }

            connection.commit();
            return true;
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {}
            logger.severe("Failed atomic kill transaction: " + e.getMessage());
            return false;
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {}
        }
    }

    public synchronized boolean addTargetToPool(UUID uuid, String name) {
        String sql = "INSERT OR IGNORE INTO target_pool (uuid, name) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            logger.severe("DB error adding target to pool: " + e.getMessage());
            return false;
        }
    }

    public synchronized boolean removeTargetFromPool(UUID uuid) {
        try {
            connection.setAutoCommit(false);
            int removed;
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM target_pool WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                removed = ps.executeUpdate();
            }
            try (PreparedStatement ps2 = connection.prepareStatement("DELETE FROM target_assignments WHERE target_uuid = ?")) {
                ps2.setString(1, uuid.toString());
                ps2.executeUpdate();
            }
            connection.commit();
            return removed > 0;
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {}
            logger.severe("DB error removing target from pool: " + e.getMessage());
            return false;
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {}
        }
    }

    public synchronized void clearTargetPool() {
        try (Statement st = connection.createStatement()) {
            st.execute("DELETE FROM target_pool");
            st.execute("DELETE FROM target_assignments");
        } catch (SQLException e) {
            logger.severe("DB error clearing target pool: " + e.getMessage());
        }
    }

    public synchronized Map<UUID, String> getTargetPool() {
        Map<UUID, String> map = new LinkedHashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT uuid, name FROM target_pool")) {
            while (rs.next()) {
                map.put(UUID.fromString(rs.getString("uuid")), rs.getString("name"));
            }
        } catch (SQLException e) {
            logger.severe("DB error reading target pool: " + e.getMessage());
        }
        return map;
    }

    public synchronized void replaceAssignments(Map<UUID, Map.Entry<UUID, String>> assignments) {
        try {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                st.execute("DELETE FROM target_assignments");
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO target_assignments (player_uuid, target_uuid, target_name) VALUES (?, ?, ?)")) {
                for (Map.Entry<UUID, Map.Entry<UUID, String>> entry : assignments.entrySet()) {
                    ps.setString(1, entry.getKey().toString());
                    ps.setString(2, entry.getValue().getKey().toString());
                    ps.setString(3, entry.getValue().getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {}
            logger.severe("DB error saving target assignments: " + e.getMessage());
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {}
        }
    }

    public synchronized Optional<Map.Entry<UUID, String>> getAssignedTarget(UUID playerUuid) {
        String sql = "SELECT target_uuid, target_name FROM target_assignments WHERE player_uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, playerUuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(Map.entry(
                            UUID.fromString(rs.getString("target_uuid")),
                            rs.getString("target_name")
                    ));
                }
            }
        } catch (SQLException e) {
            logger.severe("DB error reading assigned target: " + e.getMessage());
        }
        return Optional.empty();
    }

    public record EventState(boolean active, boolean economyActive, long protectionRemainingSeconds) {}

    public synchronized EventState loadEventState() {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT active, economy_active, protection_remaining_seconds FROM event_state WHERE id = 1")) {
            if (rs.next()) {
                return new EventState(
                        rs.getInt("active") == 1,
                        rs.getInt("economy_active") == 1,
                        rs.getLong("protection_remaining_seconds")
                );
            }
        } catch (SQLException e) {
            logger.severe("DB error loading event state: " + e.getMessage());
        }
        return new EventState(false, false, 0);
    }

    public synchronized void saveEventState(boolean active, boolean economyActive, long protectionRemainingSeconds) {
        String sql = """
            UPDATE event_state
            SET active = ?, economy_active = ?, protection_remaining_seconds = ?
            WHERE id = 1
            """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0);
            ps.setInt(2, economyActive ? 1 : 0);
            ps.setLong(3, Math.max(0, protectionRemainingSeconds));
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.severe("DB error saving event state: " + e.getMessage());
        }
    }
}
