package com.aerevox.economy.gui;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.market.TerritorialMarketManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;

/**
 * GUI for territorial markets
 */
public class TerritorialMarketGUI implements GUIManager.GUI {

    private final AerevoxEconomy plugin;
    private final Player player;
    private final UUID territoryId;
    private final Inventory inventory;
    private final Map<Integer, Integer> guiSlotToMarketSlot; // Maps GUI display slot to actual market slot key
    
    // Page system
    private int currentPage = 0;
    private int totalPages = 1;
    
    // Constants for the territorial market GUI layout
    private static final int INVENTORY_SIZE = 54; // 6 rows
    private static final int[] LISTING_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34
    };
    private static final int PREV_PAGE_SLOT = 45;
    private static final int NEXT_PAGE_SLOT = 53;
    private static final int SELL_SLOT = 49;
    private static final int UPGRADE_SLOT = 48;
    private static final int INFO_SLOT = 4;
    private static final int BACK_TO_MARKET_SLOT = 50;
    
    public TerritorialMarketGUI(AerevoxEconomy plugin, Player player, UUID territoryId) {
        this.plugin = plugin;
        this.player = player;
        this.territoryId = territoryId;
        this.inventory = Bukkit.createInventory(null, INVENTORY_SIZE, plugin.getMessageManager().getMessage("territorial.gui.title"));
        this.guiSlotToMarketSlot = new HashMap<>();
        
        initializeGUI();
    }
    
    /**
     * Initialize the GUI with default items
     */
    private void initializeGUI() {
        // Get the territorial market
        TerritorialMarketManager.TerritorialMarket market = plugin.getTerritorialMarketManager().getMarket(territoryId);
        
        if (market == null) {
            // Market not found, display error and close
            plugin.getMessageManager().sendMessage(player, "territorial.gui.market_not_found");
            player.closeInventory();
            return;
        }
        
        // Set up the GUI layout
        setupBorders();
        
        // Add market information
        setupMarketInfo(market);
        
        // Add navigation buttons
        setupNavigationButtons(market);
        
        // Display listings
        displayListings(market);
    }
    
    /**
     * Set up the borders of the GUI
     */
    private void setupBorders() {
        ItemStack border = GUIManager.createGuiItem(Material.GRAY_STAINED_GLASS_PANE, " ", new ArrayList<>());
        
        // Top and bottom rows
        for (int i = 0; i < 9; i++) {
            inventory.setItem(i, border);
            inventory.setItem(36 + i, border);
        }
        
        // Side borders
        for (int i = 1; i < 4; i++) {
            inventory.setItem(i * 9, border);
            inventory.setItem(i * 9 + 8, border);
        }
    }
    
    /**
     * Set up market information
     * @param market The territorial market
     */
    private void setupMarketInfo(TerritorialMarketManager.TerritorialMarket market) {
        // Get market level
        TerritorialMarketManager.TerritorialMarketLevel level = plugin.getTerritorialMarketManager().getMarketLevel(market.getLevel());
        
        if (level == null) {
            return;
        }
        
        // Create market info item
        List<String> infoLore = new ArrayList<>();
        infoLore.add(plugin.getMessageManager().getMessage("territorial.gui.info.owner", 
                Map.of("owner", Bukkit.getOfflinePlayer(market.getOwnerId()).getName() != null ? 
                        Bukkit.getOfflinePlayer(market.getOwnerId()).getName() : "Unknown")));
        infoLore.add(plugin.getMessageManager().getMessage("territorial.gui.info.level", 
                Map.of("level", String.valueOf(market.getLevel()))));
        infoLore.add(plugin.getMessageManager().getMessage("territorial.gui.info.max_listings", 
                Map.of("max", String.valueOf(level.getMaxSlots()))));
        infoLore.add(plugin.getMessageManager().getMessage("territorial.gui.info.tax_rate", 
                Map.of("rate", String.format("%.1f%%", level.getTaxRate() * 100))));
        
        inventory.setItem(INFO_SLOT, GUIManager.createGuiItem(
                Material.LECTERN,
                plugin.getMessageManager().getMessage("territorial.gui.info.title", Map.of("name", market.getName())),
                infoLore));
    }
    
    /**
     * Set up navigation buttons
     * @param market The territorial market
     */
    private void setupNavigationButtons(TerritorialMarketManager.TerritorialMarket market) {
        // Previous page button
        List<String> prevLore = new ArrayList<>();
        prevLore.add(plugin.getMessageManager().getMessage("territorial.gui.prev_page_desc"));
        inventory.setItem(PREV_PAGE_SLOT, GUIManager.createGuiItem(
                currentPage > 0 ? Material.ARROW : Material.BARRIER,
                plugin.getMessageManager().getMessage("territorial.gui.prev_page"),
                prevLore));
        
        // Next page button
        List<String> nextLore = new ArrayList<>();
        nextLore.add(plugin.getMessageManager().getMessage("territorial.gui.next_page_desc"));
        inventory.setItem(NEXT_PAGE_SLOT, GUIManager.createGuiItem(
                currentPage < totalPages - 1 ? Material.ARROW : Material.BARRIER,
                plugin.getMessageManager().getMessage("territorial.gui.next_page"),
                nextLore));
        
        // Sell item button (only for market owner)
        if (market.getOwnerId().equals(player.getUniqueId())) {
            List<String> sellLore = new ArrayList<>();
            sellLore.add(plugin.getMessageManager().getMessage("territorial.gui.sell_desc"));
            inventory.setItem(SELL_SLOT, GUIManager.createGuiItem(
                    Material.EMERALD,
                    plugin.getMessageManager().getMessage("territorial.gui.sell"),
                    sellLore));
            
            // Upgrade market button (only for market owner)
            TerritorialMarketManager.TerritorialMarketLevel nextLevel = 
                    plugin.getTerritorialMarketManager().getMarketLevel(market.getLevel() + 1);
            
            if (nextLevel != null) {
                List<String> upgradeLore = new ArrayList<>();
                upgradeLore.add(plugin.getMessageManager().getMessage("territorial.gui.upgrade_desc"));
                upgradeLore.add(plugin.getMessageManager().getMessage("territorial.gui.upgrade_cost", 
                        Map.of("cost", plugin.getCurrencyManager().formatCurrency(nextLevel.getUpgradeCost()))));
                upgradeLore.add(plugin.getMessageManager().getMessage("territorial.gui.upgrade_max_listings", 
                        Map.of("max", String.valueOf(nextLevel.getMaxSlots()))));
                upgradeLore.add(plugin.getMessageManager().getMessage("territorial.gui.upgrade_tax_rate", 
                        Map.of("rate", String.format("%.1f%%", nextLevel.getTaxRate() * 100))));
                
                inventory.setItem(UPGRADE_SLOT, GUIManager.createGuiItem(
                        Material.EXPERIENCE_BOTTLE,
                        plugin.getMessageManager().getMessage("territorial.gui.upgrade"),
                        upgradeLore));
            }
        }
        
        // Back to market button
        List<String> backLore = new ArrayList<>();
        backLore.add(plugin.getMessageManager().getMessage("territorial.gui.back_desc"));
        inventory.setItem(BACK_TO_MARKET_SLOT, GUIManager.createGuiItem(
                Material.BARRIER,
                plugin.getMessageManager().getMessage("territorial.gui.back"),
                backLore));
    }
    
    /**
     * Display territorial market listings
     * @param market The territorial market
     */
    private void displayListings(TerritorialMarketManager.TerritorialMarket market) {
        // Clear existing listings from GUI slots and our tracking map
        for (int guiSlot : LISTING_SLOTS) {
            inventory.setItem(guiSlot, null);
        }
        guiSlotToMarketSlot.clear();

        Map<Integer, TerritorialMarketManager.TerritorialListing> allMarketListings = market.getListings();
        if (allMarketListings == null || allMarketListings.isEmpty()) {
            totalPages = 1;
            currentPage = 0;
            // Optionally, display a message in the GUI that there are no listings
            return;
        }

        // Create a list of entries to sort and paginate
        List<Map.Entry<Integer, TerritorialMarketManager.TerritorialListing>> sortedListings = new ArrayList<>(allMarketListings.entrySet());
        // Sort by market slot key for consistent display order
        sortedListings.sort(Map.Entry.comparingByKey());

        totalPages = (int) Math.ceil((double) sortedListings.size() / LISTING_SLOTS.length);
        if (totalPages < 1) totalPages = 1;
        if (currentPage >= totalPages) currentPage = totalPages - 1;
        if (currentPage < 0) currentPage = 0;

        int startIndex = currentPage * LISTING_SLOTS.length;
        int endIndex = Math.min(startIndex + LISTING_SLOTS.length, sortedListings.size());

        List<Map.Entry<Integer, TerritorialMarketManager.TerritorialListing>> listingsOnPage = sortedListings.subList(startIndex, endIndex);

        // Display listings for the current page
        for (int i = 0; i < listingsOnPage.size(); i++) {
            Map.Entry<Integer, TerritorialMarketManager.TerritorialListing> entry = listingsOnPage.get(i);
            TerritorialMarketManager.TerritorialListing listing = entry.getValue();
            int marketSlotKey = entry.getKey(); // This is the actual key in market.getListings()
            int guiDisplaySlot = LISTING_SLOTS[i]; // This is the GUI slot where the item will be shown

            ItemStack displayItem = listing.getItem().clone();
            ItemMeta meta = displayItem.getItemMeta();

            if (meta != null) {
                List<Component> loreComponents = new ArrayList<>();
                if (meta.hasLore()) {
                    List<Component> existingLore = meta.lore(); // new API to get List<Component>
                    if (existingLore != null) {
                        loreComponents.addAll(existingLore);
                    }
                }
                loreComponents.add(Component.empty()); // Adds an empty line, equivalent to lore.add("")

                String sellerName = Bukkit.getOfflinePlayer(listing.getSellerId()).getName();
                if (sellerName == null) sellerName = "Unknown";
                loreComponents.add(Component.text(plugin.getMessageManager().getMessage("territorial.gui.seller", Map.of("seller", sellerName))));

                String symbol = plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡");
                String currency = plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes");
                loreComponents.add(Component.text(plugin.getMessageManager().getMessage("territorial.gui.price",
                        Map.of("price", plugin.getCurrencyManager().formatCurrency(listing.getPrice()),
                              "currency", currency,
                              "symbol", symbol))));

                TerritorialMarketManager.TerritorialMarketLevel level = plugin.getTerritorialMarketManager().getMarketLevel(market.getLevel());
                if (level != null) {
                    double taxAmount = listing.getPrice() * level.getTaxRate();
                    loreComponents.add(Component.text(plugin.getMessageManager().getMessage("territorial.gui.tax",
                            Map.of("tax", plugin.getCurrencyManager().formatCurrency(taxAmount),
                                  "rate", String.format("%.1f%%", level.getTaxRate() * 100)))));
                }

                if (listing.getSellerId().equals(player.getUniqueId())) {
                    loreComponents.add(Component.text(plugin.getMessageManager().getMessage("territorial.gui.click_to_remove")));
                } else {
                    loreComponents.add(Component.text(plugin.getMessageManager().getMessage("territorial.gui.click_to_buy")));
                }
                meta.lore(loreComponents); // new API to set List<Component>
                displayItem.setItemMeta(meta);
            }
            inventory.setItem(guiDisplaySlot, displayItem);
            guiSlotToMarketSlot.put(guiDisplaySlot, marketSlotKey);
        }
    }
    
    @Override
    public Inventory getInventory() {
        return inventory;
    }
    
    @Override
    public void handleClick(int slot, ClickType clickType) {
        // Get the territorial market
        TerritorialMarketManager.TerritorialMarket market = plugin.getTerritorialMarketManager().getMarket(territoryId);
        
        if (market == null) {
            // Market not found, close the GUI
            player.closeInventory();
            return;
        }
        
        // Handle navigation buttons
        if (slot == PREV_PAGE_SLOT && currentPage > 0) {
            currentPage--;
            initializeGUI();
            return;
        }
        
        if (slot == NEXT_PAGE_SLOT && currentPage < totalPages - 1) {
            currentPage++;
            initializeGUI();
            return;
        }
        
        // Handle sell button (only for market owner)
        if (slot == SELL_SLOT && market.getOwnerId().equals(player.getUniqueId())) {
            // Close the GUI and prompt the player to use the sell command
            player.closeInventory();
            plugin.getMessageManager().sendMessage(player, "territorial.sell.prompt", 
                    Map.of("territory", market.getName()));
            return;
        }
        
        // Handle upgrade button (only for market owner)
        if (slot == UPGRADE_SLOT && market.getOwnerId().equals(player.getUniqueId())) {
            boolean success = plugin.getTerritorialMarketManager().upgradeMarket(player, territoryId);
            if (success) {
                initializeGUI();
            }
            return;
        }
        
        // Handle back to market button
        if (slot == BACK_TO_MARKET_SLOT) {
            player.closeInventory();
            plugin.getGUIManager().openMarketGUI(player);
            return;
        }
        
        // Handle clicking on a listing
        if (guiSlotToMarketSlot.containsKey(slot)) {
            int marketItemSlot = guiSlotToMarketSlot.get(slot);
            // Retrieve the market again to ensure its listings are current, though it might be redundant if initializeGUI() is always called after modifications.
            // TerritorialMarketManager.TerritorialMarket currentMarket = plugin.getTerritorialMarketManager().getMarket(territoryId);
            // if (currentMarket == null) return; // Market might have been removed
            TerritorialMarketManager.TerritorialListing listing = market.getListings().get(marketItemSlot);
            
            if (listing != null) {
                if (listing.getSellerId().equals(player.getUniqueId())) {
                    // Player clicked their own listing: Remove it
                    boolean success = plugin.getTerritorialMarketManager().removeListing(player, territoryId, marketItemSlot);
                    if (success) {
                        initializeGUI(); // Refresh GUI
                    }
                } else {
                    // Player clicked someone else's listing: Buy it
                    boolean success = plugin.getTerritorialMarketManager().buyListing(player, territoryId, marketItemSlot);
                    if (success) {
                        initializeGUI(); // Refresh GUI
                    }
                }
            }
        }
    }
    
    @Override
    public void handleClose() {
        // Nothing special to do when closing
    }
}
