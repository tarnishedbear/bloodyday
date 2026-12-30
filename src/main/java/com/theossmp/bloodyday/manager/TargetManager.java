package com.theossmp.bloodyday.manager;

import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.database.DatabaseManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public class TargetManager {

    private final ConfigManager config;
    private final DatabaseManager db;

    public TargetManager(ConfigManager config, DatabaseManager db) {
        this.config = config;
        this.db = db;
    }

    public boolean isEnabled() {
        return config.isTargetsEnabled();
    }

    public boolean addToPool(UUID uuid, String name) {
        return db.addTargetToPool(uuid, name);
    }

    public boolean removeFromPool(UUID uuid) {
        return db.removeTargetFromPool(uuid);
    }

    public void clearPool() {
        db.clearTargetPool();
    }

    public Map<UUID, String> getPool() {
        return db.getTargetPool();
    }

    public Optional<Map.Entry<UUID, String>> getTargetFor(UUID playerUuid) {
        return db.getAssignedTarget(playerUuid);
    }

    public boolean isAssignedTarget(UUID killerUuid, UUID victimUuid) {
        if (!isEnabled()) return false;
        return getTargetFor(killerUuid)
                .map(entry -> entry.getKey().equals(victimUuid))
                .orElse(false);
    }

    public Map<UUID, Map.Entry<UUID, String>> assignRandomTargets() {
        if (!isEnabled()) {
            return Collections.emptyMap();
        }
        List<UUID> onlinePlayers = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            onlinePlayers.add(p.getUniqueId());
        }
        Map<UUID, String> pool = db.getTargetPool();
        Map<UUID, Map.Entry<UUID, String>> assignments = computeAssignments(
                onlinePlayers, pool, config.isPreferUniqueTargets(), new Random());
        db.replaceAssignments(assignments);
        return assignments;
    }

    public static Map<UUID, Map.Entry<UUID, String>> computeAssignments(
            List<UUID> players,
            Map<UUID, String> targetPool,
            boolean preferUnique,
            Random random
    ) {
        Map<UUID, Map.Entry<UUID, String>> result = new LinkedHashMap<>();
        if (players == null || players.isEmpty() || targetPool == null || targetPool.isEmpty()) {
            return result;
        }

        List<Map.Entry<UUID, String>> availableUnique = new ArrayList<>(targetPool.entrySet());
        Collections.shuffle(availableUnique, random);

        List<Map.Entry<UUID, String>> allTargets = new ArrayList<>(targetPool.entrySet());

        for (UUID player : players) {
            Map.Entry<UUID, String> chosen = null;

            if (preferUnique && !availableUnique.isEmpty()) {
                for (int i = 0; i < availableUnique.size(); i++) {
                    if (!availableUnique.get(i).getKey().equals(player)) {
                        chosen = availableUnique.remove(i);
                        break;
                    }
                }
            }

            if (chosen == null) {
                List<Map.Entry<UUID, String>> fallback = new ArrayList<>();
                for (Map.Entry<UUID, String> candidate : allTargets) {
                    if (!candidate.getKey().equals(player)) {
                        fallback.add(candidate);
                    }
                }
                if (!fallback.isEmpty()) {
                    chosen = fallback.get(random.nextInt(fallback.size()));
                }
            }

            if (chosen != null) {
                result.put(player, chosen);
            }
        }
        return result;
    }
}
