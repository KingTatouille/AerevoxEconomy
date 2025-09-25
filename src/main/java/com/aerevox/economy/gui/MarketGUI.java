package com.aerevox.economy.gui;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.market.MarketManager;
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

/**
 * GUI for the main market system
 */
public class MarketGUI implements GUIManager.GUI {

    private final AerevoxEconomy plugin;
    private final Player player;
    private final Inventory inventory;
    private final Map<Integer, UUID> slotToListingId;
    
    // Page system
    private int currentPage = 0;
    private int totalPages = 1;
    
    // Constants for the market GUI layout
    private static final int INVENTORY_SIZE = 54; // 6 rows
    private static final int[] LISTING_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34
    };
    private static final int PREV_PAGE_SLOT = 45;
    private static final int NEXT_PAGE_SLOT = 53;
    private static final int SELL_SLOT = 49;
    private static final int MY_LISTINGS_SLOT = 48;
    private static final int AUCTION_SLOT = 50;
    
    public MarketGUI(AerevoxEconomy plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
        this.inventory = Bukkit.createInventory(null, INVENTORY_SIZE, plugin.getMessageManager().getMessage("market.gui.title"));
        this.slotToListingId = new HashMap<>();
        
        initializeGUI();
    }
    
    /**
     * Initialize the GUI with default items
     */
    private void initializeGUI() {
        // Set up the GUI layout
        setupBorders();
        
        // Add navigation buttons
        setupNavigationButtons();
        
        // Display listings
        displayListings();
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
     * Set up navigation buttons
     */
    private void setupNavigationButtons() {
        // Previous page button
        List<String> prevLore = new ArrayList<>();
        prevLore.add(plugin.getMessageManager().getMessage("market.gui.prev_page_desc"));
        inventory.setItem(PREV_PAGE_SLOT, GUIManager.createGuiItem(
                currentPage > 0 ? Material.ARROW : Material.BARRIER,
                plugin.getMessageManager().getMessage("market.gui.prev_page"),
                prevLore));
        
        // Next page button
        List<String> nextLore = new ArrayList<>();
        nextLore.add(plugin.getMessageManager().getMessage("market.gui.next_page_desc"));
        inventory.setItem(NEXT_PAGE_SLOT, GUIManager.createGuiItem(
                currentPage < totalPages - 1 ? Material.ARROW : Material.BARRIER,
                plugin.getMessageManager().getMessage("market.gui.next_page"),
                nextLore));
        
        // Sell item button
        List<String> sellLore = new ArrayList<>();
        sellLore.add(plugin.getMessageManager().getMessage("market.gui.sell_desc"));
        inventory.setItem(SELL_SLOT, GUIManager.createGuiItem(
                Material.EMERALD,
                plugin.getMessageManager().getMessage("market.gui.sell"),
                sellLore));
        
        // My listings button
        List<String> myListingsLore = new ArrayList<>();
        myListingsLore.add(plugin.getMessageManager().getMessage("market.gui.my_listings_desc"));
        inventory.setItem(MY_LISTINGS_SLOT, GUIManager.createGuiItem(
                Material.CHEST,
                plugin.getMessageManager().getMessage("market.gui.my_listings"),
                myListingsLore));
        
        // Auction button
        List<String> auctionLore = new ArrayList<>();
        auctionLore.add(plugin.getMessageManager().getMessage("market.gui.auction_desc"));
        inventory.setItem(AUCTION_SLOT, GUIManager.createGuiItem(
                Material.GOLD_INGOT,
                plugin.getMessageManager().getMessage("market.gui.auction"),
                auctionLore));
    }
    
    /**
     * Display market listings
     */
    private void displayListings() {
        // Clear existing listings
        for (int slot : LISTING_SLOTS) {
            inventory.setItem(slot, null);
        }
        slotToListingId.clear();

        // Get total number of listings and calculate total pages
        int totalListings = plugin.getMarketManager().getTotalListings();
        this.totalPages = (int) Math.ceil((double) totalListings / LISTING_SLOTS.length);
        if (this.totalPages == 0) {
            this.totalPages = 1;
        }
        // Ensure currentPage is within valid bounds
        if (currentPage >= totalPages) {
            currentPage = totalPages -1;
        }
        if (currentPage < 0) {
            currentPage = 0;
        }

        // Get listings for the current page
        List<MarketManager.MarketListing> listings = plugin.getMarketManager().getListings(currentPage, LISTING_SLOTS.length);

        // Display listings
        for (int i = 0; i < listings.size(); i++) {
            if (i >= LISTING_SLOTS.length) break; // Should not happen if getListings respects pageSize
            
            MarketManager.MarketListing listing = listings.get(i);
            int slot = LISTING_SLOTS[i];
            
            // Create a copy of the item to display
            ItemStack displayItem = listing.getItem().clone();
            ItemMeta meta = displayItem.getItemMeta();
            
            if (meta != null) {
                // Add price and seller information to the lore
                List<String> lore = meta.hasLore() ? meta.getLore() : new ArrayList<>();
                if (lore == null) {
                    lore = new ArrayList<>();
                }
                
                lore.add("");
                
                // Add seller information
                String sellerName = Bukkit.getOfflinePlayer(listing.getSellerId()).getName();
                if (sellerName == null) sellerName = "Unknown";
                lore.add(plugin.getMessageManager().getMessage("market.gui.seller", Map.of("seller", sellerName)));
                
                // Add price information
                String symbol = plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1");
                String currency = plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats");
                lore.add(plugin.getMessageManager().getMessage("market.gui.price", 
                        Map.of("price", plugin.getCurrencyManager().formatCurrency(listing.getPrice()), 
                              "currency", currency,
                              "symbol", symbol)));
                
                // Add click to buy information
                lore.add(plugin.getMessageManager().getMessage("market.gui.click_to_buy"));
                
                meta.setLore(lore);
                displayItem.setItemMeta(meta);
            }
            
            // Add the item to the inventory
            inventory.setItem(slot, displayItem);
            slotToListingId.put(slot, listing.getId());
        }
        
        // Update navigation buttons
        setupNavigationButtons();
    }
    
    /**
     * Display the player's own listings
     */
    private void displayMyListings() {
        // Clear existing listings
        for (int slot : LISTING_SLOTS) {
            inventory.setItem(slot, null);
        }
        slotToListingId.clear();
        
        // Get player's listings
        List<MarketManager.MarketListing> listings = plugin.getMarketManager().getPlayerListings(player.getUniqueId());
        
        // Display listings
        for (int i = 0; i < Math.min(listings.size(), LISTING_SLOTS.length); i++) {
            MarketManager.MarketListing listing = listings.get(i);
            int slot = LISTING_SLOTS[i];
            
            // Create a copy of the item to display
            ItemStack displayItem = listing.getItem().clone();
            ItemMeta meta = displayItem.getItemMeta();
            
            if (meta != null) {
                // Add price and seller information to the lore
                List<String> lore = meta.hasLore() ? meta.getLore() : new ArrayList<>();
                if (lore == null) {
                    lore = new ArrayList<>();
                }
                
                lore.add("");
                
                // Add price information
                String symbol = plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1");
                String currency = plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats");
                lore.add(plugin.getMessageManager().getMessage("market.gui.price", 
                        Map.of("price", plugin.getCurrencyManager().formatCurrency(listing.getPrice()), 
                              "currency", currency,
                              "symbol", symbol)));
                
                // Add click to cancel information
                lore.add(plugin.getMessageManager().getMessage("market.gui.click_to_cancel"));
                
                meta.setLore(lore);
                displayItem.setItemMeta(meta);
            }
            
            // Add the item to the inventory
            inventory.setItem(slot, displayItem);
            slotToListingId.put(slot, listing.getId());
        }
    }
    
    @Override
    public Inventory getInventory() {
        return inventory;
    }
    
    @Override
    public void handleClick(int slot, ClickType clickType) {
        // Handle navigation buttons
        if (slot == PREV_PAGE_SLOT && currentPage > 0) {
            currentPage--;
            displayListings();
            return;
        }
        
        if (slot == NEXT_PAGE_SLOT && currentPage < totalPages - 1) {
            currentPage++;
            displayListings();
            return;
        }
        
        // Handle sell button
        if (slot == SELL_SLOT) {
            // Close the GUI and prompt the player to use the sell command
            player.closeInventory();
            plugin.getMessageManager().sendMessage(player, "market.sell.prompt");
            return;
        }
        
        // Handle my listings button
        if (slot == MY_LISTINGS_SLOT) {
            displayMyListings();
            return;
        }
        
        // Handle auction button
        if (slot == AUCTION_SLOT) {
            player.closeInventory();
            plugin.getGUIManager().openAuctionGUI(player);
            return;
        }
        
        // Handle clicking on a listing
        if (slotToListingId.containsKey(slot)) {
            UUID listingId = slotToListingId.get(slot);
            
            // Check if we're in my listings view
            MarketManager.MarketListing listing = plugin.getMarketManager().getListing(listingId);
            if (listing != null && listing.getSellerId().equals(player.getUniqueId())) {
                // Cancel the listing
                boolean success = plugin.getMarketManager().cancelListing(player, listingId);
                if (success) {
                    displayMyListings();
                }
            } else {
                // Buy the listing
                boolean success = plugin.getMarketManager().purchaseListing(player, listingId);
                if (success) {
                    displayListings();
                }
            }
        }
    }
    
    @Override
    public void handleClose() {
        // Nothing special to do when closing
    }
}
