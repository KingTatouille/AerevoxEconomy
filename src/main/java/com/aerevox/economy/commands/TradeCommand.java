package com.aerevox.economy.commands;

import org.bukkit.inventory.ItemStack;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Command handler for the /trade command and its subcommands
 */
public class TradeCommand implements CommandExecutor, TabCompleter {

    private final AerevoxEconomy plugin;
    private final List<String> subCommands;
    
    public TradeCommand(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.subCommands = Arrays.asList("send", "accept", "deny", "add", "remove", "confirm", "cancel");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            plugin.getMessageManager().sendMessage(sender, "general.player_only");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            // Display help
            displayHelp(player);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "send":
                return handleSendCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "accept":
                return handleAcceptCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "deny":
                return handleDenyCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "add":
                return handleAddCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "remove":
                return handleRemoveCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "confirm":
                return handleConfirmCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "cancel":
                return handleCancelCommand(player, Arrays.copyOfRange(args, 1, args.length));
            default:
                plugin.getMessageManager().sendMessage(player, "general.unknown_command");
                return false;
        }
    }
    
    /**
     * Display help information to the player
     */
    private void displayHelp(Player player) {
        plugin.getMessageManager().sendMessage(player, "trade.help.header");
        plugin.getMessageManager().sendMessage(player, "trade.help.send");
        plugin.getMessageManager().sendMessage(player, "trade.help.accept");
        plugin.getMessageManager().sendMessage(player, "trade.help.deny");
        plugin.getMessageManager().sendMessage(player, "trade.help.add");
        plugin.getMessageManager().sendMessage(player, "trade.help.remove");
        plugin.getMessageManager().sendMessage(player, "trade.help.confirm");
        plugin.getMessageManager().sendMessage(player, "trade.help.cancel");
    }
    
    /**
     * Handle the /trade send command
     */
    private boolean handleSendCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "trade.send.usage");
            return false;
        }
        
        String targetName = args[0];
        Player target = Bukkit.getPlayer(targetName);
        
        if (target == null) {
            plugin.getMessageManager().sendMessage(player, "general.player_not_found");
            return false;
        }
        
        if (target.equals(player)) {
            plugin.getMessageManager().sendMessage(player, "trade.send.self");
            return false;
        }
        
        boolean success = plugin.getTradeManager().sendTradeRequest(player, target);
        return success;
    }
    
    /**
     * Handle the /trade accept command
     */
    private boolean handleAcceptCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "trade.accept.usage");
            return false;
        }
        
        String senderName = args[0];
        Player sender = Bukkit.getPlayer(senderName);
        
        if (sender == null) {
            plugin.getMessageManager().sendMessage(player, "general.player_not_found");
            return false;
        }
        
        boolean success = plugin.getTradeManager().acceptTradeRequest(player, sender);
        return success;
    }
    
    /**
     * Handle the /trade deny command
     */
    private boolean handleDenyCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "trade.deny.usage");
            return false;
        }
        
        String senderName = args[0];
        Player sender = Bukkit.getPlayer(senderName);
        
        if (sender == null) {
            plugin.getMessageManager().sendMessage(player, "general.player_not_found");
            return false;
        }
        
        boolean success = plugin.getTradeManager().denyTradeRequest(player, sender);
        return success;
    }
    
    /**
     * Handle the /trade add command
     */
    private boolean handleAddCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "trade.add.usage");
            return false;
        }
        
        try {
            int slot = Integer.parseInt(args[0]);
            ItemStack itemToAdd = player.getInventory().getItem(slot);

            if (itemToAdd == null) {
                plugin.getMessageManager().sendMessage(player, "&cIl n'y a aucun objet dans cet emplacement.");
                return false;
            }

            boolean success = plugin.getTradeManager().addItemToTrade(player, itemToAdd);
            return success;
        } catch (NumberFormatException e) {
            plugin.getMessageManager().sendMessage(player, "trade.add.invalid_slot");
            return false;
        }
    }
    
    /**
     * Handle the /trade remove command
     */
    private boolean handleRemoveCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "trade.remove.usage");
            return false;
        }
        
        try {
            int slot = Integer.parseInt(args[0]);
            boolean success = plugin.getTradeManager().removeItemFromTrade(player, slot);
            return success;
        } catch (NumberFormatException e) {
            plugin.getMessageManager().sendMessage(player, "trade.remove.invalid_slot");
            return false;
        }
    }
    
    /**
     * Handle the /trade confirm command
     */
    private boolean handleConfirmCommand(Player player, String[] args) {
        boolean success = plugin.getTradeManager().confirmTrade(player);
        return success;
    }
    
    /**
     * Handle the /trade cancel command
     */
    private boolean handleCancelCommand(Player player, String[] args) {
        boolean success = plugin.getTradeManager().cancelTrade(player);
        return success;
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
        } else if (args.length == 2) {
            // Suggest player names for certain subcommands
            String subCommand = args[0].toLowerCase();
            
            if (subCommand.equals("send") || subCommand.equals("accept") || subCommand.equals("deny")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        completions.add(player.getName());
                    }
                }
            }
        }
        
        return completions;
    }
}
