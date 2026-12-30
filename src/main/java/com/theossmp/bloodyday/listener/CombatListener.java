package com.theossmp.bloodyday.listener;

import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.manager.EventManager;
import com.theossmp.bloodyday.manager.HeartManager;
import com.theossmp.bloodyday.manager.TargetManager;
import com.theossmp.bloodyday.util.MessageUtil;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

public class CombatListener implements Listener {

    private final ConfigManager config;
    private final EventManager eventManager;
    private final HeartManager heartManager;
    private final TargetManager targetManager;

    public CombatListener(
            ConfigManager config,
            EventManager eventManager,
            HeartManager heartManager,
            TargetManager targetManager
    ) {
        this.config = config;
        this.eventManager = eventManager;
        this.heartManager = heartManager;
        this.targetManager = targetManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvpDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        if (!eventManager.isProtectionActive()) return;

        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }

        if (attacker != null && !attacker.getUniqueId().equals(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
            String timeStr = MessageUtil.formatDuration(eventManager.getProtectionRemainingSeconds());
            attacker.sendActionBar(MessageUtil.color(
                    config.getMessage("protection-blocked").replace("%time%", timeStr)));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!eventManager.isEconomyActive() || eventManager.isProtectionActive()) {
            return;
        }

        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        boolean isTarget = targetManager.isAssignedTarget(killer.getUniqueId(), victim.getUniqueId());
        HeartManager.KillOutcome outcome = heartManager.handleKill(
                killer.getUniqueId(), victim.getUniqueId(), isTarget);

        switch (outcome.status()) {
            case SUCCESS_TARGET -> {
                heartManager.applyMaxHealth(killer, outcome.killerNewHearts());
                heartManager.applyMaxHealth(victim, outcome.victimNewHearts());
                killer.sendMessage(MessageUtil.color(
                        config.getMessage("kill-target-killer").replace("%victim%", victim.getName())));
                victim.sendMessage(MessageUtil.color(
                        config.getMessage("kill-target-victim").replace("%killer%", killer.getName())));
                MessageUtil.playSound(killer, config.getSound("kill-target"));
            }
            case SUCCESS_NORMAL -> {
                heartManager.applyMaxHealth(killer, outcome.killerNewHearts());
                heartManager.applyMaxHealth(victim, outcome.victimNewHearts());
                killer.sendMessage(MessageUtil.color(
                        config.getMessage("kill-normal-killer").replace("%victim%", victim.getName())));
                victim.sendMessage(MessageUtil.color(
                        config.getMessage("kill-normal-victim").replace("%killer%", killer.getName())));
                MessageUtil.playSound(killer, config.getSound("kill-normal"));
            }
            case BLOCKED_VICTIM_MIN_HEARTS -> {
                killer.sendMessage(MessageUtil.color(
                        config.getMessage("kill-protected-victim")
                                .replace("%victim%", victim.getName())
                                .replace("%hearts%", String.valueOf(config.getMinVictimHearts()))));
            }
            case BLOCKED_DUPLICATE_KILL -> {
                killer.sendMessage(MessageUtil.color(
                        config.getMessage("kill-duplicate").replace("%victim%", victim.getName())));
            }
            case BLOCKED_DB_ERROR -> {
            }
        }
    }
}
