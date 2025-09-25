package com.aerevox.economy.commands;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.market.WanderingMerchantManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Command handler for the /merchant command and its subcommands
 */
public class WanderingMerchantCommand implements CommandExecutor, TabCompleter {

    private final AerevoxEconomy plugin;
    private final List<String> subCommands;
    
    public WanderingMerchantCommand(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.subCommands = Arrays.asList("info", "locate", "buy", "list");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            plugin.getMessageManager().sendMessage(sender, "general.player_only");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            // Default command: show merchant info
            return handleInfoCommand(player, args);
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "info":
                return handleInfoCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "locate":
                return handleLocateCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "buy":
                return handleBuyCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "list":
                return handleListCommand(player, Arrays.copyOfRange(args, 1, args.length));
            default:
                plugin.getMessageManager().sendMessage(player, "general.unknown_command");
                return false;
        }
    }
    
    /**
     * Handle the /merchant info command
     */
    private boolean handleInfoCommand(Player player, String[] args) {
        WanderingMerchantManager merchantManager = plugin.getWanderingMerchantManager();
        
        if (merchantManager.isPresent()) {
            // Merchant is present
            long timeUntilDeparture = merchantManager.getTimeUntilDeparture();
            long hours = TimeUnit.MILLISECONDS.toHours(timeUntilDeparture);
            long minutes = TimeUnit.MILLISECONDS.toMinutes(timeUntilDeparture) % 60;
            
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("hours", String.valueOf(hours));
            placeholders.put("minutes", String.valueOf(minutes));
            
            plugin.getMessageManager().sendMessage(player, "merchant.info.present", placeholders);
        } else {
            // Merchant is not present
            long timeUntilArrival = merchantManager.getTimeUntilArrival();
            long hours = TimeUnit.MILLISECONDS.toHours(timeUntilArrival);
            long minutes = TimeUnit.MILLISECONDS.toMinutes(timeUntilArrival) % 60;
            
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("hours", String.valueOf(hours));
            placeholders.put("minutes", String.valueOf(minutes));
            
            plugin.getMessageManager().sendMessage(player, "merchant.info.absent", placeholders);
        }
        
        return true;
    }
    
    /**
     * Handle the /merchant locate command
     */
    private boolean handleLocateCommand(Player player, String[] args) {
        WanderingMerchantManager merchantManager = plugin.getWanderingMerchantManager();
        
        if (!merchantManager.isPresent()) {
            plugin.getMessageManager().sendMessage(player, "merchant.locate.not_present");
            return false;
        }
        
        // Check if player has permission to locate merchant
        if (!player.hasPermission("aerevox.economy.merchant.locate")) {
            plugin.getMessageManager().sendMessage(player, "general.no_permission");
            return false;
        }
        
        // Get merchant location
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("world", merchantManager.getCurrentLocation().getWorld().getName());
        placeholders.put("x", String.valueOf(Math.round(merchantManager.getCurrentLocation().getX())));
        placeholders.put("y", String.valueOf(Math.round(merchantManager.getCurrentLocation().getY())));
        placeholders.put("z", String.valueOf(Math.round(merchantManager.getCurrentLocation().getZ())));
        
        plugin.getMessageManager().sendMessage(player, "merchant.locate.success", placeholders);
        return true;
    }
    
    /**
     * Handle the /merchant buy command
     */
    private boolean handleBuyCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "merchant.buy.usage");
            return false;
        }
        
        WanderingMerchantManager merchantManager = plugin.getWanderingMerchantManager();
        
        if (!merchantManager.isPresent()) {
            plugin.getMessageManager().sendMessage(player, "merchant.buy.not_present");
            return false;
        }
        
        try {
            UUID offerId = UUID.fromString(args[0]);
            boolean success = merchantManager.buyOffer(player, offerId);
            return success;
        } catch (IllegalArgumentException e) {
            plugin.getMessageManager().sendMessage(player, "merchant.buy.invalid_id");
            return false;
        }
    }
    
    /**
     * Handle the /merchant list command
     */
    private boolean handleListCommand(Player player, String[] args) {
        WanderingMerchantManager merchantManager = plugin.getWanderingMerchantManager();
        
        if (!merchantManager.isPresent()) {
            plugin.getMessageManager().sendMessage(player, "merchant.list.not_present");
            return false;
        }
        
        // List all offers
        plugin.getMessageManager().sendMessage(player, "merchant.list.header");
        
        merchantManager.getOffers().forEach((id, offer) -> {
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("id", id.toString());
            placeholders.put("item", offer.getItem().getType().name());
            placeholders.put("amount", String.valueOf(offer.getItem().getAmount()));
            placeholders.put("price", plugin.getCurrencyManager().formatCurrency(offer.getPrice()));
            placeholders.put("stock", String.valueOf(offer.getStock()));
            
            if (offer.isPremium()) {
                placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.premium.name", "Gemmes"));
                placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.premium.symbol", "ud83dudc8e"));
                plugin.getMessageManager().sendMessage(player, "merchant.list.premium_item", placeholders);
            } else {
                placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats"));
                placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
                plugin.getMessageManager().sendMessage(player, "merchant.list.regular_item", placeholders);
            }
        });
        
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
        } else if (args.length == 2) {
            // Suggest offer IDs for buy command
            if (args[0].equalsIgnoreCase("buy") && sender instanceof Player) {
                Player player = (Player) sender;
                WanderingMerchantManager merchantManager = plugin.getWanderingMerchantManager();
                
                if (merchantManager.isPresent()) {
                    merchantManager.getOffers().keySet().forEach(id -> {
                        String idString = id.toString();
                        if (idString.startsWith(args[1])) {
                            completions.add(idString);
                        }
                    });
                }
            }
        }
        
        return completions;
    }
}
