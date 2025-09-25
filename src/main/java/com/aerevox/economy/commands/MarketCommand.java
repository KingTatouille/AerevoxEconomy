package com.aerevox.economy.commands;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Command handler for the /market command and its subcommands
 */
public class MarketCommand implements CommandExecutor, TabCompleter {

    private final AerevoxEconomy plugin;
    private final List<String> subCommands;
    
    public MarketCommand(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.subCommands = Arrays.asList("open", "sell", "buy", "cancel", "boost", "annonce", "stats", "land", "auction");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            plugin.getMessageManager().sendMessage(sender, "general.player_only");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            // Default command: open market GUI
            return handleOpenCommand(player, args);
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "open":
                return handleOpenCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "sell":
                return handleSellCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "buy":
                return handleBuyCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "cancel":
                return handleCancelCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "boost":
                return handleBoostCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "annonce":
                return handleAnnonceCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "stats":
                return handleStatsCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "land":
                // Pass all args after "land" to the handler
                return handleLandCommand(player, Arrays.copyOfRange(args, 1, args.length));
            case "auction":
                return handleAuctionCommand(player, Arrays.copyOfRange(args, 1, args.length));
            default:
                plugin.getMessageManager().sendMessage(player, "general.unknown_command");
                return false;
        }
    }
    
    /**
     * Handle the /market open command
     */
    private boolean handleOpenCommand(Player player, String[] args) {
        // Open the market GUI
        plugin.getGUIManager().openMarketGUI(player);
        plugin.getMessageManager().sendMessage(player, "market.gui.opened");
        return true;
    }
    
    /**
     * Handle the /market sell command
     */
    private boolean handleSellCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "market.sell.usage");
            return false;
        }
        
        try {
            double price = Double.parseDouble(args[0]);
            ItemStack item = player.getInventory().getItemInMainHand();
            
            if (item == null || item.getType().isAir()) {
                plugin.getMessageManager().sendMessage(player, "market.sell.no_item");
                return false;
            }
            
            boolean success = (plugin.getMarketManager().createListing(player, item, price) != null);
            return success;
        } catch (NumberFormatException e) {
            plugin.getMessageManager().sendMessage(player, "market.sell.invalid_price");
            return false;
        }
    }
    
    /**
     * Handle the /market buy command
     */
    private boolean handleBuyCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "market.buy.usage");
            return false;
        }
        
        try {
            UUID listingId = UUID.fromString(args[0]);
            boolean success = plugin.getMarketManager().purchaseListing(player, listingId);
            return success;
        } catch (IllegalArgumentException e) {
            plugin.getMessageManager().sendMessage(player, "market.buy.invalid_id");
            return false;
        }
    }
    
    /**
     * Handle the /market cancel command
     */
    private boolean handleCancelCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "market.cancel.usage");
            return false;
        }
        
        try {
            UUID listingId = UUID.fromString(args[0]);
            boolean success = plugin.getMarketManager().cancelListing(player, listingId);
            return success;
        } catch (IllegalArgumentException e) {
            plugin.getMessageManager().sendMessage(player, "market.cancel.invalid_id");
            return false;
        }
    }
    
    /**
     * Handle the /market boost command
     */
    private boolean handleBoostCommand(Player player, String[] args) {
        if (args.length < 2) { // Expecting <listingId> <hours>
            plugin.getMessageManager().sendMessage(player, "market.boost.usage");
            return false;
        }
        
        try {
            UUID listingId = UUID.fromString(args[0]);
            int hours = Integer.parseInt(args[1]);
            
            if (hours <= 0) {
                plugin.getMessageManager().sendMessage(player, "market.boost.invalid_hours");
                return false;
            }
            
            boolean success = plugin.getMarketManager().boostListing(player, listingId, hours);
            return success;
        } catch (NumberFormatException e) { // Covers Integer parsing for hours
            plugin.getMessageManager().sendMessage(player, "market.boost.invalid_hours_format");
            return false;
        } catch (IllegalArgumentException e) { // Covers UUID parsing
            plugin.getMessageManager().sendMessage(player, "market.boost.invalid_id");
            return false;
        }
    }
    
    /**
     * Handle the /market annonce command
     */
    private boolean handleAnnonceCommand(Player player, String[] args) {
        if (args.length < 1) {
            plugin.getMessageManager().sendMessage(player, "market.annonce.usage");
            return false;
        }
        
        // Join all remaining args as the message
        String message = String.join(" ", args);
        boolean success = plugin.getMarketManager().createAnnouncement(player, message);
        return success;
    }
    
    /**
     * Handle the /market stats command
     */
    private boolean handleStatsCommand(Player player, String[] args) {
        // Get player's market statistics and display them
        // For now, just send a placeholder message
        plugin.getMessageManager().sendMessage(player, "market.stats.header");
        plugin.getMessageManager().sendMessage(player, "market.stats.listings", Map.of("count", "0"));
        plugin.getMessageManager().sendMessage(player, "market.stats.sales", Map.of("count", "0", "total", "0"));
        return true;
    }
    
    /**
     * Handle the /market land command
     */
    private boolean handleLandCommand(Player player, String[] args) {
        // args here are the arguments *after* "land"
        if (args.length < 1) { // Not enough for a sub-sub-command like "create"
            plugin.getMessageManager().sendMessage(player, "market.land.usage");
            return false;
        }
        
        String landSubCommand = args[0].toLowerCase(); // This is "create", "upgrade", etc.
        
        switch (landSubCommand) {
            case "create":
                // Command: /market land create <territoryId> <marketName>
                // args for handleLandCommand: ["create", "territoryIdString", "marketName"]
                // So, args.length should be 3 for this case.
                if (args.length < 3) { 
                    plugin.getMessageManager().sendMessage(player, "market.land.create.usage"); // Usage: /market land create <territoryId> <name>
                    return false;
                }
                
                String territoryIdString = args[1];
                String marketName = args[2]; // Or String.join(" ", Arrays.copyOfRange(args, 2, args.length)) if name can have spaces
                
                try {
                    UUID territoryId = UUID.fromString(territoryIdString);
                    boolean success = plugin.getTerritorialMarketManager().createMarket(player, territoryId, marketName);
                    return success;
                } catch (IllegalArgumentException e) { // Catches UUID.fromString errors
                    plugin.getMessageManager().sendMessage(player, "market.land.create.invalid_territory_id_format");
                    return false;
                }
            case "upgrade":
                // This would typically get the territory ID from the player's location
                // For now, just use a random UUID
                UUID upgradeId = UUID.randomUUID();
                boolean upgradeSuccess = plugin.getTerritorialMarketManager().upgradeMarket(player, upgradeId);
                return upgradeSuccess;
            default:
                plugin.getMessageManager().sendMessage(player, "market.land.unknown_command");
                return false;
        }
    }
    
    /**
     * Handle the /market auction command
     */
    private boolean handleAuctionCommand(Player player, String[] args) {
        if (args.length == 0) {
            // Open auction GUI
            plugin.getGUIManager().openAuctionGUI(player);
            // plugin.getMessageManager().sendMessage(player, "market.auction.opened"); // GUIManager might send its own message
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "create":
                if (args.length < 3) {
                    plugin.getMessageManager().sendMessage(player, "market.auction.create.usage");
                    return false;
                }
                try {
                    double startingPrice = Double.parseDouble(args[1]);
                    int durationHours = Integer.parseInt(args[2]);
                    ItemStack item = player.getInventory().getItemInMainHand();
                    
                    if (item == null || item.getType().isAir()) {
                        plugin.getMessageManager().sendMessage(player, "market.auction.create.no_item");
                        return false;
                    }
                    
                    boolean success = plugin.getAuctionManager().createAuction(player, item, startingPrice, durationHours) != null;
                    return success;
                } catch (NumberFormatException e) {
                    plugin.getMessageManager().sendMessage(player, "market.auction.create.invalid_params");
                    return false;
                }
            case "bid":
                if (args.length < 3) {
                    plugin.getMessageManager().sendMessage(player, "market.auction.bid.usage");
                    return false;
                }
                try {
                    UUID auctionId = UUID.fromString(args[1]);
                    double bidAmount = Double.parseDouble(args[2]);
                    boolean bidSuccess = plugin.getAuctionManager().placeBid(player, auctionId, bidAmount);
                    return bidSuccess;
                } catch (IllegalArgumentException e) {
                    plugin.getMessageManager().sendMessage(player, "market.auction.bid.invalid_params");
                    return false;
                }
            default:
                plugin.getMessageManager().sendMessage(player, "market.auction.unknown_command");
                return false;
        }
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
            // Suggest subcommand-specific completions
            String subCommand = args[0].toLowerCase();
            
            switch (subCommand) {
                case "land":
                    completions.add("create");
                    completions.add("upgrade");
                    break;
                case "auction":
                    completions.add("create");
                    completions.add("bid");
                    break;
            }
        }
        
        return completions;
    }
}
