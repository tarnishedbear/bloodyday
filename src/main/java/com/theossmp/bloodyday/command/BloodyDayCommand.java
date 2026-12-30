package com.theossmp.bloodyday.command;

import com.theossmp.bloodyday.config.ConfigManager;
import com.theossmp.bloodyday.manager.EventManager;
import com.theossmp.bloodyday.manager.HeartItemManager;
import com.theossmp.bloodyday.manager.HeartManager;
import com.theossmp.bloodyday.manager.TargetManager;
import com.theossmp.bloodyday.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class BloodyDayCommand implements CommandExecutor, TabCompleter {

    private final ConfigManager config;
    private final EventManager eventManager;
    private final HeartManager heartManager;
    private final TargetManager targetManager;
    private final HeartItemManager heartItemManager;

    public BloodyDayCommand(
            ConfigManager config,
            EventManager eventManager,
            HeartManager heartManager,
            TargetManager targetManager,
            HeartItemManager heartItemManager
    ) {
        this.config = config;
        this.eventManager = eventManager;
        this.heartManager = heartManager;
        this.targetManager = targetManager;
        this.heartItemManager = heartItemManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendInfo(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "start" -> {
                if (!isAdmin(sender)) return deny(sender);
                if (!eventManager.startEvent()) {
                    sender.sendMessage(MessageUtil.color(config.getMessage("event-already-running")));
                }
            }
            case "stop" -> {
                if (!isAdmin(sender)) return deny(sender);
                if (!eventManager.stopEvent()) {
                    sender.sendMessage(MessageUtil.color(config.getMessage("event-not-running")));
                }
            }
            case "reload" -> {
                if (!isAdmin(sender)) return deny(sender);
                config.reload();
                sender.sendMessage(MessageUtil.color(config.getMessage("config-reloaded")));
            }
            case "info" -> sendInfo(sender);
            case "heartgive" -> {
                if (!isAdmin(sender)) return deny(sender);
                if (!(sender instanceof Player admin)) {
                    sender.sendMessage(MessageUtil.color(config.getMessage("only-players")));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday heartgive <amount>"));
                    return true;
                }
                int amount;
                try {
                    amount = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(MessageUtil.color("&cInvalid amount."));
                    return true;
                }
                if (amount <= 0 || amount > 64) {
                    sender.sendMessage(MessageUtil.color("&cAmount must be between 1 and 64."));
                    return true;
                }
                heartItemManager.giveHeartItems(admin, amount);
                sender.sendMessage(MessageUtil.color(
                        config.getMessage("heart-item-given")
                                .replace("%amount%", String.valueOf(amount))
                                .replace("%player%", admin.getName())));
            }
            case "target" -> handleTarget(sender, args);
            default -> sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday <start|stop|target|heartgive|reload|info>"));
        }
        return true;
    }

    private void handleTarget(CommandSender sender, String[] args) {
        if (args.length == 1) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(MessageUtil.color(config.getMessage("only-players")));
                return;
            }
            if (!player.hasPermission("bloodyday.target") && !isAdmin(player)) {
                deny(player);
                return;
            }
            if (!targetManager.isEnabled()) {
                player.sendMessage(MessageUtil.color(config.getMessage("target-disabled")));
                return;
            }
            Optional<Map.Entry<UUID, String>> target = targetManager.getTargetFor(player.getUniqueId());
            if (target.isEmpty()) {
                player.sendMessage(MessageUtil.color(config.getMessage("target-none")));
            } else {
                player.sendMessage(MessageUtil.color(
                        config.getMessage("target-assigned").replace("%target%", target.get().getValue())));
            }
            return;
        }

        if (!isAdmin(sender)) {
            deny(sender);
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "enable" -> {
                config.setTargetsEnabled(true);
                sender.sendMessage(MessageUtil.color("&aTarget system enabled."));
            }
            case "disable" -> {
                config.setTargetsEnabled(false);
                sender.sendMessage(MessageUtil.color("&cTarget system disabled."));
            }
            case "reload" -> {
                config.reload();
                if (eventManager.isActive() && targetManager.isEnabled()) {
                    targetManager.assignRandomTargets();
                }
                sender.sendMessage(MessageUtil.color("&aTarget system reloaded."));
            }
            case "list" -> {
                if (args.length < 3) {
                    sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday target list <add|remove|clear> [player]"));
                    return;
                }
                String listAction = args[2].toLowerCase(Locale.ROOT);
                switch (listAction) {
                    case "add" -> {
                        if (args.length < 4) {
                            sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday target list add <player>"));
                            return;
                        }
                        OfflinePlayer target = Bukkit.getOfflinePlayer(args[3]);
                        if (target.getName() == null && !target.hasPlayedBefore() && !target.isOnline()) {
                            sender.sendMessage(MessageUtil.color("&cPlayer not found: " + args[3]));
                            return;
                        }
                        String name = target.getName() != null ? target.getName() : args[3];
                        if (targetManager.addToPool(target.getUniqueId(), name)) {
                            sender.sendMessage(MessageUtil.color("&aAdded &f" + name + " &ato the target pool."));
                        } else {
                            sender.sendMessage(MessageUtil.color("&e" + name + " is already in the target pool."));
                        }
                    }
                    case "remove" -> {
                        if (args.length < 4) {
                            sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday target list remove <player>"));
                            return;
                        }
                        OfflinePlayer target = Bukkit.getOfflinePlayer(args[3]);
                        if (targetManager.removeFromPool(target.getUniqueId())) {
                            sender.sendMessage(MessageUtil.color("&aRemoved &f" + args[3] + " &afrom the target pool."));
                        } else {
                            sender.sendMessage(MessageUtil.color("&cPlayer not found in target pool."));
                        }
                    }
                    case "clear" -> {
                        targetManager.clearPool();
                        sender.sendMessage(MessageUtil.color("&aCleared the target pool and assignments."));
                    }
                    default -> sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday target list <add|remove|clear> [player]"));
                }
            }
            default -> sender.sendMessage(MessageUtil.color("&cUsage: /bloodyday target <enable|disable|list|reload>"));
        }
    }

    private void sendInfo(CommandSender sender) {
        String state = eventManager.isActive() ? "&aACTIVE" : "&cSTOPPED";
        String econ = eventManager.isEconomyActive() ? "&aACTIVE" : "&cFROZEN";
        String prot = eventManager.isProtectionActive()
                ? "&e" + MessageUtil.formatDuration(eventManager.getProtectionRemainingSeconds())
                : "&aOFF";
        sender.sendMessage(MessageUtil.color("&4&l=== BLOODYDAY INFO ==="));
        sender.sendMessage(MessageUtil.color("&7Event: " + state + " &8| &7Economy: " + econ));
        sender.sendMessage(MessageUtil.color("&7PvP Protection: " + prot));
        sender.sendMessage(MessageUtil.color("&7Target Pool Size: &f" + targetManager.getPool().size()));
        if (sender instanceof Player p) {
            sender.sendMessage(MessageUtil.color("&7Your Hearts: &c" + heartManager.getHearts(p.getUniqueId())));
        }
    }

    private boolean isAdmin(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("bloodyday.admin");
    }

    private boolean deny(CommandSender sender) {
        sender.sendMessage(MessageUtil.color(config.getMessage("no-permission")));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("target", "info"));
            if (isAdmin(sender)) subs.addAll(List.of("start", "stop", "heartgive", "reload"));
            return filter(subs, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("target") && isAdmin(sender)) {
            return filter(List.of("enable", "disable", "list", "reload"), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("target")
                && args[1].equalsIgnoreCase("list") && isAdmin(sender)) {
            return filter(List.of("add", "remove", "clear"), args[2]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("target")
                && args[1].equalsIgnoreCase("list") && isAdmin(sender)) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return filter(names, args[3]);
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
