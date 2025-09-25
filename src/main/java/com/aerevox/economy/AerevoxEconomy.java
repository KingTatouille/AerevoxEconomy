package com.aerevox.economy;

// Plugin commands
import com.aerevox.economy.commands.AdminCommand;
import com.aerevox.economy.commands.MarketCommand;
import com.aerevox.economy.commands.TradeCommand;
import com.aerevox.economy.commands.WanderingMerchantCommand;

// Managers
import com.aerevox.economy.config.ConfigManager;
import com.aerevox.economy.discord.DiscordManager;
import com.aerevox.economy.economy.CurrencyManager;
import com.aerevox.economy.economy.EconomyManager;
import com.aerevox.economy.gui.GUIManager;
import com.aerevox.economy.listeners.PlayerListener;
import com.aerevox.economy.market.AuctionManager;
import com.aerevox.economy.market.MarketManager;
import com.aerevox.economy.market.TerritorialMarketManager;
import com.aerevox.economy.market.TradeManager;
import com.aerevox.economy.market.WanderingMerchantManager;
import com.aerevox.economy.utils.MessageManager;

// Bukkit imports
import org.bukkit.plugin.java.JavaPlugin;

public class AerevoxEconomy extends JavaPlugin {

    private static AerevoxEconomy instance;
    private ConfigManager configManager;
    private MessageManager messageManager;
    private CurrencyManager currencyManager;
    private EconomyManager economyManager;
    private MarketManager marketManager;
    private AuctionManager auctionManager;
    private TradeManager tradeManager;
    private TerritorialMarketManager territorialMarketManager;
    private WanderingMerchantManager wanderingMerchantManager;
    private GUIManager guiManager;
    private DiscordManager discordManager;

    @Override
    public void onEnable() {
        instance = this;
        
        // Initialize managers
        configManager = new ConfigManager(this);
        messageManager = new MessageManager(this);
        currencyManager = new CurrencyManager(this);
        economyManager = new EconomyManager(this);
        marketManager = new MarketManager(this);
        auctionManager = new AuctionManager(this);
        tradeManager = new TradeManager(this);
        territorialMarketManager = new TerritorialMarketManager(this);
        wanderingMerchantManager = new WanderingMerchantManager(this);
        guiManager = new GUIManager(this);
        discordManager = new DiscordManager(this);
        
        registerCommands();
        
        // Register listeners
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        
        // Start scheduled tasks
        startScheduledTasks();
        
        super.getLogger().info("AerevoxEconomy a été activé avec succès!");
    }
    
