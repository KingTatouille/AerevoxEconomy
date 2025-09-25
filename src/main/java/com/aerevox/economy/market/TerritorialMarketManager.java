package com.aerevox.economy.market;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages territorial markets where players can set up shops in their claimed territories
 */
public class TerritorialMarketManager {

    private final AerevoxEconomy plugin;
    private final Map<UUID, TerritorialMarket> territorialMarkets;
    private final Map<Integer, TerritorialMarketLevel> marketLevels;
    
    public TerritorialMarketManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.territorialMarkets = new HashMap<>();
        this.marketLevels = new HashMap<>();
        
        loadMarketLevels();
        loadMarkets();
    }
    
    /**
     * Load market levels from config
     */
    private void loadMarketLevels() {
        FileConfiguration config = plugin.getConfigManager().getConfig();
        ConfigurationSection levelsSection = config.getConfigurationSection("market.territorial.levels");
        
        if (levelsSection != null) {
            for (String key : levelsSection.getKeys(false)) {
                try {
                    int level = Integer.parseInt(key);
                    ConfigurationSection levelSection = levelsSection.getConfigurationSection(key);
                    
                    if (levelSection != null) {
                        int maxSlots = levelSection.getInt("max_slots", 9);
                        double upgradeCost = levelSection.getDouble("upgrade_cost", 0);
                        double taxRate = levelSection.getDouble("tax_rate", 0.05);
                        
                        TerritorialMarketLevel marketLevel = new TerritorialMarketLevel(level, maxSlots, upgradeCost, taxRate);
                        marketLevels.put(level, marketLevel);
                    }
                } catch (NumberFormatException e) {
                    plugin.getLogger().warning("Invalid market level in config: " + key);
                }
            }
        }
        
        // Ensure at least level 1 exists
        if (!marketLevels.containsKey(1)) {
            marketLevels.put(1, new TerritorialMarketLevel(1, 9, 0, 0.05));
        }
    }
    
    /**
     * Load markets from data file
     */
    private void loadMarkets() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        ConfigurationSection marketsSection = dataConfig.getConfigurationSection("territorial_markets");
        
        if (marketsSection != null) {
            for (String key : marketsSection.getKeys(false)) {
                try {
                    UUID territoryId = UUID.fromString(key);
                    ConfigurationSection marketSection = marketsSection.getConfigurationSection(key);
                    
                    if (marketSection != null) {
                        UUID ownerId = UUID.fromString(marketSection.getString("owner", ""));
                        int level = marketSection.getInt("level", 1);
                        String name = marketSection.getString("name", "Market");
                        
                        // Create market
                        TerritorialMarket market = new TerritorialMarket(territoryId, ownerId, level, name);
                        
                        // Load listings
                        ConfigurationSection listingsSection = marketSection.getConfigurationSection("listings");
                        if (listingsSection != null) {
                            for (String listingKey : listingsSection.getKeys(false)) {
                                ConfigurationSection listingSection = listingsSection.getConfigurationSection(listingKey);
                                
                                if (listingSection != null) {
                                    int slot = Integer.parseInt(listingKey);
                                    UUID sellerId = UUID.fromString(listingSection.getString("seller", ""));
                                    double price = listingSection.getDouble("price", 0);
                                    String itemBase64 = listingSection.getString("item", "");
                                    
                                    ItemStack item = MarketManager.ItemSerializer.fromBase64(itemBase64);
                                    if (item != null) {
                                        market.addListing(slot, sellerId, item, price);
                                    }
                                }
                            }
                        }
                        
                        territorialMarkets.put(territoryId, market);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Error loading territorial market: " + key);
                    e.printStackTrace();
                }
            }
        }
    }
    
    /**
     * Save markets to data file
     */
    private void saveMarkets() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        // Clear existing data
        dataConfig.set("territorial_markets", null);
        
        // Save markets
        for (Map.Entry<UUID, TerritorialMarket> entry : territorialMarkets.entrySet()) {
            UUID territoryId = entry.getKey();
            TerritorialMarket market = entry.getValue();
            
            String path = "territorial_markets." + territoryId;
            dataConfig.set(path + ".owner", market.getOwnerId().toString());
            dataConfig.set(path + ".level", market.getLevel());
            dataConfig.set(path + ".name", market.getName());
            
            // Save listings
            for (Map.Entry<Integer, TerritorialListing> listingEntry : market.getListings().entrySet()) {
                int slot = listingEntry.getKey();
                TerritorialListing listing = listingEntry.getValue();
                
                String listingPath = path + ".listings." + slot;
                dataConfig.set(listingPath + ".seller", listing.getSellerId().toString());
                dataConfig.set(listingPath + ".price", listing.getPrice());
                dataConfig.set(listingPath + ".item", MarketManager.ItemSerializer.toBase64(listing.getItem()));
            }
        }
        
        plugin.getConfigManager().saveDataConfig();
    }
    
    /**
     * Save all territorial market data
     * Public method called during plugin shutdown
     */
    public void saveAllData() {
        saveMarkets();
    }
    
    /**
     * Create a new territorial market
     * @param player Player creating the market
     * @param territoryId ID of the territory
     * @param name Name of the market
     * @return true if market was created, false otherwise
     */
    public boolean createMarket(Player player, UUID territoryId, String name) {
        // Check if market already exists
        if (territorialMarkets.containsKey(territoryId)) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.already_exists");
            return false;
        }
        
        // TODO: Check if player owns the territory (would require integration with a land claim plugin)
        
        // Create market
        TerritorialMarket market = new TerritorialMarket(territoryId, player.getUniqueId(), 1, name);
        territorialMarkets.put(territoryId, market);
        
        // Notify player
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("name", name);
        plugin.getMessageManager().sendMessage(player, "market.territorial.created", placeholders);
        
        saveMarkets();
        return true;
    }
    
    /**
     * Upgrade a territorial market
     * @param player Player upgrading the market
     * @param territoryId ID of the territory
     * @return true if market was upgraded, false otherwise
     */
    public boolean upgradeMarket(Player player, UUID territoryId) {
        // Check if market exists
        TerritorialMarket market = territorialMarkets.get(territoryId);
        if (market == null) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.not_found");
            return false;
        }
        
        // Check if player owns the market
        if (!market.getOwnerId().equals(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.not_owner");
            return false;
        }
        
        // Check if market can be upgraded
        int currentLevel = market.getLevel();
        int nextLevel = currentLevel + 1;
        
        if (!marketLevels.containsKey(nextLevel)) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.max_level");
            return false;
        }
        
        // Get upgrade cost
        TerritorialMarketLevel nextLevelInfo = marketLevels.get(nextLevel);
        double upgradeCost = nextLevelInfo.getUpgradeCost();
        
        // Check if player has enough money
        if (!plugin.getCurrencyManager().removePrimaryCurrency(player, upgradeCost)) {
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes"));
            placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(upgradeCost - plugin.getCurrencyManager().getBalance(player).getPrimaryBalance()));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
            plugin.getMessageManager().sendMessage(player, "currency.not_enough", placeholders);
            return false;
        }
        
        // Upgrade market
        market.setLevel(nextLevel);
        
        // Notify player
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("level", String.valueOf(nextLevel));
        placeholders.put("slots", String.valueOf(nextLevelInfo.getMaxSlots()));
        plugin.getMessageManager().sendMessage(player, "market.territorial.upgraded", placeholders);
        
        saveMarkets();
        return true;
    }
    
    /**
     * Add a listing to a territorial market
     * @param player Player adding the listing
     * @param territoryId ID of the territory
     * @param item Item to list
     * @param price Price of the item
     * @param slot Slot to place the listing in
     * @return true if listing was added, false otherwise
     */
    public boolean addListing(Player player, UUID territoryId, ItemStack item, double price, int slot) {
        // Check if market exists
        TerritorialMarket market = territorialMarkets.get(territoryId);
        if (market == null) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.not_found");
            return false;
        }
        
        // Check if player is owner or has permission
        boolean isOwner = market.getOwnerId().equals(player.getUniqueId());
        if (!isOwner && !player.hasPermission("aerevox.economy.market.territorial.use")) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.no_permission");
            return false;
        }
        
        // Check if slot is valid
        TerritorialMarketLevel level = marketLevels.get(market.getLevel());
        if (slot < 0 || slot >= level.getMaxSlots()) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.invalid_slot");
            return false;
        }
        
        // Check if slot is already occupied
        if (market.getListings().containsKey(slot)) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.slot_occupied");
            return false;
        }
        
        // Check if price is valid
        if (price <= 0) {
            plugin.getMessageManager().sendMessage(player, "market.invalid_price");
            return false;
        }
        
        // Add listing
        market.addListing(slot, player.getUniqueId(), item, price);
        
        // Remove item from player's inventory
        player.getInventory().removeItem(item);
        
        // Notify player
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("item", item.getType().name());
        placeholders.put("price", plugin.getCurrencyManager().formatCurrency(price));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
        plugin.getMessageManager().sendMessage(player, "market.territorial.listing_added", placeholders);
        
        saveMarkets();
        return true;
    }
    
    /**
     * Remove a listing from a territorial market
     * @param player Player removing the listing
     * @param territoryId ID of the territory
     * @param slot Slot of the listing
     * @return true if listing was removed, false otherwise
     */
    public boolean removeListing(Player player, UUID territoryId, int slot) {
        // Check if market exists
        TerritorialMarket market = territorialMarkets.get(territoryId);
        if (market == null) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.not_found");
            return false;
        }
        
        // Check if listing exists
        TerritorialListing listing = market.getListings().get(slot);
        if (listing == null) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.listing_not_found");
            return false;
        }
        
        // Check if player is owner of the listing or market owner
        boolean isListingOwner = listing.getSellerId().equals(player.getUniqueId());
        boolean isMarketOwner = market.getOwnerId().equals(player.getUniqueId());
        if (!isListingOwner && !isMarketOwner && !player.hasPermission("aerevox.economy.market.territorial.admin")) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.not_listing_owner");
            return false;
        }
        
        // Remove listing
        market.removeListing(slot);
        
        // Return item to player
        player.getInventory().addItem(listing.getItem());
        
        // Notify player
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("item", listing.getItem().getType().name());
        plugin.getMessageManager().sendMessage(player, "market.territorial.listing_removed", placeholders);
        
        saveMarkets();
        return true;
    }
    
    /**
     * Buy an item from a territorial market
     * @param player Player buying the item
     * @param territoryId ID of the territory
     * @param slot Slot of the listing
     * @return true if item was bought, false otherwise
     */
    public boolean buyListing(Player player, UUID territoryId, int slot) {
        // Check if market exists
        TerritorialMarket market = territorialMarkets.get(territoryId);
        if (market == null) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.not_found");
            return false;
        }
        
        // Check if listing exists
        TerritorialListing listing = market.getListings().get(slot);
        if (listing == null) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.listing_not_found");
            return false;
        }
        
        // Check if player is not buying their own listing
        if (listing.getSellerId().equals(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "market.territorial.own_listing");
            return false;
        }
        
        // Calculate tax
        TerritorialMarketLevel level = marketLevels.get(market.getLevel());
        double taxRate = level.getTaxRate();
        double tax = listing.getPrice() * taxRate;
        double totalPrice = listing.getPrice() + tax;
        
        // Check if player has enough money
        if (!plugin.getCurrencyManager().removePrimaryCurrency(player, totalPrice)) {
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes"));
            placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(totalPrice - plugin.getCurrencyManager().getBalance(player).getPrimaryBalance()));
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
            plugin.getMessageManager().sendMessage(player, "currency.not_enough", placeholders);
            return false;
        }
        
        // Pay seller
        plugin.getCurrencyManager().addPrimaryCurrency(listing.getSellerId(), listing.getPrice());
        
        // Pay market owner (tax)
        plugin.getCurrencyManager().addPrimaryCurrency(market.getOwnerId(), tax);
        
        // Give item to buyer
        player.getInventory().addItem(listing.getItem());
        
        // Remove listing
        market.removeListing(slot);
        
        // Notify buyer
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("item", listing.getItem().getType().name());
        placeholders.put("price", plugin.getCurrencyManager().formatCurrency(totalPrice));
        placeholders.put("tax", plugin.getCurrencyManager().formatCurrency(tax));
        placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
        plugin.getMessageManager().sendMessage(player, "market.territorial.bought", placeholders);
        
        // Notify seller if online
        Player seller = plugin.getServer().getPlayer(listing.getSellerId());
        if (seller != null && seller.isOnline()) {
            placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("item", listing.getItem().getType().name());
            placeholders.put("price", plugin.getCurrencyManager().formatCurrency(listing.getPrice()));
            placeholders.put("buyer", player.getName());
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
            plugin.getMessageManager().sendMessage(seller, "market.territorial.sold", placeholders);
        }
        
        saveMarkets();
        return true;
    }
    
    /**
     * Get a territorial market by territory ID
     * @param territoryId ID of the territory
     * @return The territorial market, or null if not found
     */
    public TerritorialMarket getMarket(UUID territoryId) {
        return territorialMarkets.get(territoryId);
    }
    
    /**
     * Get all territorial markets
     * @return Map of all territorial markets
     */
    public Map<UUID, TerritorialMarket> getAllMarkets() {
        return territorialMarkets;
    }
    
    /**
     * Get a market level by level number
     * @param level Level number
     * @return The market level, or null if not found
     */
    public TerritorialMarketLevel getMarketLevel(int level) {
        return marketLevels.get(level);
    }
    
    /**
     * Territorial market level class
     */
    public static class TerritorialMarketLevel {
        private final int level;
        private final int maxSlots;
        private final double upgradeCost;
        private final double taxRate;
        
        public TerritorialMarketLevel(int level, int maxSlots, double upgradeCost, double taxRate) {
            this.level = level;
            this.maxSlots = maxSlots;
            this.upgradeCost = upgradeCost;
            this.taxRate = taxRate;
        }
        
        public int getLevel() {
            return level;
        }
        
        public int getMaxSlots() {
            return maxSlots;
        }
        
        public double getUpgradeCost() {
            return upgradeCost;
        }
        
        public double getTaxRate() {
            return taxRate;
        }
    }
    
    /**
     * Territorial market class
     */
    public static class TerritorialMarket {
        private final UUID territoryId;
        private final UUID ownerId;
        private int level;
        private String name;
        private final Map<Integer, TerritorialListing> listings;
        
        public TerritorialMarket(UUID territoryId, UUID ownerId, int level, String name) {
            this.territoryId = territoryId;
            this.ownerId = ownerId;
            this.level = level;
            this.name = name;
            this.listings = new HashMap<>();
        }
        
        public UUID getTerritoryId() {
            return territoryId;
        }
        
        public UUID getOwnerId() {
            return ownerId;
        }
        
        public int getLevel() {
            return level;
        }
        
        public void setLevel(int level) {
            this.level = level;
        }
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public Map<Integer, TerritorialListing> getListings() {
            return listings;
        }
        
        public void addListing(int slot, UUID sellerId, ItemStack item, double price) {
            listings.put(slot, new TerritorialListing(sellerId, item, price));
        }
        
        public void removeListing(int slot) {
            listings.remove(slot);
        }
    }
    
    /**
     * Territorial listing class
     */
    public static class TerritorialListing {
        private final UUID sellerId;
        private final ItemStack item;
        private final double price;
        
        public TerritorialListing(UUID sellerId, ItemStack item, double price) {
            this.sellerId = sellerId;
            this.item = item;
            this.price = price;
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
    }
}
