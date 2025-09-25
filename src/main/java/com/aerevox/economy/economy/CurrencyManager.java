package com.aerevox.economy.economy;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CurrencyManager {

    private final AerevoxEconomy plugin;
    private final Map<UUID, PlayerBalance> playerBalances;
    private double conversionRate;
    private final double rateFluctuation;
    
    public CurrencyManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.playerBalances = new HashMap<>();
        
        // Load conversion rate and fluctuation from config
        FileConfiguration config = plugin.getConfigManager().getConfig();
        this.conversionRate = config.getDouble("currency.primary.conversion_rate", 10000);
        this.rateFluctuation = config.getDouble("currency.primary.rate_fluctuation", 5) / 100.0;
        
        // Load player balances from data file
        loadPlayerBalances();
        
        // Start conversion rate fluctuation task
        startConversionRateFluctuationTask();
    }
    
    /**
     * Load player balances from the data file
     */
    private void loadPlayerBalances() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        if (dataConfig.contains("balances")) {
            for (String uuidString : dataConfig.getConfigurationSection("balances").getKeys(false)) {
                UUID uuid = UUID.fromString(uuidString);
                double primaryBalance = dataConfig.getDouble("balances." + uuidString + ".primary", 0);
                double premiumBalance = dataConfig.getDouble("balances." + uuidString + ".premium", 0);
                
                playerBalances.put(uuid, new PlayerBalance(primaryBalance, premiumBalance));
            }
        }
    }
    
    /**
     * Save player balances to the data file
     */
    public void savePlayerBalances() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        for (Map.Entry<UUID, PlayerBalance> entry : playerBalances.entrySet()) {
            String uuidString = entry.getKey().toString();
            PlayerBalance balance = entry.getValue();
            
            dataConfig.set("balances." + uuidString + ".primary", balance.getPrimaryBalance());
            dataConfig.set("balances." + uuidString + ".premium", balance.getPremiumBalance());
        }
        
        plugin.getConfigManager().saveDataConfig();
    }
    
    /**
     * Start the task that fluctuates the conversion rate between currencies
     */
    private void startConversionRateFluctuationTask() {
        // Run task every 6 hours (6 * 60 * 60 * 20 = 432000 ticks)
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            // Calculate random fluctuation between -rateFluctuation and +rateFluctuation
            double fluctuation = (Math.random() * 2 * rateFluctuation) - rateFluctuation;
            
            // Get base conversion rate from config
            double baseRate = plugin.getConfigManager().getConfig().getDouble("currency.primary.conversion_rate", 10000);
            
            // Apply fluctuation
            conversionRate = baseRate * (1 + fluctuation);
            
            // Announce new rate to online players
            String primaryName = plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes");
            String premiumName = plugin.getConfigManager().getConfig().getString("currency.premium.name", "Gemmes");
            
            plugin.getServer().broadcastMessage(
                    plugin.getMessageManager().getMessage("general.prefix") + 
                    "§eLe taux de conversion a changé! 1 " + premiumName + " = " + 
                    String.format("%.0f", conversionRate) + " " + primaryName);
            
        }, 432000, 432000); // 6 hours in ticks
    }
    
    /**
     * Get a player's balance
     * @param player Player to get balance for
     * @return PlayerBalance object containing primary and premium currency balances
     */
    public PlayerBalance getBalance(Player player) {
        return getBalance(player.getUniqueId());
    }
    
    /**
     * Get a player's balance
     * @param uuid UUID of player to get balance for
     * @return PlayerBalance object containing primary and premium currency balances
     */
    public PlayerBalance getBalance(UUID uuid) {
        if (!playerBalances.containsKey(uuid)) {
            // Create new balance with starting amounts from config
            double startingPrimary = plugin.getConfigManager().getConfig().getDouble("currency.primary.starting_amount", 1000);
            double startingPremium = plugin.getConfigManager().getConfig().getDouble("currency.premium.starting_amount", 0);
            playerBalances.put(uuid, new PlayerBalance(startingPrimary, startingPremium));
        }
        
        return playerBalances.get(uuid);
    }
    
    /**
     * Add primary currency to a player's balance
     * @param player Player to add currency to
     * @param amount Amount to add
     * @return New balance
     */
    public double addPrimaryCurrency(Player player, double amount) {
        return addPrimaryCurrency(player.getUniqueId(), amount);
    }
    
    /**
     * Add primary currency to a player's balance
     * @param uuid UUID of player to add currency to
     * @param amount Amount to add
     * @return New balance
     */
    public double addPrimaryCurrency(UUID uuid, double amount) {
        PlayerBalance balance = getBalance(uuid);
        balance.addPrimaryBalance(amount);
        return balance.getPrimaryBalance();
    }
    
    /**
     * Remove primary currency from a player's balance
     * @param player Player to remove currency from
     * @param amount Amount to remove
     * @return true if successful, false if player doesn't have enough currency
     */
    public boolean removePrimaryCurrency(Player player, double amount) {
        return removePrimaryCurrency(player.getUniqueId(), amount);
    }
    
    /**
     * Remove primary currency from a player's balance
     * @param uuid UUID of player to remove currency from
     * @param amount Amount to remove
     * @return true if successful, false if player doesn't have enough currency
     */
    public boolean removePrimaryCurrency(UUID uuid, double amount) {
        PlayerBalance balance = getBalance(uuid);
        
        if (balance.getPrimaryBalance() >= amount) {
            balance.removePrimaryBalance(amount);
            return true;
        }
        
        return false;
    }
    
    /**
     * Add premium currency to a player's balance
     * @param player Player to add currency to
     * @param amount Amount to add
     * @return New balance
     */
    public double addPremiumCurrency(Player player, double amount) {
        return addPremiumCurrency(player.getUniqueId(), amount);
    }
    
    /**
     * Add premium currency to a player's balance
     * @param uuid UUID of player to add currency to
     * @param amount Amount to add
     * @return New balance
     */
    public double addPremiumCurrency(UUID uuid, double amount) {
        PlayerBalance balance = getBalance(uuid);
        balance.addPremiumBalance(amount);
        return balance.getPremiumBalance();
    }
    
    /**
     * Remove premium currency from a player's balance
     * @param player Player to remove currency from
     * @param amount Amount to remove
     * @return true if successful, false if player doesn't have enough currency
     */
    public boolean removePremiumCurrency(Player player, double amount) {
        return removePremiumCurrency(player.getUniqueId(), amount);
    }
    
    /**
     * Remove premium currency from a player's balance
     * @param uuid UUID of player to remove currency from
     * @param amount Amount to remove
     * @return true if successful, false if player doesn't have enough currency
     */
    public boolean removePremiumCurrency(UUID uuid, double amount) {
        PlayerBalance balance = getBalance(uuid);
        
        if (balance.getPremiumBalance() >= amount) {
            balance.removePremiumBalance(amount);
            return true;
        }
        
        return false;
    }
    
    /**
     * Convert primary currency to premium currency
     * @param player Player to convert currency for
     * @param primaryAmount Amount of primary currency to convert
     * @return Amount of premium currency received, or -1 if player doesn't have enough primary currency
     */
    public double convertPrimaryToPremium(Player player, double primaryAmount) {
        if (removePrimaryCurrency(player, primaryAmount)) {
            double premiumAmount = primaryAmount / conversionRate;
            addPremiumCurrency(player, premiumAmount);
            return premiumAmount;
        }
        
        return -1;
    }
    
    /**
     * Convert premium currency to primary currency
     * @param player Player to convert currency for
     * @param premiumAmount Amount of premium currency to convert
     * @return Amount of primary currency received, or -1 if player doesn't have enough premium currency
     */
    public double convertPremiumToPrimary(Player player, double premiumAmount) {
        if (removePremiumCurrency(player, premiumAmount)) {
            double primaryAmount = premiumAmount * conversionRate;
            addPrimaryCurrency(player, primaryAmount);
            return primaryAmount;
        }
        
        return -1;
    }
    
    /**
     * Get the current conversion rate between premium and primary currency
     * @return Conversion rate (1 premium = X primary)
     */
    public double getConversionRate() {
        return conversionRate;
    }
    
    /**
     * Format a currency amount with thousands separators
     * @param amount Amount to format
     * @return Formatted amount
     */
    public String formatCurrency(double amount) {
        return String.format("%,.0f", amount);
    }
    
    /**
     * Reload currency data from config
     */
    public void reload() {
        // Reload conversion rate from config
        FileConfiguration config = plugin.getConfigManager().getConfig();
        this.conversionRate = config.getDouble("currency.primary.conversion_rate", 10000);
        
        // Reload player balances
        playerBalances.clear();
        loadPlayerBalances();
    }
    
    /**
     * Class to store a player's balance
     */
    public static class PlayerBalance {
        private double primaryBalance;
        private double premiumBalance;
        
        public PlayerBalance(double primaryBalance, double premiumBalance) {
            this.primaryBalance = primaryBalance;
            this.premiumBalance = premiumBalance;
        }
        
        public double getPrimaryBalance() {
            return primaryBalance;
        }
        
        public double getPremiumBalance() {
            return premiumBalance;
        }
        
        public void setPrimaryBalance(double primaryBalance) {
            this.primaryBalance = primaryBalance;
        }
        
        public void setPremiumBalance(double premiumBalance) {
            this.premiumBalance = premiumBalance;
        }
        
        public void addPrimaryBalance(double amount) {
            this.primaryBalance += amount;
        }
        
        public void removePrimaryBalance(double amount) {
            this.primaryBalance -= amount;
        }
        
        public void addPremiumBalance(double amount) {
            this.premiumBalance += amount;
        }
        
        public void removePremiumBalance(double amount) {
            this.premiumBalance -= amount;
        }
    }
}
