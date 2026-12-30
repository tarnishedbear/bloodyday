package com.theossmp.bloodyday.manager;

import com.theossmp.bloodyday.BloodyDayPlugin;
import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.util.MessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class HeartItemManager {

    private final ConfigManager config;
    private final NamespacedKey itemKey;

    public HeartItemManager(BloodyDayPlugin plugin, ConfigManager config) {
        this.config = config;
        this.itemKey = new NamespacedKey(plugin, "permanent_heart_item");
    }

    public ItemStack createHeartItem() {
        ItemStack item = new ItemStack(config.getHeartItemMaterial(), 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MessageUtil.color(config.getHeartItemName()));
            List<Component> lore = new ArrayList<>();
            for (String line : config.getHeartItemLore()) {
                lore.add(MessageUtil.color(line));
            }
            meta.lore(lore);
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isHeartItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(itemKey, PersistentDataType.BYTE);
    }

    public void giveHeartItems(Player target, int amount) {
        for (int i = 0; i < amount; i++) {
            Map<Integer, ItemStack> overflow = target.getInventory().addItem(createHeartItem());
            for (ItemStack drop : overflow.values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), drop);
            }
        }
    }
}
