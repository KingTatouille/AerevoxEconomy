package com.aerevox.economy.commands;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Command handler for administrative commands like reload
 */
public class AdminCommand implements CommandExecutor, TabCompleter {

    private final AerevoxEconomy plugin;
    private final List<String> subCommands;
    
    public AdminCommand(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.subCommands = Arrays.asList("reload", "reloadpricebook");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("aerevoxeconomy.admin")) {
            plugin.getMessageManager().sendMessage(sender, "general.no_permission");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage("§6=== §bAerevoxEconomy §6===");
            sender.sendMessage("§7Utilisez §f/aerevoxeconomy reload §7pour recharger la configuration");
            sender.sendMessage("§7Utilisez §f/aerevoxeconomy reloadpricebook §7pour recharger le livre des prix");
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        if ("reload".equals(subCommand)) {
            return handleReloadCommand(sender);
        } else if ("reloadpricebook".equals(subCommand)) {
            return handleReloadPriceBookCommand(sender);
        } else {
            sender.sendMessage("§cCommande inconnue. Utilisez §7/aerevoxeconomy reload §7ou §7/aerevoxeconomy reloadpricebook");
            return false;
        }
    }
    
    /**
     * Handle the /aerevoxeconomy reload command
     */
    private boolean handleReloadCommand(CommandSender sender) {
        // Reload configuration
        plugin.getConfigManager().reloadConfigs();
        
        // Reload other managers if needed
        plugin.getCurrencyManager().reload();
        plugin.getDiscordManager().reload();
        
        sender.sendMessage("§aConfiguration rechargée avec succès !");
        return true;
    }
    
    /**
     * Handle the /aerevoxeconomy reloadpricebook command
     */
    private boolean handleReloadPriceBookCommand(CommandSender sender) {
        // Force reload price book
        plugin.getConfigManager().forceReloadConfigs();
        
        // Reload economy manager price book
        plugin.getEconomyManager().reloadPriceBook();
        
        sender.sendMessage("§aPrice book rechargé avec succès !");
        sender.sendMessage("§7Nombre d'items chargés: §f" + plugin.getEconomyManager().getMaterialPrices().size());
        return true;
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (args.length == 1) {
            // Suggest subcommands
            for (String subCommand : subCommands) {
                if (subCommand.startsWith(args[0].toLowerCase())) {
                    completions.add(subCommand);
                }
            }
        }
        
        return completions;
    }
}
