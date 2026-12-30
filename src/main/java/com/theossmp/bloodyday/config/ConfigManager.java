package com.theossmp.bloodyday.config;

import com.theossmp.bloodyday.BloodyDayPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

public class ConfigManager {

    private final BloodyDayPlugin plugin;
    private FileConfiguration config;

    public ConfigManager(BloodyDayPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
    }

    public int getStartingHearts() {
        return config.getInt("hearts.starting", 10);
    }

    public int getMinVictimHearts() {
        return config.getInt("hearts.min-victim-hearts", 7);
    }

    public int getNormalKillReward() {
        return config.getInt("hearts.normal-kill-reward", 1);
    }

    public int getNormalVictimPenalty() {
        return config.getInt("hearts.normal-victim-penalty", 1);
    }

    public int getTargetKillReward() {
        return config.getInt("hearts.target-kill-reward", 2);
    }

    public int getTargetVictimPenalty() {
        return config.getInt("hearts.target-victim-penalty", 1);
    }

    public int getMaxHearts() {
        return config.getInt("hearts.max-hearts", 20);
    }

    public int getProtectionMinutes() {
        return config.getInt("event.pvp-protection-minutes", 30);
    }

    public List<Integer> getCountdownBroadcastMinutes() {
        return config.getIntegerList("event.countdown-broadcast-minutes");
    }

    public boolean isTargetsEnabled() {
        return config.getBoolean("targets.enabled", true);
    }

    public void setTargetsEnabled(boolean enabled) {
        config.set("targets.enabled", enabled);
        plugin.saveConfig();
    }

    public boolean isPreferUniqueTargets() {
        return config.getBoolean("targets.prefer-unique", true);
    }

    public Material getHeartItemMaterial() {
        String mat = config.getString("heart-item.material", "RED_DYE");
        Material parsed = Material.matchMaterial(mat);
        return parsed != null ? parsed : Material.RED_DYE;
    }

    public String getHeartItemName() {
        return config.getString("heart-item.display-name", "&c&lPermanent Heart");
    }

    public List<String> getHeartItemLore() {
        return config.getStringList("heart-item.lore");
    }

    public String getDatabaseFile() {
        return config.getString("database.file", "bloodyday.db");
    }

    public boolean isDebug() {
        return config.getBoolean("debug", false);
    }

    public String getSound(String key) {
        return config.getString("sounds." + key, "");
    }

    public String getMessage(String key) {
        return config.getString("messages." + key, "&cMissing message: " + key);
    }
}
