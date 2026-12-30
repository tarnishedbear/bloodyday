package com.theossmp.bloodyday.manager;

import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.database.DatabaseManager;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

import java.util.UUID;

public class HeartManager {

    private final ConfigManager config;
    private final DatabaseManager db;

    public HeartManager(ConfigManager config, DatabaseManager db) {
        this.config = config;
        this.db = db;
    }

    public int getHearts(UUID uuid) {
        return db.getHearts(uuid, config.getStartingHearts());
    }

    public void setHearts(Player player, int hearts) {
        int clamped = clampHearts(hearts);
        db.setHearts(player.getUniqueId(), clamped);
        applyMaxHealth(player, clamped);
    }

    public void applyMaxHealth(Player player, int hearts) {
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            double newMax = hearts * 2.0;
            attr.setBaseValue(newMax);
            if (player.getHealth() > newMax) {
                player.setHealth(newMax);
            }
        }
    }

    public int clampHearts(int hearts) {
        int result = Math.max(1, hearts);
        int max = config.getMaxHearts();
        if (max > 0) {
            result = Math.min(result, max);
        }
        return result;
    }

    public enum KillResultStatus {
        SUCCESS_NORMAL,
        SUCCESS_TARGET,
        BLOCKED_VICTIM_MIN_HEARTS,
        BLOCKED_DUPLICATE_KILL,
        BLOCKED_DB_ERROR
    }

    public record KillOutcome(KillResultStatus status, int killerNewHearts, int victimNewHearts) {}

    public KillOutcome handleKill(UUID killerUuid, UUID victimUuid, boolean isTargetKill) {
        if (db.hasKilled(killerUuid, victimUuid)) {
            return new KillOutcome(KillResultStatus.BLOCKED_DUPLICATE_KILL, 0, 0);
        }

        int victimHearts = getHearts(victimUuid);
        int minVictimHearts = config.getMinVictimHearts();

        if (victimHearts <= minVictimHearts) {
            return new KillOutcome(KillResultStatus.BLOCKED_VICTIM_MIN_HEARTS, getHearts(killerUuid), victimHearts);
        }

        int killerHearts = getHearts(killerUuid);
        int gain = isTargetKill ? config.getTargetKillReward() : config.getNormalKillReward();
        int loss = isTargetKill ? config.getTargetVictimPenalty() : config.getNormalVictimPenalty();

        int newKillerHearts = clampHearts(killerHearts + gain);
        int newVictimHearts = Math.max(1, victimHearts - loss);

        boolean ok = db.processKillTransaction(killerUuid, victimUuid, newKillerHearts, newVictimHearts);
        if (!ok) {
            return new KillOutcome(KillResultStatus.BLOCKED_DB_ERROR, killerHearts, victimHearts);
        }

        return new KillOutcome(
                isTargetKill ? KillResultStatus.SUCCESS_TARGET : KillResultStatus.SUCCESS_NORMAL,
                newKillerHearts,
                newVictimHearts
        );
    }
}
