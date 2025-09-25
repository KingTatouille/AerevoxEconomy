package com.aerevox.economy.config;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public class ConfigManager {

    private final AerevoxEconomy plugin;
    private FileConfiguration config;
    private File configFile;
    private FileConfiguration messagesConfig;
    private File messagesFile;
    private FileConfiguration priceBookConfig;
    private File priceBookFile;
    private FileConfiguration dataConfig;
    private File dataFile;

    public ConfigManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        loadConfigs();
    }

    public void loadConfigs() {
        // Créer le dossier du plugin s'il n'existe pas
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        
        // Load main config
        configFile = new File(plugin.getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            plugin.saveResource("config.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(configFile);

        // Load messages config
        messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        messagesConfig = YamlConfiguration.loadConfiguration(messagesFile);

        // Create price book config if it doesn't exist
        priceBookFile = new File(plugin.getDataFolder(), "pricebook.yml");
        if (!priceBookFile.exists()) {
            try {
                priceBookFile.getParentFile().mkdirs();
                priceBookFile.createNewFile();
                // Initialize with default values
                initializePriceBook();
            } catch (IOException e) {
                plugin.getLogger().severe("Impossible de créer le fichier pricebook.yml: " + e.getMessage());
            }
        } else {
            // Load existing price book
            priceBookConfig = YamlConfiguration.loadConfiguration(priceBookFile);
            // Check if the file is empty or doesn't have categories
            if (!priceBookConfig.contains("categories") || priceBookConfig.getConfigurationSection("categories") == null) {
                plugin.getLogger().info("Price book is empty or corrupted, reinitializing...");
                initializePriceBook();
            }
        }

        // Create data config if it doesn't exist
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Impossible de créer le fichier data.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        
        // Save all configs to ensure they are properly written
        saveAllConfigs();
    }

    private void initializePriceBook() {
        priceBookConfig = YamlConfiguration.loadConfiguration(priceBookFile);
        
        // Set last update date
        priceBookConfig.set("last_update", System.currentTimeMillis());
        
        // Initialize categories and items
        // Resources category
        priceBookConfig.set("categories.resources.name", "Ressources");
        priceBookConfig.set("categories.resources.items.DIAMOND.min_price", 5000);
        priceBookConfig.set("categories.resources.items.DIAMOND.max_price", 7000);
        priceBookConfig.set("categories.resources.items.NETHERITE_INGOT.min_price", 50000);
        priceBookConfig.set("categories.resources.items.NETHERITE_INGOT.max_price", 75000);
        priceBookConfig.set("categories.resources.items.GOLD_INGOT.min_price", 1000);
        priceBookConfig.set("categories.resources.items.GOLD_INGOT.max_price", 1500);
        priceBookConfig.set("categories.resources.items.IRON_INGOT.min_price", 500);
        priceBookConfig.set("categories.resources.items.IRON_INGOT.max_price", 800);
        
        // Equipment category
        priceBookConfig.set("categories.equipment.name", "u00c9quipement");
        priceBookConfig.set("categories.equipment.items.DIAMOND_SWORD.min_price", 20000);
        priceBookConfig.set("categories.equipment.items.DIAMOND_SWORD.max_price", 30000);
        priceBookConfig.set("categories.equipment.items.NETHERITE_CHESTPLATE.min_price", 200000);
        priceBookConfig.set("categories.equipment.items.NETHERITE_CHESTPLATE.max_price", 250000);
        priceBookConfig.set("categories.equipment.items.ELYTRA.min_price", 750000);
        priceBookConfig.set("categories.equipment.items.ELYTRA.max_price", 1000000);
        
        // Spawners category
        priceBookConfig.set("categories.spawners.name", "Spawners");
        priceBookConfig.set("categories.spawners.items.COW_SPAWNER.min_price", 500000);
        priceBookConfig.set("categories.spawners.items.COW_SPAWNER.max_price", 600000);
        priceBookConfig.set("categories.spawners.items.ZOMBIE_SPAWNER.min_price", 300000);
        priceBookConfig.set("categories.spawners.items.ZOMBIE_SPAWNER.max_price", 400000);
        priceBookConfig.set("categories.spawners.items.BLAZE_SPAWNER.min_price", 1000000);
        priceBookConfig.set("categories.spawners.items.BLAZE_SPAWNER.max_price", 1500000);
        
        // Save the initialized price book
        try {
            priceBookConfig.save(priceBookFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Impossible de sauvegarder le fichier pricebook.yml: " + e.getMessage());
        }
    }

    public void saveConfig() {
        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Impossible de sauvegarder le fichier config.yml: " + e.getMessage());
        }
    }

    public void saveMessagesConfig() {
        try {
            messagesConfig.save(messagesFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Impossible de sauvegarder le fichier messages.yml: " + e.getMessage());
        }
    }

    public void savePriceBookConfig() {
        try {
            priceBookConfig.save(priceBookFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Impossible de sauvegarder le fichier pricebook.yml: " + e.getMessage());
        }
    }

    public void saveDataConfig() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Impossible de sauvegarder le fichier data.yml: " + e.getMessage());
        }
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public FileConfiguration getMessagesConfig() {
        return messagesConfig;
    }

    public FileConfiguration getPriceBookConfig() {
        return priceBookConfig;
    }

    public FileConfiguration getDataConfig() {
        return dataConfig;
    }

    public void reloadConfigs() {
        loadConfigs();
    }
    
    /**
     * Force reload all configurations and ensure they are properly saved
     */
    public void forceReloadConfigs() {
        plugin.getLogger().info("Force reloading all configurations...");
        
        // Reload all configs
        loadConfigs();
        
        // Force save all configs
        saveAllConfigs();
        
        plugin.getLogger().info("All configurations reloaded and saved successfully");
    }

    private void saveAllConfigs() {
        saveConfig();
        saveMessagesConfig();
        savePriceBookConfig();
        saveDataConfig();
    }
}
