package com.aerevox.economy.market;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AuctionManager {

    private final AerevoxEconomy plugin;
    private final Map<UUID, Auction> auctions;
    private final Map<UUID, List<UUID>> playerAuctions; // Player UUID -> List of their auction UUIDs
    private final Map<UUID, Map<UUID, Double>> playerBids; // Auction UUID -> Map of Player UUID -> Bid amount
    
    public AuctionManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.auctions = new HashMap<>();
        this.playerAuctions = new HashMap<>();
        this.playerBids = new HashMap<>();
        
        // Load auctions from data file
        loadAuctions();
    }
    
    /**
     * Load auctions from the data file
     */
    private void loadAuctions() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        if (dataConfig.contains("auctions")) {
            ConfigurationSection auctionsSection = dataConfig.getConfigurationSection("auctions");
            
            for (String auctionId : auctionsSection.getKeys(false)) {
                ConfigurationSection auctionSection = auctionsSection.getConfigurationSection(auctionId);
                
                UUID sellerId = UUID.fromString(auctionSection.getString("seller_id"));
                String itemBase64 = auctionSection.getString("item");
                double startingPrice = auctionSection.getDouble("starting_price");
                double currentPrice = auctionSection.getDouble("current_price");
                UUID highestBidderId = auctionSection.contains("highest_bidder_id") ? 
                        UUID.fromString(auctionSection.getString("highest_bidder_id")) : null;
                long endTime = auctionSection.getLong("end_time");
                boolean special = auctionSection.getBoolean("special", false);
                
                // Deserialize item from Base64
                ItemStack item = MarketManager.ItemSerializer.fromBase64(itemBase64);
                if (item != null) {
                    Auction auction = new Auction(
                            UUID.fromString(auctionId),
                            sellerId,
                            item,
                            startingPrice,
                            currentPrice,
                            highestBidderId,
                            endTime,
                            special
                    );
                    
                    // Add to auctions map
                    auctions.put(auction.getId(), auction);
                    
                    // Add to player auctions map
                    if (!playerAuctions.containsKey(sellerId)) {
                        playerAuctions.put(sellerId, new ArrayList<>());
                    }
                    playerAuctions.get(sellerId).add(auction.getId());
                    
                    // Load bids for this auction
                    if (auctionSection.contains("bids")) {
                        ConfigurationSection bidsSection = auctionSection.getConfigurationSection("bids");
                        Map<UUID, Double> bids = new HashMap<>();
                        
                        for (String bidderIdString : bidsSection.getKeys(false)) {
                            UUID bidderId = UUID.fromString(bidderIdString);
                            double bidAmount = bidsSection.getDouble(bidderIdString);
                            bids.put(bidderId, bidAmount);
                        }
                        
                        playerBids.put(auction.getId(), bids);
                    }
                }
            }
        }
    }
    
    /**
     * Save auctions to the data file
     */
    public void saveAuctions() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        // Clear existing auctions
        dataConfig.set("auctions", null);
        
        // Save all auctions
        for (Auction auction : auctions.values()) {
            String auctionId = auction.getId().toString();
            
            dataConfig.set("auctions." + auctionId + ".seller_id", auction.getSellerId().toString());
            dataConfig.set("auctions." + auctionId + ".item", MarketManager.ItemSerializer.toBase64(auction.getItem()));
            dataConfig.set("auctions." + auctionId + ".starting_price", auction.getStartingPrice());
            dataConfig.set("auctions." + auctionId + ".current_price", auction.getCurrentPrice());
            if (auction.getHighestBidderId() != null) {
                dataConfig.set("auctions." + auctionId + ".highest_bidder_id", auction.getHighestBidderId().toString());
            }
            dataConfig.set("auctions." + auctionId + ".end_time", auction.getEndTime());
            dataConfig.set("auctions." + auctionId + ".special", auction.isSpecial());
            
            // Save bids for this auction
            if (playerBids.containsKey(auction.getId())) {
                for (Map.Entry<UUID, Double> bidEntry : playerBids.get(auction.getId()).entrySet()) {
                    dataConfig.set("auctions." + auctionId + ".bids." + bidEntry.getKey().toString(), bidEntry.getValue());
                }
            }
        }
        
        plugin.getConfigManager().saveDataConfig();
    }
    
    /**
     * Save all auction data
     */
    public void saveAllData() {
        saveAuctions();
    }
    
    /**
     * Start the auction cleanup task
     */
    public void startAuctionCleanupTask() {
        // Run task every minute (20 ticks * 60 seconds = 1200 ticks)
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::processEndedAuctions, 1200, 1200);
    }
    
    /**
     * Process auctions that have ended
     */
    private void processEndedAuctions() {
        long currentTime = System.currentTimeMillis();
        List<Auction> endedAuctions = new ArrayList<>();
        
        // Find ended auctions
        for (Auction auction : auctions.values()) {
            if (auction.getEndTime() <= currentTime) {
                endedAuctions.add(auction);
            }
        }
        
        // Process each ended auction
        for (Auction auction : endedAuctions) {
            finalizeAuction(auction);
        }
    }
    
    /**
     * Finalize an auction that has ended
     * @param auction Auction to finalize
     */
    private void finalizeAuction(Auction auction) {
        // Check if there was a highest bidder
        if (auction.getHighestBidderId() != null) {
            // Auction was won
            Player winner = plugin.getServer().getPlayer(auction.getHighestBidderId());
            Player seller = plugin.getServer().getPlayer(auction.getSellerId());
            
            // Calculate transaction tax
            double tax = plugin.getEconomyManager().calculateTransactionTax(auction.getCurrentPrice());
            double sellerReceives = auction.getCurrentPrice() - tax;
            
            // Pay the seller
            plugin.getCurrencyManager().addPrimaryCurrency(auction.getSellerId(), sellerReceives);
            
            // Give item to winner if online, otherwise store it for later
            if (winner != null && winner.isOnline()) {
                Map<Integer, ItemStack> leftover = winner.getInventory().addItem(auction.getItem());
                if (!leftover.isEmpty()) {
                    // Not enough inventory space, store item for later
                    storeItemForPlayer(auction.getHighestBidderId(), auction.getItem());
                    
                    // Notify winner
                    Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                    placeholders.put("item", auction.getItem().getType().name());
                    plugin.getMessageManager().sendMessage(winner, "&aVous avez remportu00e9 l'enchu00e8re pour &f" + 
                            auction.getItem().getType().name() + "&a, mais votre inventaire est plein. L'item a u00e9tu00e9 stocku00e9.");
                }
                else {
                    // Notify winner
                    Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                    placeholders.put("item", auction.getItem().getType().name());
                    placeholders.put("price", plugin.getCurrencyManager().formatCurrency(auction.getCurrentPrice()));
                    placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
                    plugin.getMessageManager().sendMessage(winner, "market.auction.won", placeholders);
                }
            }
            else {
                // Winner is offline, store item for later
                storeItemForPlayer(auction.getHighestBidderId(), auction.getItem());
            }
            
            // Notify seller if online
            if (seller != null && seller.isOnline()) {
                Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                placeholders.put("item", auction.getItem().getType().name());
                placeholders.put("price", plugin.getCurrencyManager().formatCurrency(sellerReceives));
                placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
                plugin.getMessageManager().sendMessage(seller, "market.auction.ended", placeholders);
            }
            
            // Refund all other bidders
            if (playerBids.containsKey(auction.getId())) {
                for (Map.Entry<UUID, Double> bidEntry : playerBids.get(auction.getId()).entrySet()) {
                    if (!bidEntry.getKey().equals(auction.getHighestBidderId())) {
                        // Refund this bidder
                        plugin.getCurrencyManager().addPrimaryCurrency(bidEntry.getKey(), bidEntry.getValue());
                        
                        // Notify bidder if online
                        Player bidder = plugin.getServer().getPlayer(bidEntry.getKey());
                        if (bidder != null && bidder.isOnline()) {
                            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                            placeholders.put("amount", plugin.getCurrencyManager().formatCurrency(bidEntry.getValue()));
                            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
                            plugin.getMessageManager().sendMessage(bidder, "&aVotre enchu00e8re de &f" + 
                                    plugin.getCurrencyManager().formatCurrency(bidEntry.getValue()) + " " + 
                                    plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1") + 
                                    " &apour &f" + auction.getItem().getType().name() + " &avous a u00e9tu00e9 rembouru00e9e.");
                        }
                    }
                }
            }
        }
        else {
            // No bids, return item to seller
            Player seller = plugin.getServer().getPlayer(auction.getSellerId());
            
            if (seller != null && seller.isOnline()) {
                Map<Integer, ItemStack> leftover = seller.getInventory().addItem(auction.getItem());
                if (!leftover.isEmpty()) {
                    // Not enough inventory space, store item for later
                    storeItemForPlayer(auction.getSellerId(), auction.getItem());
                    
                    // Notify seller
                    plugin.getMessageManager().sendMessage(seller, "&aVotre enchu00e8re pour &f" + 
                            auction.getItem().getType().name() + "&a n'a pas reu00e7u d'offres et a expiru00e9. L'item a u00e9tu00e9 stocku00e9.");
                }
                else {
                    // Notify seller
                    plugin.getMessageManager().sendMessage(seller, "&aVotre enchu00e8re pour &f" + 
                            auction.getItem().getType().name() + "&a n'a pas reu00e7u d'offres et a expiru00e9. L'item vous a u00e9tu00e9 rendu.");
                }
            }
            else {
                // Seller is offline, store item for later
                storeItemForPlayer(auction.getSellerId(), auction.getItem());
            }
        }
        
        // Send Discord notification about auction result
        if (plugin.getDiscordManager().isEnabled()) {
            String itemName = auction.getItem().getType().name();
            String itemDisplayName = auction.getItem().hasItemMeta() && auction.getItem().getItemMeta().hasDisplayName() ? 
                    auction.getItem().getItemMeta().getDisplayName() : itemName;
            
            StringBuilder discordMessage = new StringBuilder();
            
            if (auction.getHighestBidderId() != null) {
                // Auction was won
                String winnerName = plugin.getServer().getOfflinePlayer(auction.getHighestBidderId()).getName();
                String sellerName = plugin.getServer().getOfflinePlayer(auction.getSellerId()).getName();
                
                discordMessage.append("**Enchère terminée!** \n")
                        .append("Item: ").append(itemDisplayName).append("\n")
                        .append("Prix final: ").append(plugin.getCurrencyManager().formatCurrency(auction.getCurrentPrice()))
                        .append(" ").append(plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡")).append("\n")
                        .append("Gagnant: ").append(winnerName).append("\n")
                        .append("Vendeur: ").append(sellerName);
            } else {
                // No bids
                String sellerName = plugin.getServer().getOfflinePlayer(auction.getSellerId()).getName();
                
                discordMessage.append("**Enchère expirée sans offre!** \n")
                        .append("Item: ").append(itemDisplayName).append("\n")
                        .append("Prix de départ: ").append(plugin.getCurrencyManager().formatCurrency(auction.getStartingPrice()))
                        .append(" ").append(plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡")).append("\n")
                        .append("Vendeur: ").append(sellerName);
            }
            
            plugin.getDiscordManager().sendAuctionMessage(discordMessage.toString());
        }
        
        // Remove the auction
        removeAuction(auction);
    }

/**
 * Store an item for a player who is offline or has a full inventory
 * @param playerId UUID of the player
 * @param item Item to store
 */
private void storeItemForPlayer(UUID playerId, ItemStack item) {
    FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
    String playerIdString = playerId.toString();
    
    // Get the next available slot
    int nextSlot = 0;
    if (dataConfig.contains("stored_items." + playerIdString)) {
        ConfigurationSection playerSection = dataConfig.getConfigurationSection("stored_items." + playerIdString);
        for (String key : playerSection.getKeys(false)) {
            int slot = Integer.parseInt(key);
            if (slot >= nextSlot) {
                nextSlot = slot + 1;
            }
        }
    }
    
    // Store the item
    dataConfig.set("stored_items." + playerIdString + "." + nextSlot, MarketManager.ItemSerializer.toBase64(item));
    plugin.getConfigManager().saveDataConfig();
}

/**
 * Remove an auction
 * @param auction Auction to remove
 */
private void removeAuction(Auction auction) {
    auctions.remove(auction.getId());
    
    if (playerAuctions.containsKey(auction.getSellerId())) {
        playerAuctions.get(auction.getSellerId()).remove(auction.getId());
    }
    
    playerBids.remove(auction.getId());
}

/**
 * Create a new auction
 * @param seller Player creating the auction
 * @param item Item to auction
 * @param startingPrice Starting price of the auction
 * @param durationHours Duration of the auction in hours
 * @return The created auction, or null if the auction could not be created
 */
public Auction createAuction(Player seller, ItemStack item, double startingPrice, int durationHours) {
    // Check if price is valid
    if (startingPrice <= 0) {
        return null;
    }
    
    // Calculate and charge listing fee
    double listingFee = plugin.getEconomyManager().calculateTransactionTax(startingPrice) / 2; // Half of normal transaction tax
    if (!plugin.getCurrencyManager().removePrimaryCurrency(seller, listingFee)) {
        // Not enough money to pay listing fee
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes"));
        placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(listingFee - plugin.getCurrencyManager().getBalance(seller).getPrimaryBalance()));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
        plugin.getMessageManager().sendMessage(seller, "currency.not_enough", placeholders);
        return null;
    }
    
    // Get auction duration limits from config
    int minDuration = plugin.getConfigManager().getConfig().getInt("market.auction_duration.min", 12);
    int maxDuration = plugin.getConfigManager().getConfig().getInt("market.auction_duration.max", 48);
    
    // Ensure duration is within limits
    durationHours = Math.max(minDuration, Math.min(durationHours, maxDuration));
    
    // Calculate end time
    long endTime = System.currentTimeMillis() + (durationHours * 60 * 60 * 1000); // Convert hours to milliseconds
    
    // Create the auction
    Auction auction = new Auction(
            UUID.randomUUID(),
            seller.getUniqueId(),
            item.clone(), // Clone to avoid modifying original
            startingPrice,
            startingPrice, // Current price starts at starting price
            null, // No highest bidder yet
            endTime,
            false // Not a special auction
    );
    
    // Add to auctions map
    auctions.put(auction.getId(), auction);
    
    // Add to player auctions map
    if (!playerAuctions.containsKey(seller.getUniqueId())) {
        playerAuctions.put(seller.getUniqueId(), new ArrayList<>());
    }
    playerAuctions.get(seller.getUniqueId()).add(auction.getId());
    
    // Initialize bids map
    playerBids.put(auction.getId(), new HashMap<>());
    
    // Remove item from player's inventory
    seller.getInventory().removeItem(item);
    
    // Notify seller
    Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
    placeholders.put("item", item.getType().name());
    placeholders.put("price", plugin.getCurrencyManager().formatCurrency(startingPrice));
    placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
    plugin.getMessageManager().sendMessage(seller, "market.auction.created", placeholders);
    
    // Notify about listing fee
    placeholders = plugin.getMessageManager().createPlaceholderMap();
    placeholders.put("fee", plugin.getCurrencyManager().formatCurrency(listingFee));
    placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
    plugin.getMessageManager().sendMessage(seller, "market.listing_fee", placeholders);
    
    return auction;
}

/**
 * Create a special auction for events
 * @param item Item to auction
 * @param startingPrice Starting price of the auction
 * @param durationHours Duration of the auction in hours
 * @return The created auction
 */
public Auction createSpecialAuction(ItemStack item, double startingPrice, int durationHours) {
    // Calculate end time
    long endTime = System.currentTimeMillis() + (durationHours * 60 * 60 * 1000); // Convert hours to milliseconds
    
    // Create the auction with server as seller
    Auction auction = new Auction(
            UUID.randomUUID(),
            UUID.fromString("00000000-0000-0000-0000-000000000000"), // Server UUID
            item.clone(), // Clone to avoid modifying original
            startingPrice,
            startingPrice, // Current price starts at starting price
            null, // No highest bidder yet
            endTime,
            true // This is a special auction
    );
    
    // Add to auctions map
    auctions.put(auction.getId(), auction);
    
    // Initialize bids map
    playerBids.put(auction.getId(), new HashMap<>());
    
    // Announce special auction to all players
    Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
    placeholders.put("item", item.getType().name());
    String announcement = plugin.getMessageManager().getMessage("market.auction.special_header") + "\n" +
            plugin.getMessageManager().getMessage("market.auction.special_announcement", placeholders);
    
    plugin.getServer().broadcastMessage(announcement);
    
    return auction;
}

/**
 * Place a bid on an auction
 * @param bidder Player placing the bid
 * @param auctionId ID of the auction to bid on
 * @param bidAmount Amount to bid
 * @return true if bid was successful, false otherwise
 */
public boolean placeBid(Player bidder, UUID auctionId, double bidAmount) {
    // Find the auction
    Auction auction = auctions.get(auctionId);
    if (auction == null) {
        // Auction not found
        plugin.getMessageManager().sendMessage(bidder, "market.auction.not_found");
        return false;
    }
    
    // Check if auction has ended
    if (auction.getEndTime() <= System.currentTimeMillis()) {
        // Auction has ended
        plugin.getMessageManager().sendMessage(bidder, "market.auction.not_found");
        return false;
    }
    
    // Check if bidder is the seller
    if (auction.getSellerId().equals(bidder.getUniqueId())) {
        // Bidder is the seller
        plugin.getMessageManager().sendMessage(bidder, "&cVous ne pouvez pas enchérir sur votre propre article!");
        return false;
    }
    
    // Check if bid is high enough
    if (bidAmount <= auction.getCurrentPrice()) {
        // Bid is too low
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("current_price", plugin.getCurrencyManager().formatCurrency(auction.getCurrentPrice()));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
        plugin.getMessageManager().sendMessage(bidder, "&cVotre enchère doit être supérieure à " + 
                plugin.getCurrencyManager().formatCurrency(auction.getCurrentPrice()) + " " + 
                plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
        return false;
    }
    
    // Check if bidder has enough money
    if (!plugin.getCurrencyManager().removePrimaryCurrency(bidder, bidAmount)) {
        // Not enough money
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes"));
        placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(bidAmount - plugin.getCurrencyManager().getBalance(bidder).getPrimaryBalance()));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
        plugin.getMessageManager().sendMessage(bidder, "currency.not_enough", placeholders);
        return false;
    }
    
    // Refund previous highest bidder if there was one
    if (auction.getHighestBidderId() != null) {
        UUID previousBidderId = auction.getHighestBidderId();
        double previousBidAmount = playerBids.get(auctionId).get(previousBidderId);
        
        plugin.getCurrencyManager().addPrimaryCurrency(previousBidderId, previousBidAmount);
        
        // Notify previous highest bidder if online
        Player previousBidder = plugin.getServer().getPlayer(previousBidderId);
        if (previousBidder != null && previousBidder.isOnline()) {
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("item", auction.getItem().getType().name());
            placeholders.put("amount", plugin.getCurrencyManager().formatCurrency(bidAmount));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
            plugin.getMessageManager().sendMessage(previousBidder, "market.auction.outbid", placeholders);
        }
    }
    
    // Update auction with new highest bidder
    auction.setCurrentPrice(bidAmount);
    auction.setHighestBidderId(bidder.getUniqueId());
    
    // Update bids map
    playerBids.get(auctionId).put(bidder.getUniqueId(), bidAmount);
    
    // Notify bidder
    Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
    placeholders.put("amount", plugin.getCurrencyManager().formatCurrency(bidAmount));
    placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
    placeholders.put("item", auction.getItem().getType().name());
    plugin.getMessageManager().sendMessage(bidder, "market.auction.bid_placed", placeholders);
    
    return true;
}

/**
 * Get an auction by ID
 * @param auctionId ID of the auction to get
 * @return The auction, or null if not found
 */
public Auction getAuction(UUID auctionId) {
    return auctions.get(auctionId);
}

/**
 * Get all auctions created by a player
 * @param playerId UUID of the player
 * @return List of player's auctions
 */
public List<Auction> getPlayerAuctions(UUID playerId) {
    List<Auction> result = new ArrayList<>();
    
    if (playerAuctions.containsKey(playerId)) {
        for (UUID auctionId : playerAuctions.get(playerId)) {
            Auction auction = auctions.get(auctionId);
            if (auction != null) {
                result.add(auction);
            }
        }
    }
    
    return result;
}

/**
 * Get all active auctions
 * @return List of all active auctions
 */
public List<Auction> getAllAuctions() {
    List<Auction> result = new ArrayList<>();
    
    for (Auction auction : auctions.values()) {
        if (auction.getEndTime() > System.currentTimeMillis()) {
            result.add(auction);
        }
    }
    
    return result;
}

/**
 * Get all active auctions where the player has placed a bid.
 * @param playerId UUID of the player
 * @return List of auctions the player has bid on
 */
public List<Auction> getAuctionsWithPlayerBids(UUID playerId) {
    List<Auction> result = new ArrayList<>();
    for (Auction auction : auctions.values()) { // Iterate through all known auctions
        if (auction.getEndTime() <= System.currentTimeMillis()) { // Skip ended auctions
            continue;
        }
        Map<UUID, Double> bidsOnThisAuction = playerBids.get(auction.getId());
        if (bidsOnThisAuction != null && bidsOnThisAuction.containsKey(playerId)) {
            result.add(auction);
        }
    }
    // Consider sorting auctions, perhaps by time remaining or item name.
    return result;
}

/**
 * Auction class
 */
public static class Auction {
    private final UUID id;
    private final UUID sellerId;
    private final ItemStack item;
    private final double startingPrice;
    private double currentPrice;
    private UUID highestBidderId;
    private final long endTime;
    private final boolean special;
    
    public Auction(UUID id, UUID sellerId, ItemStack item, double startingPrice, double currentPrice, 
                  UUID highestBidderId, long endTime, boolean special) {
        this.id = id;
        this.sellerId = sellerId;
        this.item = item;
        this.startingPrice = startingPrice;
        this.currentPrice = currentPrice;
        this.highestBidderId = highestBidderId;
        this.endTime = endTime;
        this.special = special;
    }
    
    public UUID getId() {
        return id;
    }
    
    public UUID getSellerId() {
        return sellerId;
    }
    
    public ItemStack getItem() {
        return item;
    }
    
    public double getStartingPrice() {
        return startingPrice;
    }
    
    public double getCurrentPrice() {
        return currentPrice;
    }
    
    public void setCurrentPrice(double currentPrice) {
        this.currentPrice = currentPrice;
    }
    
    public UUID getHighestBidderId() {
        return highestBidderId;
    }
    
    public void setHighestBidderId(UUID highestBidderId) {
        this.highestBidderId = highestBidderId;
    }
    
    public long getEndTime() {
        return endTime;
    }
    
    public boolean isSpecial() {
        return special;
    }
    
    public long getTimeLeft() {
        return Math.max(0, endTime - System.currentTimeMillis());
    }
    
    public String getFormattedTimeLeft() {
        long timeLeft = getTimeLeft();
        long hours = timeLeft / (60 * 60 * 1000);
        long minutes = (timeLeft % (60 * 60 * 1000)) / (60 * 1000);
        
        return hours + "h " + minutes + "m";
    }
}
}