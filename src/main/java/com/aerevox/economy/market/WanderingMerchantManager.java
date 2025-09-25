package com.aerevox.economy.market;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Manages the wandering merchant system that offers special deals to players
 */
public class WanderingMerchantManager {

    private final AerevoxEconomy plugin;
    private final Random random;
    private final Map<UUID, MerchantOffer> offers;
    private Location currentLocation;
    private long nextArrivalTime;
    private long departureTime;
    private boolean isPresent;
    
    // Constants
    private static final long MIN_ABSENCE_DURATION = 10800000; // 3 hours in milliseconds
    private static final long MAX_ABSENCE_DURATION = 21600000; // 6 hours in milliseconds
    
    public WanderingMerchantManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.random = new Random();
        this.offers = new HashMap<>();
        this.isPresent = false;
        
        loadMerchantData();
        scheduleNextArrival();
    }
    
    /**
     * Start the wandering merchant task to handle scheduled arrivals and departures
     */
    public void startWanderingMerchantTask() {
        // Check if merchant should arrive or depart
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            // If merchant is present, check if it's time to depart
            if (isPresent && System.currentTimeMillis() >= departureTime) {
                merchantDeparture();
            }
            
            // If merchant is not present, check if it's time to arrive
            if (!isPresent && System.currentTimeMillis() >= nextArrivalTime) {
                merchantArrival();
            }
        }, 20L, 20L * 60L); // Check every minute
    }
    
    /**
     * Load merchant data from the data file
     */
    private void loadMerchantData() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        // Load merchant state
        isPresent = dataConfig.getBoolean("wandering_merchant.is_present", false);
        nextArrivalTime = dataConfig.getLong("wandering_merchant.next_arrival", System.currentTimeMillis());
        departureTime = dataConfig.getLong("wandering_merchant.departure", System.currentTimeMillis());
        
        // Load location if present
        if (isPresent) {
            String worldName = dataConfig.getString("wandering_merchant.location.world", "");
            double x = dataConfig.getDouble("wandering_merchant.location.x", 0);
            double y = dataConfig.getDouble("wandering_merchant.location.y", 0);
            double z = dataConfig.getDouble("wandering_merchant.location.z", 0);
            
            if (!worldName.isEmpty()) {
                currentLocation = new Location(Bukkit.getWorld(worldName), x, y, z);
            }
        }
        
        // Load offers
        ConfigurationSection offersSection = dataConfig.getConfigurationSection("wandering_merchant.offers");
        if (offersSection != null) {
            for (String key : offersSection.getKeys(false)) {
                try {
                    UUID offerId = UUID.fromString(key);
                    ConfigurationSection offerSection = offersSection.getConfigurationSection(key);
                    
                    if (offerSection != null) {
                        String itemBase64 = offerSection.getString("item", "");
                        double price = offerSection.getDouble("price", 0);
                        boolean isPremium = offerSection.getBoolean("premium", false);
                        int stock = offerSection.getInt("stock", 1);
                        
                        ItemStack item = MarketManager.ItemSerializer.fromBase64(itemBase64);
                        if (item != null) {
                            MerchantOffer offer = new MerchantOffer(offerId, item, price, isPremium, stock);
                            offers.put(offerId, offer);
                        }
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Error loading merchant offer: " + key);
                    e.printStackTrace();
                }
            }
        }
        
        // Check if merchant should have already departed
        if (isPresent && System.currentTimeMillis() > departureTime) {
            isPresent = false;
            offers.clear();
            scheduleNextArrival();
        }
    }
    
    /**
     * Save merchant data to the data file
     */
    public void saveMerchantData() {
        FileConfiguration dataConfig = plugin.getConfigManager().getDataConfig();
        
        // Save merchant state
        dataConfig.set("wandering_merchant.is_present", isPresent);
        dataConfig.set("wandering_merchant.next_arrival", nextArrivalTime);
        dataConfig.set("wandering_merchant.departure", departureTime);
        
        // Save location if present
        if (isPresent && currentLocation != null) {
            dataConfig.set("wandering_merchant.location.world", currentLocation.getWorld().getName());
            dataConfig.set("wandering_merchant.location.x", currentLocation.getX());
            dataConfig.set("wandering_merchant.location.y", currentLocation.getY());
            dataConfig.set("wandering_merchant.location.z", currentLocation.getZ());
        } else {
            dataConfig.set("wandering_merchant.location", null);
        }
        
        // Save offers
        dataConfig.set("wandering_merchant.offers", null); // Clear existing offers
        for (Map.Entry<UUID, MerchantOffer> entry : offers.entrySet()) {
            UUID offerId = entry.getKey();
            MerchantOffer offer = entry.getValue();
            
            String path = "wandering_merchant.offers." + offerId.toString();
            dataConfig.set(path + ".item", MarketManager.ItemSerializer.toBase64(offer.getItem()));
            dataConfig.set(path + ".price", offer.getPrice());
            dataConfig.set(path + ".premium", offer.isPremium());
            dataConfig.set(path + ".stock", offer.getStock());
        }
        
        plugin.getConfigManager().saveDataConfig();
    }
    
    /**
     * Schedule the next merchant arrival
     */
    private void scheduleNextArrival() {
        if (isPresent) {
            return; // Merchant is already present
        }
        
        // Calculate next arrival time if not already set
        if (nextArrivalTime <= System.currentTimeMillis()) {
            long absenceDuration = MIN_ABSENCE_DURATION + random.nextLong(MAX_ABSENCE_DURATION - MIN_ABSENCE_DURATION);
            nextArrivalTime = System.currentTimeMillis() + absenceDuration;
        }
        
        // Schedule task to check for arrival
        long delayTicks = (nextArrivalTime - System.currentTimeMillis()) / 50; // Convert to ticks
        if (delayTicks < 0) {
            delayTicks = 1; // Arrive on next tick if time has passed
        }
        
        plugin.getServer().getScheduler().runTaskLater(plugin, this::merchantArrival, delayTicks);
    }
    
    /**
     * Check if the wandering merchant is ready to generate offers
     * @return true if ready, false otherwise
     */
    private boolean isReadyToGenerateOffers() {
        return plugin.getEconomyManager() != null && 
               plugin.getEconomyManager().isPriceBookLoaded();
    }
    
    /**
     * Handle merchant arrival
     */
    private void merchantArrival() {
        if (isPresent) {
            return; // Merchant is already present
        }
        
        // Check if we're ready to generate offers
        if (!isReadyToGenerateOffers()) {
            plugin.getLogger().warning("[AerevoxEconomy] WanderingMerchant: Not ready to generate offers, delaying arrival.");
            // Schedule another attempt in 30 seconds
            plugin.getServer().getScheduler().runTaskLater(plugin, this::merchantArrival, 20L * 30L);
            return;
        }
        
        isPresent = true;
        
        // Select a random location from spawn points
        List<Location> spawnPoints = getSpawnPoints();
        if (!spawnPoints.isEmpty()) {
            currentLocation = spawnPoints.get(random.nextInt(spawnPoints.size()));
        } else {
            // Default to spawn if no spawn points defined
            currentLocation = plugin.getServer().getWorlds().get(0).getSpawnLocation();
        }
        
        // Generate offers
        generateOffers();
        
        // Calculate departure time using configuration values
        long minVisitDuration = plugin.getConfigManager().getConfig().getLong("market.wandering_merchant.min_visit_duration", 30) * 60000L; // Convert minutes to milliseconds
        long maxVisitDuration = plugin.getConfigManager().getConfig().getLong("market.wandering_merchant.max_visit_duration", 120) * 60000L; // Convert minutes to milliseconds
        long visitDuration = minVisitDuration + random.nextLong(maxVisitDuration - minVisitDuration);
        departureTime = System.currentTimeMillis() + visitDuration;
        
        // Schedule departure
        long delayTicks = visitDuration / 50; // Convert to ticks
        plugin.getServer().getScheduler().runTaskLater(plugin, this::merchantDeparture, delayTicks);
        
        // Announce arrival
        String announcement = plugin.getMessageManager().getMessage("market.wandering_merchant.arrival");
        plugin.getServer().broadcastMessage(announcement);
        
        // Send Discord notification
        if (plugin.getDiscordManager().isEnabled()) {
            String worldName = currentLocation.getWorld().getName();
            int x = currentLocation.getBlockX();
            int y = currentLocation.getBlockY();
            int z = currentLocation.getBlockZ();
            
            String discordMessage = "**Le marchand itinérant est arrivé!** \n" +
                    "Localisation: " + worldName + " à x:" + x + ", y:" + y + ", z:" + z + "\n" +
                    "Il restera pendant " + (departureTime - System.currentTimeMillis()) / 60000 + " minutes.";
            
            plugin.getDiscordManager().sendMerchantMessage(discordMessage);
        }
        
        // Save merchant data
        saveMerchantData();
    }
    
    /**
     * Handle merchant departure
     */
    private void merchantDeparture() {
        if (!isPresent) {
            return; // Merchant is not present
        }
        
        isPresent = false;
        offers.clear();
        
        // Announce departure
        String announcement = plugin.getMessageManager().getMessage("market.wandering_merchant.departure");
        plugin.getServer().broadcastMessage(announcement);
        
        // Send Discord notification
        if (plugin.getDiscordManager().isEnabled()) {
            String discordMessage = "**Le marchand itinérant est parti!** \n" +
                    "Il reviendra dans " + (nextArrivalTime - System.currentTimeMillis()) / 60000 + " minutes.";
            
            plugin.getDiscordManager().sendMerchantMessage(discordMessage);
        }
        
        // Schedule next arrival
        scheduleNextArrival();
        
        // Save merchant data
        saveMerchantData();
    }
    
    /**
     * Generate merchant offers
     */
    private void generateOffers() {
        offers.clear();
        
        // Check if price book is loaded before generating offers
        if (!plugin.getEconomyManager().isPriceBookLoaded()) {
            plugin.getLogger().warning("[AerevoxEconomy] WanderingMerchant: Cannot generate offers - price book is not loaded yet.");
            return;
        }
        
        // Get offer count from config
        int minOffers = plugin.getConfigManager().getConfig().getInt("market.wandering_merchant.min_offers", 3);
        int maxOffers = plugin.getConfigManager().getConfig().getInt("market.wandering_merchant.max_offers", 6);
        int offerCount = minOffers + random.nextInt(maxOffers - minOffers + 1);
        
        // Generate regular offers
        for (int i = 0; i < offerCount; i++) {
            generateRegularOffer();
        }
        
        // Generate premium offers (rare)
        if (random.nextDouble() < 0.3) { // 30% chance for premium offer
            generatePremiumOffer();
        }
    }
    
    /**
     * Generate a regular offer
     */
    private void generateRegularOffer() {
        // Get a random item from the price book
        Material material = getRandomMaterial();
        if (material == null) {
            return;
        }
        
        // Create item with random enchantments/effects
        ItemStack item = createSpecialItem(material);
        
        // Calculate price (slightly higher than recommended)
        double basePrice = plugin.getEconomyManager().getRecommendedPrice(material);
        double priceMultiplier = 1.1 + (random.nextDouble() * 0.3); // 1.1x to 1.4x
        double price = basePrice * priceMultiplier;
        
        // Determine stock
        int stock = 1 + random.nextInt(3); // 1-3 items
        
        // Create and add offer
        MerchantOffer offer = new MerchantOffer(UUID.randomUUID(), item, price, false, stock);
        offers.put(offer.getId(), offer);
    }
    
    /**
     * Generate a premium offer
     */
    private void generatePremiumOffer() {
        // Get a rare item
        Material material = getRareMaterial();
        if (material == null) {
            return;
        }
        
        // Create item with special enchantments/effects
        ItemStack item = createPremiumItem(material);
        
        // Calculate price in premium currency
        double price = 5 + random.nextInt(20); // 5-25 gems
        
        // Always limited stock for premium items
        int stock = 1;
        
        // Create and add offer
        MerchantOffer offer = new MerchantOffer(UUID.randomUUID(), item, price, true, stock);
        offers.put(offer.getId(), offer);
    }
    

    /**
     * Get a random material from the EconomyManager's price list
     * @return Random material, or DIAMOND as a fallback
     */
    private Material getRandomMaterial() {
        // Ensure the EconomyManager is properly initialized
        if (plugin.getEconomyManager() == null) {
            plugin.getLogger().warning("[AerevoxEconomy] WanderingMerchant: EconomyManager is null. Using DIAMOND as fallback.");
            return Material.DIAMOND;
        }
        
        // Check if price book is loaded
        if (!plugin.getEconomyManager().isPriceBookLoaded()) {
            plugin.getLogger().warning("[AerevoxEconomy] WanderingMerchant: Price book is not loaded yet. Using DIAMOND as fallback.");
            return Material.DIAMOND;
        }
        
        // Get the material price map
        Map<Material, ?> materialPriceMap = plugin.getEconomyManager().getMaterialPrices(); 
        
        if (materialPriceMap == null || materialPriceMap.isEmpty()) {
            plugin.getLogger().warning("[AerevoxEconomy] WanderingMerchant: EconomyManager's price map is empty or null. Using DIAMOND as fallback.");
            return Material.DIAMOND; 
        }
        
        List<Material> availableMaterials = new ArrayList<>(materialPriceMap.keySet());
        if (availableMaterials.isEmpty()) { 
            plugin.getLogger().warning("[AerevoxEconomy] WanderingMerchant: No materials available from EconomyManager's price map. Using DIAMOND as fallback.");
            return Material.DIAMOND;
        }
        
        // Return a random material from the list
        return availableMaterials.get(random.nextInt(availableMaterials.size()));
    }
    
    /**
     * Get a rare material for premium offers
     * @return Rare material
     */
    private Material getRareMaterial() {
        // List of rare materials
        Material[] rareMaterials = {
            Material.DRAGON_EGG,
            Material.ELYTRA,
            Material.BEACON,
            Material.NETHERITE_INGOT,
            Material.ENCHANTED_GOLDEN_APPLE,
            Material.TRIDENT,
            Material.HEART_OF_THE_SEA,
            Material.NETHER_STAR
        };
        
        return rareMaterials[random.nextInt(rareMaterials.length)];
    }
    
    /**
     * Create a special item with random enchantments/effects
     * @param material Base material
     * @return Enhanced item
     */
    private ItemStack createSpecialItem(Material material) {
        // This would typically involve adding random enchantments, custom names, etc.
        // For simplicity, just returning the basic item for now
        return new ItemStack(material);
    }
    
    /**
     * Create a premium item with special enchantments/effects
     * @param material Base material
     * @return Premium item
     */
    private ItemStack createPremiumItem(Material material) {
        // This would typically involve adding high-level enchantments, lore, etc.
        // For simplicity, just returning the basic item for now
        return new ItemStack(material);
    }
    
    /**
     * Get list of possible spawn points for the merchant
     * @return List of spawn locations
     */
    private List<Location> getSpawnPoints() {
        List<Location> spawnPoints = new ArrayList<>();
        
        // This would typically load from config or database
        // For now, just using world spawn
        spawnPoints.add(plugin.getServer().getWorlds().get(0).getSpawnLocation());
        
        return spawnPoints;
    }
    
    /**
     * Buy an item from the wandering merchant
     * @param player Player buying the item
     * @param offerId ID of the offer
     * @return true if purchase was successful, false otherwise
     */
    public boolean buyOffer(Player player, UUID offerId) {
        // Check if merchant is present
        if (!isPresent) {
            plugin.getMessageManager().sendMessage(player, "market.wandering_merchant.not_present");
            return false;
        }
        
        // Check if offer exists
        MerchantOffer offer = offers.get(offerId);
        if (offer == null) {
            plugin.getMessageManager().sendMessage(player, "market.wandering_merchant.offer_not_found");
            return false;
        }
        
        // Check if offer is in stock
        if (offer.getStock() <= 0) {
            plugin.getMessageManager().sendMessage(player, "market.wandering_merchant.out_of_stock");
            return false;
        }
        
        // Check if player has enough money
        if (offer.isPremium()) {
            // Premium currency
            if (!plugin.getCurrencyManager().removePremiumCurrency(player, offer.getPrice())) {
                Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.premium.name", "Gemmes"));
                placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(offer.getPrice() - plugin.getCurrencyManager().getBalance(player).getPremiumBalance()));
                placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.premium.symbol", "💎"));
                plugin.getMessageManager().sendMessage(player, "currency.not_enough", placeholders);
                return false;
            }
        } else {
            // Primary currency
            if (!plugin.getCurrencyManager().removePrimaryCurrency(player, offer.getPrice())) {
                Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                placeholders.put("currency", plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes"));
                placeholders.put("missing", plugin.getCurrencyManager().formatCurrency(offer.getPrice() - plugin.getCurrencyManager().getBalance(player).getPrimaryBalance()));
                placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
                plugin.getMessageManager().sendMessage(player, "currency.not_enough", placeholders);
                return false;
            }
        }
        
        // Give item to player
        player.getInventory().addItem(offer.getItem());
        
        // Reduce stock
        offer.reduceStock();
        if (offer.getStock() <= 0) {
            offers.remove(offerId);
        }
        
        // Notify player
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("item", offer.getItem().getType().name());
        placeholders.put("price", plugin.getCurrencyManager().formatCurrency(offer.getPrice()));
        
        if (offer.isPremium()) {
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.premium.symbol", "💎"));
            plugin.getMessageManager().sendMessage(player, "market.wandering_merchant.bought_premium", placeholders);
        } else {
            placeholders.put("symbol", plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡"));
            plugin.getMessageManager().sendMessage(player, "market.wandering_merchant.bought", placeholders);
        }
        
        // Save merchant data
        saveMerchantData();
        
        return true;
    }
    
    /**
     * Check if the wandering merchant is currently present
     * @return true if present, false otherwise
     */
    public boolean isPresent() {
        return isPresent;
    }
    
    /**
     * Get the current location of the wandering merchant
     * @return Current location, or null if not present
     */
    public Location getCurrentLocation() {
        return isPresent ? currentLocation : null;
    }
    
    /**
     * Get the time until the merchant arrives (in milliseconds)
     * @return Time until arrival, or 0 if already present
     */
    public long getTimeUntilArrival() {
        if (isPresent) {
            return 0;
        }
        return Math.max(0, nextArrivalTime - System.currentTimeMillis());
    }
    
    /**
     * Get the time until the merchant departs (in milliseconds)
     * @return Time until departure, or 0 if not present
     */
    public long getTimeUntilDeparture() {
        if (!isPresent) {
            return 0;
        }
        return Math.max(0, departureTime - System.currentTimeMillis());
    }
    
    /**
     * Get all current merchant offers
     * @return Map of all offers
     */
    public Map<UUID, MerchantOffer> getOffers() {
        return offers;
    }
    
    /**
     * Merchant offer class
     */
    public static class MerchantOffer {
        private final UUID id;
        private final ItemStack item;
        private final double price;
        private final boolean premium;
        private int stock;
        
        public MerchantOffer(UUID id, ItemStack item, double price, boolean premium, int stock) {
            this.id = id;
            this.item = item;
            this.price = price;
            this.premium = premium;
            this.stock = stock;
        }
        
        public UUID getId() {
            return id;
        }
        
        public ItemStack getItem() {
            return item;
        }
        
        public double getPrice() {
            return price;
        }
        
        public boolean isPremium() {
            return premium;
        }
        
        public int getStock() {
            return stock;
        }
        
        public void reduceStock() {
            if (stock > 0) {
                stock--;
            }
        }
    }
}
