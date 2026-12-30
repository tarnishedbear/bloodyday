package com.theossmp.bloodyday.listener;

import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.manager.HeartItemManager;
import com.theossmp.bloodyday.manager.HeartManager;
import com.theossmp.bloodyday.util.MessageUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HeartItemListener implements Listener {

    private final ConfigManager config;
    private final HeartManager heartManager;
    private final HeartItemManager heartItemManager;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public HeartItemListener(ConfigManager config, HeartManager heartManager, HeartItemManager heartItemManager) {
        this.config = config;
        this.heartManager = heartManager;
        this.heartItemManager = heartItemManager;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseHeartItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (!heartItemManager.isHeartItem(item)) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        long now = System.currentTimeMillis();
        Long last = cooldowns.get(player.getUniqueId());
        if (last != null && now - last < 250L) {
            return;
        }
        cooldowns.put(player.getUniqueId(), now);

        int currentHearts = heartManager.getHearts(player.getUniqueId());
        int maxHearts = config.getMaxHearts();
        if (maxHearts > 0 && currentHearts >= maxHearts) {
            player.sendMessage(MessageUtil.color(
                    config.getMessage("heart-item-max").replace("%max%", String.valueOf(maxHearts))));
            return;
        }

        item.setAmount(item.getAmount() - 1);
        heartManager.setHearts(player, currentHearts + 1);

        player.sendMessage(MessageUtil.color(config.getMessage("heart-item-used")));
        MessageUtil.playSound(player, config.getSound("heart-item-use"));
    }
}
