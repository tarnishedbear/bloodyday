package com.theossmp.bloodyday.manager;

import com.theossmp.bloodyday.BloodyDayPlugin;
import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.database.DatabaseManager;
import com.theossmp.bloodyday.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class EventManager {

    private final BloodyDayPlugin plugin;
    private final ConfigManager config;
    private final DatabaseManager db;
    private final TargetManager targetManager;

    private boolean active;
    private boolean economyActive;
    private long protectionRemainingSeconds;
    private BukkitTask timerTask;

    public EventManager(BloodyDayPlugin plugin, ConfigManager config, DatabaseManager db, TargetManager targetManager) {
        this.plugin = plugin;
        this.config = config;
        this.db = db;
        this.targetManager = targetManager;
        restoreState();
    }

    private void restoreState() {
        DatabaseManager.EventState state = db.loadEventState();
        this.active = state.active();
        this.economyActive = state.economyActive();
        this.protectionRemainingSeconds = state.protectionRemainingSeconds();
        if (this.active && this.protectionRemainingSeconds > 0) {
            startTimer();
        }
    }

    public boolean isActive() {
        return active;
    }

    public boolean isEconomyActive() {
        return economyActive;
    }

    public boolean isProtectionActive() {
        return active && protectionRemainingSeconds > 0;
    }

    public long getProtectionRemainingSeconds() {
        return protectionRemainingSeconds;
    }

    public boolean startEvent() {
        if (active) {
            return false;
        }
        this.active = true;
        this.economyActive = true;
        this.protectionRemainingSeconds = config.getProtectionMinutes() * 60L;
        persist();

        MessageUtil.broadcast(config.getMessage("event-started"));
        String timeStr = MessageUtil.formatDuration(protectionRemainingSeconds);
        MessageUtil.broadcast(config.getMessage("protection-active").replace("%time%", timeStr));

        for (Player p : Bukkit.getOnlinePlayers()) {
            MessageUtil.playSound(p, config.getSound("event-start"));
        }

        if (targetManager.isEnabled()) {
            Map<UUID, Map.Entry<UUID, String>> assigned = targetManager.assignRandomTargets();
            for (Map.Entry<UUID, Map.Entry<UUID, String>> e : assigned.entrySet()) {
                Player p = Bukkit.getPlayer(e.getKey());
                if (p != null) {
                    p.sendMessage(MessageUtil.color(
                            config.getMessage("target-assigned").replace("%target%", e.getValue().getValue())));
                }
            }
        }

        startTimer();
        return true;
    }

    public boolean stopEvent() {
        if (!active && !economyActive) {
            return false;
        }
        this.active = false;
        this.economyActive = false;
        this.protectionRemainingSeconds = 0;
        cancelTimer();
        persist();

        MessageUtil.broadcast(config.getMessage("economy-frozen"));
        return true;
    }

    private void startTimer() {
        cancelTimer();
        List<Integer> notifyMinutes = config.getCountdownBroadcastMinutes();

        timerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!active) {
                cancelTimer();
                return;
            }
            if (protectionRemainingSeconds > 0) {
                protectionRemainingSeconds--;
                if (protectionRemainingSeconds % 60 == 0) {
                    long minsLeft = protectionRemainingSeconds / 60;
                    if (minsLeft > 0 && notifyMinutes.contains((int) minsLeft)) {
                        MessageUtil.broadcast(config.getMessage("protection-active")
                                .replace("%time%", MessageUtil.formatDuration(protectionRemainingSeconds)));
                    }
                    persist();
                }
                if (protectionRemainingSeconds == 0) {
                    persist();
                    MessageUtil.broadcast(config.getMessage("pvp-enabled"));
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        MessageUtil.playSound(p, config.getSound("pvp-enabled"));
                    }
                    cancelTimer();
                }
            }
        }, 20L, 20L);
    }

    public void cancelTimer() {
        if (timerTask != null) {
            timerTask.cancel();
            timerTask = null;
        }
    }

    public void persist() {
        db.saveEventState(active, economyActive, protectionRemainingSeconds);
    }
}
