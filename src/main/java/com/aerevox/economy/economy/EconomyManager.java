package com.aerevox.economy.economy;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class EconomyManager {

    private final AerevoxEconomy plugin;
    private final Map<String, PriceRange> itemPrices;
    private long lastPriceAdjustment;
    
    public EconomyManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.itemPrices = new HashMap<>();
        
        // Load price data from price book
        loadPriceBook();
        
        // Load last price adjustment time
        this.lastPriceAdjustment = plugin.getConfigManager().getPriceBookConfig().getLong("last_update", System.currentTimeMillis());
    }
    
    /**
     * Load price data from the price book configuration
     */
    private void loadPriceBook() {
        FileConfiguration priceBookConfig = plugin.getConfigManager().getPriceBookConfig();
        
        if (priceBookConfig.contains("categories")) {
            ConfigurationSection categoriesSection = priceBookConfig.getConfigurationSection("categories");
            
            for (String categoryKey : categoriesSection.getKeys(false)) {
                ConfigurationSection categorySection = categoriesSection.getConfigurationSection(categoryKey);
                ConfigurationSection itemsSection = categorySection.getConfigurationSection("items");
                
                if (itemsSection != null) {
                    for (String itemKey : itemsSection.getKeys(false)) {
                        double minPrice = itemsSection.getDouble(itemKey + ".min_price", 0);
                        double maxPrice = itemsSection.getDouble(itemKey + ".max_price", 0);
                        
                        itemPrices.put(itemKey, new PriceRange(minPrice, maxPrice));
                    }
                }
            }
        }
    }
    
    /**
     * Save all economic data
     */
    public void saveAllData() {
        // Save currency data
        plugin.getCurrencyManager().savePlayerBalances();
        
        // Save price book data if needed
        plugin.getConfigManager().savePriceBookConfig();
    }
    
    /**
     * Start the scheduled task for price adjustments
     */
    public void startPriceAdjustmentTask() {
        int adjustmentFrequency = plugin.getConfigManager().getConfig().getInt("balance.price_adjustment_frequency", 7);
        
        // Run task once per day to check if price adjustment is needed
        // 24 hours * 60 minutes * 60 seconds * 20 ticks = 1728000 ticks
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            long currentTime = System.currentTimeMillis();
            long daysSinceLastAdjustment = (currentTime - lastPriceAdjustment) / (1000 * 60 * 60 * 24);
            
            if (daysSinceLastAdjustment >= adjustmentFrequency) {
                adjustPrices();
                lastPriceAdjustment = currentTime;
                
                // Save the new last update time
                plugin.getConfigManager().getPriceBookConfig().set("last_update", lastPriceAdjustment);
                plugin.getConfigManager().savePriceBookConfig();
                
                // Announce price adjustment
                String dateFormat = new SimpleDateFormat("dd/MM/yyyy").format(new Date(lastPriceAdjustment));
                plugin.getServer().broadcastMessage(
                        plugin.getMessageManager().getMessage("general.prefix") + 
                        "u00a7eLe Livre du Savoir Marchand a u00e9tu00e9 mis u00e0 jour! Nouvelle u00e9dition: " + dateFormat);
            }
        }, 1728000, 1728000); // Once per day
    }
    
    /**
     * Adjust prices based on market conditions
     */
    private void adjustPrices() {
        FileConfiguration priceBookConfig = plugin.getConfigManager().getPriceBookConfig();
        
        if (priceBookConfig.contains("categories")) {
            ConfigurationSection categoriesSection = priceBookConfig.getConfigurationSection("categories");
            
            for (String categoryKey : categoriesSection.getKeys(false)) {
                ConfigurationSection categorySection = categoriesSection.getConfigurationSection(categoryKey);
                ConfigurationSection itemsSection = categorySection.getConfigurationSection("items");
                
                if (itemsSection != null) {
                    for (String itemKey : itemsSection.getKeys(false)) {
                        // Get current price range
                        double minPrice = itemsSection.getDouble(itemKey + ".min_price", 0);
                        double maxPrice = itemsSection.getDouble(itemKey + ".max_price", 0);
                        
                        // Apply random adjustment between -5% and +5%
                        double adjustment = (Math.random() * 0.1) - 0.05; // -5% to +5%
                        
                        // Apply adjustment
                        double newMinPrice = minPrice * (1 + adjustment);
                        double newMaxPrice = maxPrice * (1 + adjustment);
                        
                        // Update price book
                        itemsSection.set(itemKey + ".min_price", newMinPrice);
                        itemsSection.set(itemKey + ".max_price", newMaxPrice);
                        
                        // Update local cache
                        itemPrices.put(itemKey, new PriceRange(newMinPrice, newMaxPrice));
                    }
                }
            }
        }
    }
    
    /**
     * Get the recommended price range for an item
     * @param material Material to get price for
     * @return Price range for the item, or null if not found
     */
    public PriceRange getItemPriceRange(Material material) {
        return itemPrices.get(material.name());
    }
    
    /**
     * Get the recommended price range for an item
     * @param itemKey Item key to get price for
     * @return Price range for the item, or null if not found
     */
    public PriceRange getItemPriceRange(String itemKey) {
        return itemPrices.get(itemKey);
    }
    
    /**
     * Get the recommended price for an item
     * @param material Material to get price for
     * @return Average of min and max price, or 0 if not found
     */
    public double getRecommendedPrice(Material material) {
        PriceRange range = getItemPriceRange(material);
        if (range != null) {
            return (range.getMinPrice() + range.getMaxPrice()) / 2;
        }
        return 0;
    }
    
    /**
     * Get the recommended price for an item
     * @param itemStack ItemStack to get price for
     * @return Recommended price for the item stack (price per item * quantity)
     */
    public double getRecommendedPrice(ItemStack itemStack) {
        double pricePerItem = getRecommendedPrice(itemStack.getType());
        return pricePerItem * itemStack.getAmount();
    }
    
    /**
     * Check if a price is within the recommended range for an item
     * @param material Material to check
     * @param price Price to check
     * @return Percentage deviation from the recommended range, or 0 if within range
     */
    public double getPriceDeviation(Material material, double price) {
        PriceRange range = getItemPriceRange(material);
        if (range != null) {
            if (price < range.getMinPrice()) {
                // Calculate percentage below min price
                return ((range.getMinPrice() - price) / range.getMinPrice()) * 100;
            } else if (price > range.getMaxPrice()) {
                // Calculate percentage above max price
                return ((price - range.getMaxPrice()) / range.getMaxPrice()) * 100;
            }
        }
        return 0; // Within range or item not found
    }
    
    /**
     * Calculate transaction tax based on transaction value
     * @param value Transaction value
     * @return Tax amount
     */
    public double calculateTransactionTax(double value) {
        double minTax = plugin.getConfigManager().getConfig().getDouble("market.transaction_tax.min", 1) / 100.0;
        double maxTax = plugin.getConfigManager().getConfig().getDouble("market.transaction_tax.max", 5) / 100.0;
        
        // Higher value transactions have higher tax rates
        // Scale between min and max based on value
        // Use logarithmic scaling to make it fair
        double taxRate;
        if (value <= 10000) {
            taxRate = minTax;
        } else if (value >= 1000000) {
            taxRate = maxTax;
        } else {
            // Logarithmic scaling between 10,000 and 1,000,000
            double logScale = (Math.log10(value) - Math.log10(10000)) / (Math.log10(1000000) - Math.log10(10000));
            taxRate = minTax + (logScale * (maxTax - minTax));
        }
        
        return value * taxRate;
    }
    
    /**
     * Class to store a price range for an item
     */
    public static class PriceRange {
        private final double minPrice;
        private final double maxPrice;
        
        public PriceRange(double minPrice, double maxPrice) {
            this.minPrice = minPrice;
            this.maxPrice = maxPrice;
        }
        
        public double getMinPrice() {
            return minPrice;
        }
        
        public double getMaxPrice() {
            return maxPrice;
        }
        
        public boolean isInRange(double price) {
            return price >= minPrice && price <= maxPrice;
        }
    }
}
