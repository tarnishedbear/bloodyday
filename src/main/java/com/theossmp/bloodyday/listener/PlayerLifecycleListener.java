package com.theossmp.bloodyday.listener;

import com.theossmp.bloodyday.manager.HeartManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class PlayerLifecycleListener implements Listener {

    private final HeartManager heartManager;

    public PlayerLifecycleListener(HeartManager heartManager) {
        this.heartManager = heartManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        int hearts = heartManager.getHearts(player.getUniqueId());
        heartManager.applyMaxHealth(player, hearts);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        int hearts = heartManager.getHearts(player.getUniqueId());
        heartManager.applyMaxHealth(player, hearts);
    }
}
