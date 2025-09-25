package com.aerevox.economy.market;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MarketManager {

    private final AerevoxEconomy plugin;
    private final Map<UUID, List<MarketListing>> playerListings;
    private final List<MarketListing> globalListings;
    
    public MarketManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.playerListings = new HashMap<>();
        this.globalListings = new ArrayList<>();
        
        // Load market listings from data file
        loadMarketListings();
    }
    
    /**
     * Load market listings from the data file
     */
    private void loadMarketListings() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        if (dataConfig.contains("market.listings")) {
            ConfigurationSection listingsSection = dataConfig.getConfigurationSection("market.listings");
            
            for (String listingId : listingsSection.getKeys(false)) {
                ConfigurationSection listingSection = listingsSection.getConfigurationSection(listingId);
                
                UUID sellerId = UUID.fromString(listingSection.getString("seller_id"));
                String itemBase64 = listingSection.getString("item");
                double price = listingSection.getDouble("price");
                long creationTime = listingSection.getLong("creation_time");
                boolean boosted = listingSection.getBoolean("boosted", false);
                long boostEndTime = listingSection.getLong("boost_end_time", 0);
                
                // Deserialize item from Base64
                ItemStack item = ItemSerializer.fromBase64(itemBase64);
                if (item != null) {
                    MarketListing listing = new MarketListing(
                            UUID.fromString(listingId),
                            sellerId,
                            item,
                            price,
                            creationTime
                    );
                    
                    if (boosted) {
                        listing.setBoosted(true);
                        listing.setBoostEndTime(boostEndTime);
                    }
                    
                    // Add to global listings
                    globalListings.add(listing);
                    
                    // Add to player listings
                    if (!playerListings.containsKey(sellerId)) {
                        playerListings.put(sellerId, new ArrayList<>());
                    }
                    playerListings.get(sellerId).add(listing);
                }
            }
        }
    }
    
    /**
     * Save market listings to the data file
     */
    public void saveMarketListings() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        // Clear existing listings
        dataConfig.set("market.listings", null);
        
        // Save all listings
        for (MarketListing listing : globalListings) {
            String listingId = listing.getId().toString();
            
            dataConfig.set("market.listings." + listingId + ".seller_id", listing.getSellerId().toString());
            dataConfig.set("market.listings." + listingId + ".item", ItemSerializer.toBase64(listing.getItem()));
            dataConfig.set("market.listings." + listingId + ".price", listing.getPrice());
            dataConfig.set("market.listings." + listingId + ".creation_time", listing.getCreationTime());
            dataConfig.set("market.listings." + listingId + ".boosted", listing.isBoosted());
            dataConfig.set("market.listings." + listingId + ".boost_end_time", listing.getBoostEndTime());
        }
        
        plugin.getConfigManager().saveDataConfig();
    }
    
    /**
     * Save all market data
     */
    public void saveAllData() {
        saveMarketListings();
    }
    
    /**
     * Create a new market listing
     * @param seller Player selling the item
     * @param item Item to sell
     * @param price Price of the item
     * @return The created market listing, or null if the listing could not be created
     */
    public MarketListing createListing(Player seller, ItemStack item, double price) {
        // Check if price is valid
        if (price <= 0) {
            return null;
        }
        
        // Check for price deviation from recommended price
        double deviation = plugin.getEconomyManager().getPriceDeviation(item.getType(), price / item.getAmount());
        if (deviation > 0) {
            // Notify seller of price deviation
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("percent", String.format("%.1f", deviation));
            plugin.getMessageManager().sendMessage(seller, "market.price_warning", placeholders);
        }
        
        // Calculate and charge listing fee
        double listingFee = plugin.getEconomyManager().calculateTransactionTax(price) / 2; // Half of normal transaction tax
        if (!plugin.getCurrencyManager().removePrimaryCurrency(seller, listingFee)) {
            // Not enough money to pay listing fee
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats"));
            placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(listingFee - plugin.getCurrencyManager().getBalance(seller).getPrimaryBalance()));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
            plugin.getMessageManager().sendMessage(seller, "currency.not_enough", placeholders);
            return null;
        }
        
        // Create the listing
        MarketListing listing = new MarketListing(
                UUID.randomUUID(),
                seller.getUniqueId(),
                item.clone(), // Clone to avoid modifying original
                price,
                System.currentTimeMillis()
        );
        
        // Add to global listings
        globalListings.add(listing);
        
        // Add to player listings
        if (!playerListings.containsKey(seller.getUniqueId())) {
            playerListings.put(seller.getUniqueId(), new ArrayList<>());
        }
        playerListings.get(seller.getUniqueId()).add(listing);
        
        // Remove item from player's inventory
        seller.getInventory().removeItem(item);
        
        // Notify seller
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("price", plugin.getCurrencyManager().formatCurrency(price));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
        plugin.getMessageManager().sendMessage(seller, "market.item_listed", placeholders);
        
        // Notify about listing fee
        placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("fee", plugin.getCurrencyManager().formatCurrency(listingFee));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
        plugin.getMessageManager().sendMessage(seller, "market.listing_fee", placeholders);
        
        return listing;
    }
    
    /**
     * Purchase an item from the market
     * @param buyer Player buying the item
     * @param listingId ID of the listing to purchase
     * @return true if purchase was successful, false otherwise
     */
    public boolean purchaseListing(Player buyer, UUID listingId) {
        // Find the listing
        MarketListing listing = null;
        for (MarketListing l : globalListings) {
            if (l.getId().equals(listingId)) {
                listing = l;
                break;
            }
        }
        
        if (listing == null) {
            // Listing not found
            return false;
        }
        
        // Check if buyer has enough money
        if (!plugin.getCurrencyManager().removePrimaryCurrency(buyer, listing.getPrice())) {
            // Not enough money
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats"));
            placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(listing.getPrice() - plugin.getCurrencyManager().getBalance(buyer).getPrimaryBalance()));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
            plugin.getMessageManager().sendMessage(buyer, "currency.not_enough", placeholders);
            return false;
        }
        
        // Calculate transaction tax
        double tax = plugin.getEconomyManager().calculateTransactionTax(listing.getPrice());
        double sellerReceives = listing.getPrice() - tax;
        
        // Pay the seller
        plugin.getCurrencyManager().addPrimaryCurrency(listing.getSellerId(), sellerReceives);
        
        // Give item to buyer
        Map<Integer, ItemStack> leftover = buyer.getInventory().addItem(listing.getItem());
        if (!leftover.isEmpty()) {
            // Not enough inventory space, refund money
            plugin.getCurrencyManager().addPrimaryCurrency(buyer, listing.getPrice());
            plugin.getMessageManager().sendMessage(buyer, "&cVous n'avez pas assez d'espace dans votre inventaire!");
            return false;
        }
        
        // Notify buyer
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("item", listing.getItem().getType().name());
        placeholders.put("price", plugin.getCurrencyManager().formatCurrency(listing.getPrice()));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
        plugin.getMessageManager().sendMessage(buyer, "market.item_purchased", placeholders);
        
        // Notify seller if online
        Player seller = plugin.getServer().getPlayer(listing.getSellerId());
        if (seller != null && seller.isOnline()) {
            placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("item", listing.getItem().getType().name());
            placeholders.put("price", plugin.getCurrencyManager().formatCurrency(sellerReceives));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
            plugin.getMessageManager().sendMessage(seller, "market.item_sold", placeholders);
        }
        
        // Remove the listing
        removeListing(listing);
        
        return true;
    }
    
    /**
     * Remove a listing from the market
     * @param listing Listing to remove
     */
    public void removeListing(MarketListing listing) {
        globalListings.remove(listing);
        
        if (playerListings.containsKey(listing.getSellerId())) {
            playerListings.get(listing.getSellerId()).remove(listing);
        }
    }
    
    /**
     * Cancel a listing and return the item to the seller
     * @param seller Player who created the listing
     * @param listingId ID of the listing to cancel
     * @return true if cancellation was successful, false otherwise
     */
    public boolean cancelListing(Player seller, UUID listingId) {
        // Find the listing
        MarketListing listing = null;
        if (playerListings.containsKey(seller.getUniqueId())) {
            for (MarketListing l : playerListings.get(seller.getUniqueId())) {
                if (l.getId().equals(listingId)) {
                    listing = l;
                    break;
                }
            }
        }
        
        if (listing == null) {
            // Listing not found or not owned by seller
            return false;
        }
        
        // Return item to seller
        Map<Integer, ItemStack> leftover = seller.getInventory().addItem(listing.getItem());
        if (!leftover.isEmpty()) {
            // Not enough inventory space
            plugin.getMessageManager().sendMessage(seller, "&cVous n'avez pas assez d'espace dans votre inventaire!");
            return false;
        }
        
        // Remove the listing
        removeListing(listing);
        
        // Notify seller
        plugin.getMessageManager().sendMessage(seller, "&aVotre article a u00e9tu00e9 retiru00e9 du marchu00e9 et vous a u00e9tu00e9 rendu.");
        
        return true;
    }
    
    /**
     * Boost a listing to increase its visibility
     * @param seller Player who created the listing
     * @param listingId ID of the listing to boost
     * @param hours Number of hours to boost the listing for
     * @return true if boost was successful, false otherwise
     */
    public boolean boostListing(Player seller, UUID listingId, int hours) {
        // Find the listing
        MarketListing listing = null;
        if (playerListings.containsKey(seller.getUniqueId())) {
            for (MarketListing l : playerListings.get(seller.getUniqueId())) {
                if (l.getId().equals(listingId)) {
                    listing = l;
                    break;
                }
            }
        }
        
        if (listing == null) {
            // Listing not found or not owned by seller
            return false;
        }
        
        // Calculate boost cost (1% of item price per hour)
        double boostCost = listing.getPrice() * 0.01 * hours;
        
        // Check if seller has enough money
        if (!plugin.getCurrencyManager().removePrimaryCurrency(seller, boostCost)) {
            // Not enough money
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats"));
            placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(boostCost - plugin.getCurrencyManager().getBalance(seller).getPrimaryBalance()));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
            plugin.getMessageManager().sendMessage(seller, "currency.not_enough", placeholders);
            return false;
        }
        
        // Apply boost
        listing.setBoosted(true);
        listing.setBoostEndTime(System.currentTimeMillis() + (hours * 60 * 60 * 1000)); // Convert hours to milliseconds
        
        // Notify seller
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("hours", String.valueOf(hours));
        plugin.getMessageManager().sendMessage(seller, "market.boost_applied", placeholders);
        
        // Notify about boost cost
        placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("cost", plugin.getCurrencyManager().formatCurrency(boostCost));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
        plugin.getMessageManager().sendMessage(seller, "market.boost_cost", placeholders);
        
        return true;
    }
    
    /**
     * Get all listings in the market
     * @return List of all market listings
     */
    public List<MarketListing> getAllListings() {
        return new ArrayList<>(globalListings);
    }
    
    /**
     * Get listings for a specific player
     * @param playerId UUID of the player
     * @return List of player's market listings
     */
    /**
     * Get a paginated list of all listings in the market.
     * @param page The page number (0-indexed).
     * @param pageSize The number of listings per page.
     * @return List of market listings for the specified page.
     */
    public List<MarketListing> getListings(int page, int pageSize) {
        if (page < 0 || pageSize <= 0) {
            return new ArrayList<>(); // Or throw an IllegalArgumentException
        }
        int startIndex = page * pageSize;
        if (startIndex >= globalListings.size()) {
            return new ArrayList<>(); // Page out of bounds
        }
        int endIndex = Math.min(startIndex + pageSize, globalListings.size());
        return globalListings.subList(startIndex, endIndex);
    }

    /**
     * Get the total number of global listings in the market.
     * @return The total number of listings.
     */
    public int getTotalListings() {
        return globalListings.size();
    }

    /**
     * Get a specific listing by its ID.
     * @param listingId The UUID of the listing.
     * @return The MarketListing if found, otherwise null.
     */
    public MarketListing getListing(UUID listingId) {
        for (MarketListing listing : globalListings) {
            if (listing.getId().equals(listingId)) {
                return listing;
            }
        }
        return null; // Listing not found
    }

    public List<MarketListing> getPlayerListings(UUID playerId) {
        if (playerListings.containsKey(playerId)) {
            return new ArrayList<>(playerListings.get(playerId));
        }
        return new ArrayList<>();
    }
    
    /**
     * Get listings for a specific item type
     * @param material Material to search for
     * @return List of matching market listings
     */
    public List<MarketListing> getListingsByType(Material material) {
        List<MarketListing> result = new ArrayList<>();
        
        for (MarketListing listing : globalListings) {
            if (listing.getItem().getType() == material) {
                result.add(listing);
            }
        }
        
        return result;
    }
    
    /**
     * Search for listings by name
     * @param query Search query
     * @return List of matching market listings
     */
    public List<MarketListing> searchListings(String query) {
        List<MarketListing> result = new ArrayList<>();
        String lowerQuery = query.toLowerCase();
        
        for (MarketListing listing : globalListings) {
            String itemName = listing.getItem().getType().name().toLowerCase();
            if (itemName.contains(lowerQuery)) {
                result.add(listing);
            }
        }
        
        return result;
    }
    
    /**
     * Create a market announcement
     * @param player Player creating the announcement
     * @param message Announcement message
     * @return true if announcement was created, false otherwise
     */
    public boolean createAnnouncement(Player player, String message) {
        // Calculate announcement cost (based on message length)
        double cost = 1000 + (message.length() * 10); // Base cost + 10 per character
        
        // Check if player has enough money
        if (!plugin.getCurrencyManager().removePrimaryCurrency(player, cost)) {
            // Not enough money
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats"));
            placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(cost - plugin.getCurrencyManager().getBalance(player).getPrimaryBalance()));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
            plugin.getMessageManager().sendMessage(player, "currency.not_enough", placeholders);
            return false;
        }
        
        // Broadcast announcement
        plugin.getServer().broadcastMessage(
                plugin.getMessageManager().getMessage("general.prefix") + 
                "\u00a7e[Annonce] \u00a7f" + player.getName() + "\u00a7e: \u00a7f" + message);
        
        // Notify player
        plugin.getMessageManager().sendMessage(player, "market.announcement_created");
        
        // Notify about cost
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("cost", plugin.getCurrencyManager().formatCurrency(cost));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1"));
        plugin.getMessageManager().sendMessage(player, "market.announcement_cost", placeholders);
        
        return true;
    }
    
    /**
     * Market listing class
     */
    public static class MarketListing {
        private final UUID id;
        private final UUID sellerId;
        private final ItemStack item;
        private final double price;
        private final long creationTime;
        private boolean boosted;
        private long boostEndTime;
        
        public MarketListing(UUID id, UUID sellerId, ItemStack item, double price, long creationTime) {
            this.id = id;
            this.sellerId = sellerId;
            this.item = item;
            this.price = price;
            this.creationTime = creationTime;
            this.boosted = false;
            this.boostEndTime = 0;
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
        
        public double getPrice() {
            return price;
        }
        
        public long getCreationTime() {
            return creationTime;
        }
        
        public boolean isBoosted() {
            return boosted && System.currentTimeMillis() < boostEndTime;
        }
        
        public void setBoosted(boolean boosted) {
            this.boosted = boosted;
        }
        
        public long getBoostEndTime() {
            return boostEndTime;
        }
        
        public void setBoostEndTime(long boostEndTime) {
            this.boostEndTime = boostEndTime;
        }
    }
    
    /**
     * Utility class for serializing and deserializing ItemStacks
     */
    static class ItemSerializer {
        // These methods would normally use Base64 encoding/decoding to serialize/deserialize ItemStacks
        // For simplicity, we're just using placeholder methods here
        
        public static String toBase64(ItemStack item) {
            // In a real implementation, this would serialize the ItemStack to Base64
            return item.getType().name() + "|" + item.getAmount();
        }
        
        public static ItemStack fromBase64(String base64) {
            // In a real implementation, this would deserialize the ItemStack from Base64
            try {
                String[] parts = base64.split("\\|");
                Material material = Material.valueOf(parts[0]);
                int amount = Integer.parseInt(parts[1]);
                return new ItemStack(material, amount);
            } catch (Exception e) {
                return null;
            }
        }
    }
}
