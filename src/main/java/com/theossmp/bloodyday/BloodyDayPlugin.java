package com.theossmp.bloodyday;

import com.theossmp.bloodyday.command.BloodyDayCommand;
import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.database.DatabaseManager;
import com.theossmp.bloodyday.listener.CombatListener;
import com.theossmp.bloodyday.listener.HeartItemListener;
import com.theossmp.bloodyday.listener.PlayerLifecycleListener;
import com.theossmp.bloodyday.manager.EventManager;
import com.theossmp.bloodyday.manager.HeartItemManager;
import com.theossmp.bloodyday.manager.HeartManager;
import com.theossmp.bloodyday.manager.TargetManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;

public class BloodyDayPlugin extends JavaPlugin {

    private DatabaseManager databaseManager;
    private EventManager eventManager;

    @Override
    public void onEnable() {
        ConfigManager configManager = new ConfigManager(this);
        this.databaseManager = new DatabaseManager(
                new File(getDataFolder(), configManager.getDatabaseFile()), getLogger());
        try {
            databaseManager.connect();
        } catch (SQLException e) {
            getLogger().severe("Failed to connect to SQLite database! Disabling BloodyDay.");
            e.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        HeartManager heartManager = new HeartManager(configManager, databaseManager);
        TargetManager targetManager = new TargetManager(configManager, databaseManager);
        HeartItemManager heartItemManager = new HeartItemManager(this, configManager);
        this.eventManager = new EventManager(this, configManager, databaseManager, targetManager);

        getServer().getPluginManager().registerEvents(
                new CombatListener(configManager, eventManager, heartManager, targetManager), this);
        getServer().getPluginManager().registerEvents(
                new HeartItemListener(configManager, heartManager, heartItemManager), this);
        getServer().getPluginManager().registerEvents(
                new PlayerLifecycleListener(heartManager), this);

        BloodyDayCommand cmd = new BloodyDayCommand(
                configManager, eventManager, heartManager, targetManager, heartItemManager);
        PluginCommand root = getCommand("bloodyday");
        if (root != null) {
            root.setExecutor(cmd);
            root.setTabCompleter(cmd);
        }

        getLogger().info("BloodyDay v1.0.0 enabled.");
    }

    @Override
    public void onDisable() {
        if (eventManager != null) {
            eventManager.cancelTimer();
            eventManager.persist();
        }
        if (databaseManager != null) {
            databaseManager.close();
        }
        getLogger().info("BloodyDay disabled cleanly.");
    }
}