    /**
     * Register plugin commands
     */
    private void registerCommands() {
        // Register commands with null checks and exception handling
        try {
            if (getCommand("market") != null) {
                getCommand("market").setExecutor(new MarketCommand(this));
                super.getLogger().info("Registered market command");
            } else {
                super.getLogger().warning("Could not register market command - command not found in plugin.yml");
            }
            
            if (getCommand("trade") != null) {
                getCommand("trade").setExecutor(new TradeCommand(this));
                super.getLogger().info("Registered trade command");
            } else {
                super.getLogger().warning("Could not register trade command - command not found in plugin.yml");
            }
            
            if (getCommand("merchant") != null) {
                getCommand("merchant").setExecutor(new WanderingMerchantCommand(this));
                super.getLogger().info("Registered merchant command");
            } else {
                super.getLogger().warning("Could not register merchant command - command not found in plugin.yml");
            }
            
            if (getCommand("aerevoxeconomy") != null) {
                getCommand("aerevoxeconomy").setExecutor(new AdminCommand(this));
                super.getLogger().info("Registered admin command");
            } else {
                super.getLogger().warning("Could not register admin command - command not found in plugin.yml");
            }
        } catch (Exception e) {
            super.getLogger().severe("Failed to register commands: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void onDisable() {
        // Sauvegarder explicitement les fichiers de configuration
        if (configManager != null) {
            try {
                configManager.saveConfig();
                configManager.saveMessagesConfig();
                configManager.savePriceBookConfig();
                configManager.saveDataConfig();
                super.getLogger().info("Configurations sauvegardées avec succès!");
            } catch (Exception e) {
                super.getLogger().severe("Erreur lors de la sauvegarde des configurations: " + e.getMessage());
            }
        }
        
        // Save all data before shutdown
        if (economyManager != null) {
            try {
                economyManager.saveAllData();
            } catch (Exception e) {
                super.getLogger().warning("Could not save economy data: " + e.getMessage());
            }
        }
        if (marketManager != null) {
            try {
                marketManager.saveAllData();
            } catch (Exception e) {
                super.getLogger().warning("Could not save market data: " + e.getMessage());
            }
        }
        if (auctionManager != null) {
            try {
                auctionManager.saveAllData();
            } catch (Exception e) {
                super.getLogger().warning("Could not save auction data: " + e.getMessage());
            }
        }
        if (territorialMarketManager != null) {
            try {
                territorialMarketManager.saveAllData();
            } catch (Exception e) {
                super.getLogger().warning("Could not save territorial market data: " + e.getMessage());
            }
        }
        if (tradeManager != null) {
            try {
                tradeManager.saveAllData();
            } catch (Exception e) {
                super.getLogger().warning("Could not save trade data: " + e.getMessage());
            }
        }
        
        // Fermer la connexion Discord
        if (discordManager != null) {
            try {
                discordManager.shutdown();
            } catch (Exception e) {
                super.getLogger().warning("Could not shutdown Discord connection: " + e.getMessage());
            }
        }
        
        super.getLogger().info("AerevoxEconomy a été désactivé avec succès!");
    }
    
    private void startScheduledTasks() {
        // Start wandering merchant task if the method exists
        if (wanderingMerchantManager != null) {
            try {
                // Add a delay to ensure EconomyManager is fully initialized
                getServer().getScheduler().runTaskLater(this, () -> {
                    try {
                        // Check if method exists and call it
                        if (wanderingMerchantManager.getClass().getMethod("startWanderingMerchantTask") != null) {
                            wanderingMerchantManager.startWanderingMerchantTask();
                            super.getLogger().info("Wandering merchant task started successfully");
                        }
                    } catch (Exception e) {
                        super.getLogger().warning("Could not start wandering merchant task: " + e.getMessage());
                    }
                }, 20L * 5L); // 5 second delay
            } catch (Exception e) {
                super.getLogger().warning("Could not schedule wandering merchant task: " + e.getMessage());
            }
        }
        
        // Start auction cleanup task
        if (auctionManager != null) {
            try {
                auctionManager.startAuctionCleanupTask();
            } catch (Exception e) {
                super.getLogger().warning("Could not start auction cleanup task: " + e.getMessage());
            }
        }
        
        // Start price adjustment task
        if (economyManager != null) {
            try {
                economyManager.startPriceAdjustmentTask();
            } catch (Exception e) {
                super.getLogger().warning("Could not start price adjustment task: " + e.getMessage());
            }
        }
    }
    
    // Getters for managers
    public static AerevoxEconomy getInstance() {
        return instance;
    }
    
    public ConfigManager getConfigManager() {
        return configManager;
    }
    
    public MessageManager getMessageManager() {
        return messageManager;
    }
    
    public CurrencyManager getCurrencyManager() {
        return currencyManager;
    }
    
    public EconomyManager getEconomyManager() {
        return economyManager;
    }
    
    public MarketManager getMarketManager() {
        return marketManager;
    }
    
    public AuctionManager getAuctionManager() {
        return auctionManager;
    }
    
    public TradeManager getTradeManager() {
        return tradeManager;
    }
    
    public TerritorialMarketManager getTerritorialMarketManager() {
        return territorialMarketManager;
    }
    
    public WanderingMerchantManager getWanderingMerchantManager() {
        return wanderingMerchantManager;
    }
    
    public GUIManager getGUIManager() {
        return guiManager;
    }
    
    public DiscordManager getDiscordManager() {
        return discordManager;
    }
}
