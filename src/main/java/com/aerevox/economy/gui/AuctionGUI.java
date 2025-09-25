package com.aerevox.economy.gui;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.market.AuctionManager;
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
 * GUI for the auction system
 */
public class AuctionGUI implements GUIManager.GUI {

    private final AerevoxEconomy plugin;
    private final Player player;
    private final Inventory inventory;
    private final Map<Integer, UUID> slotToAuctionId;
    
    // Page system
    private int currentPage = 0;
    private int totalPages = 1;
    
    // View mode
    private enum ViewMode { ALL, MY_AUCTIONS, MY_BIDS }
    private ViewMode currentMode = ViewMode.ALL;
    
    // Constants for the auction GUI layout
    private static final int INVENTORY_SIZE = 54; // 6 rows
    private static final int[] AUCTION_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34
    };
    private static final int PREV_PAGE_SLOT = 45;
    private static final int NEXT_PAGE_SLOT = 53;
    private static final int CREATE_AUCTION_SLOT = 49;
    private static final int MY_AUCTIONS_SLOT = 47;
    private static final int MY_BIDS_SLOT = 48;
    private static final int ALL_AUCTIONS_SLOT = 50;
    private static final int BACK_TO_MARKET_SLOT = 51;
    
    public AuctionGUI(AerevoxEconomy plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
        this.inventory = Bukkit.createInventory(null, INVENTORY_SIZE, plugin.getMessageManager().getMessage("auction.gui.title"));
        this.slotToAuctionId = new HashMap<>();
        
        initializeGUI();
    }
    
    /**
     * Initialize the GUI with default items
     */
    private void initializeGUI() {
        // Clear existing auction items from display slots first
        for (int slot : AUCTION_SLOTS) {
            inventory.setItem(slot, null);
        }
        slotToAuctionId.clear();

        // Determine which auctions to show and calculate totalPages
        List<AuctionManager.Auction> auctionsToDisplayOnPage;
        List<AuctionManager.Auction> fullListOfAuctions;

        switch (currentMode) {
            case ALL:
                fullListOfAuctions = plugin.getAuctionManager().getAllAuctions();
                // Optionally, sort allActiveAuctions here, e.g., by time remaining or item name
                // java.util.Collections.sort(fullListOfAuctions, java.util.Comparator.comparingLong(AuctionManager.Auction::getEndTime));
                break;
            case MY_AUCTIONS:
                fullListOfAuctions = plugin.getAuctionManager().getPlayerAuctions(player.getUniqueId());
                break;
            case MY_BIDS:
                fullListOfAuctions = plugin.getAuctionManager().getAuctionsWithPlayerBids(player.getUniqueId());
                break;
            default:
                 fullListOfAuctions = new ArrayList<>();
        }

        this.totalPages = (int) Math.ceil((double) fullListOfAuctions.size() / AUCTION_SLOTS.length);
        if (this.totalPages < 1) this.totalPages = 1;
        
        // Adjust currentPage if it's out of new bounds (e.g., items were removed)
        if (this.currentPage >= this.totalPages) this.currentPage = this.totalPages - 1;
        if (this.currentPage < 0) this.currentPage = 0;

        int startIndex = this.currentPage * AUCTION_SLOTS.length;
        int endIndex = Math.min(startIndex + AUCTION_SLOTS.length, fullListOfAuctions.size());
        
        if (startIndex >= fullListOfAuctions.size() || startIndex > endIndex) { // Handle case where startIndex is out of bounds or list is empty
            auctionsToDisplayOnPage = new ArrayList<>();
        } else {
            auctionsToDisplayOnPage = fullListOfAuctions.subList(startIndex, endIndex);
        }

        // Set up the GUI layout (borders, static buttons)
        setupBorders();
        setupNavigationButtons(); // Now uses the correctly set totalPages and currentPage

        // Display the selected auctions for the current page
        displayAuctions(auctionsToDisplayOnPage);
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
        prevLore.add(plugin.getMessageManager().getMessage("auction.gui.prev_page_desc"));
        inventory.setItem(PREV_PAGE_SLOT, GUIManager.createGuiItem(
                currentPage > 0 ? Material.ARROW : Material.BARRIER,
                plugin.getMessageManager().getMessage("auction.gui.prev_page"),
                prevLore));
        
        // Next page button
        List<String> nextLore = new ArrayList<>();
        nextLore.add(plugin.getMessageManager().getMessage("auction.gui.next_page_desc"));
        inventory.setItem(NEXT_PAGE_SLOT, GUIManager.createGuiItem(
                currentPage < totalPages - 1 ? Material.ARROW : Material.BARRIER,
                plugin.getMessageManager().getMessage("auction.gui.next_page"),
                nextLore));
        
        // Create auction button
        List<String> createLore = new ArrayList<>();
        createLore.add(plugin.getMessageManager().getMessage("auction.gui.create_desc"));
        inventory.setItem(CREATE_AUCTION_SLOT, GUIManager.createGuiItem(
                Material.GOLD_BLOCK,
                plugin.getMessageManager().getMessage("auction.gui.create"),
                createLore));
        
        // My auctions button
        List<String> myAuctionsLore = new ArrayList<>();
        myAuctionsLore.add(plugin.getMessageManager().getMessage("auction.gui.my_auctions_desc"));
        inventory.setItem(MY_AUCTIONS_SLOT, GUIManager.createGuiItem(
                currentMode == ViewMode.MY_AUCTIONS ? Material.GOLD_INGOT : Material.IRON_INGOT,
                plugin.getMessageManager().getMessage("auction.gui.my_auctions"),
                myAuctionsLore));
        
        // My bids button
        List<String> myBidsLore = new ArrayList<>();
        myBidsLore.add(plugin.getMessageManager().getMessage("auction.gui.my_bids_desc"));
        inventory.setItem(MY_BIDS_SLOT, GUIManager.createGuiItem(
                currentMode == ViewMode.MY_BIDS ? Material.GOLD_INGOT : Material.IRON_INGOT,
                plugin.getMessageManager().getMessage("auction.gui.my_bids"),
                myBidsLore));
        
        // All auctions button
        List<String> allAuctionsLore = new ArrayList<>();
        allAuctionsLore.add(plugin.getMessageManager().getMessage("auction.gui.all_auctions_desc"));
        inventory.setItem(ALL_AUCTIONS_SLOT, GUIManager.createGuiItem(
                currentMode == ViewMode.ALL ? Material.GOLD_INGOT : Material.IRON_INGOT,
                plugin.getMessageManager().getMessage("auction.gui.all_auctions"),
                allAuctionsLore));
        
        // Back to market button
        List<String> backLore = new ArrayList<>();
        backLore.add(plugin.getMessageManager().getMessage("auction.gui.back_desc"));
        inventory.setItem(BACK_TO_MARKET_SLOT, GUIManager.createGuiItem(
                Material.BARRIER,
                plugin.getMessageManager().getMessage("auction.gui.back"),
                backLore));
    }
    
    
    
    
    
    
    
    /**
     * Display a list of auctions in the GUI
     * @param auctions List of auctions to display
     */
    private void displayAuctions(List<AuctionManager.Auction> auctions) {
        for (int i = 0; i < Math.min(auctions.size(), AUCTION_SLOTS.length); i++) {
            AuctionManager.Auction auction = auctions.get(i);
            int slot = AUCTION_SLOTS[i];
            
            // Create a copy of the item to display
            ItemStack displayItem = auction.getItem().clone();
            ItemMeta meta = displayItem.getItemMeta();
            
            if (meta != null) {
                // Add auction information to the lore
                List<String> lore = meta.hasLore() ? meta.getLore() : new ArrayList<>();
                if (lore == null) {
                    lore = new ArrayList<>();
                }
                
                lore.add("");
                
                // Add seller information
                String sellerName = Bukkit.getOfflinePlayer(auction.getSellerId()).getName();
                if (sellerName == null) sellerName = "Unknown";
                lore.add(plugin.getMessageManager().getMessage("auction.gui.seller", Map.of("seller", sellerName)));
                
                // Add current bid information
                String symbol = plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "u26a1");
                String currency = plugin.getConfigManager().getConfig().getString("currency.primary.name", "u00c9clats");
                
                if (auction.getHighestBidderId() != null && auction.getCurrentPrice() > 0) {
                    String bidderName = Bukkit.getOfflinePlayer(auction.getHighestBidderId()).getName();
                    if (bidderName == null) bidderName = "Unknown";
                    
                    lore.add(plugin.getMessageManager().getMessage("auction.gui.current_bid", 
                            Map.of("price", plugin.getCurrencyManager().formatCurrency(auction.getCurrentPrice()), 
                                  "currency", currency,
                                  "symbol", symbol,
                                  "bidder", bidderName)));
                } else {
                    lore.add(plugin.getMessageManager().getMessage("auction.gui.starting_bid", 
                            Map.of("price", plugin.getCurrencyManager().formatCurrency(auction.getStartingPrice()), 
                                  "currency", currency,
                                  "symbol", symbol)));
                }
                
                // Add time remaining
                long timeRemaining = auction.getEndTime() - System.currentTimeMillis();
                long hours = timeRemaining / 3600000;
                long minutes = (timeRemaining % 3600000) / 60000;
                
                lore.add(plugin.getMessageManager().getMessage("auction.gui.time_remaining", 
                        Map.of("hours", String.valueOf(hours), "minutes", String.valueOf(minutes))));
                
                // Add click to bid information
                if (auction.getSellerId().equals(player.getUniqueId())) {
                    lore.add(plugin.getMessageManager().getMessage("auction.gui.your_auction"));
                } else {
                    lore.add(plugin.getMessageManager().getMessage("auction.gui.click_to_bid"));
                }
                
                meta.setLore(lore);
                displayItem.setItemMeta(meta);
            }
            
            // Add the item to the inventory
            inventory.setItem(slot, displayItem);
            slotToAuctionId.put(slot, auction.getId());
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
            initializeGUI();
            return;
        }
        
        if (slot == NEXT_PAGE_SLOT && currentPage < totalPages - 1) {
            currentPage++;
            initializeGUI();
            return;
        }
        
        // Handle create auction button
        if (slot == CREATE_AUCTION_SLOT) {
            // Close the GUI and prompt the player to use the auction create command
            player.closeInventory();
            plugin.getMessageManager().sendMessage(player, "auction.create.prompt");
            return;
        }
        
        // Handle view mode buttons
        if (slot == MY_AUCTIONS_SLOT) {
            currentMode = ViewMode.MY_AUCTIONS;
            currentPage = 0;
            initializeGUI();
            return;
        }
        
        if (slot == MY_BIDS_SLOT) {
            currentMode = ViewMode.MY_BIDS;
            currentPage = 0;
            initializeGUI();
            return;
        }
        
        if (slot == ALL_AUCTIONS_SLOT) {
            currentMode = ViewMode.ALL;
            currentPage = 0;
            initializeGUI();
            return;
        }
        
        // Handle back to market button
        if (slot == BACK_TO_MARKET_SLOT) {
            player.closeInventory();
            plugin.getGUIManager().openMarketGUI(player);
            return;
        }
        
        // Handle clicking on an auction
        if (slotToAuctionId.containsKey(slot)) {
            UUID auctionId = slotToAuctionId.get(slot);
            AuctionManager.Auction auction = plugin.getAuctionManager().getAuction(auctionId);
            
            if (auction != null) {
                // Don't allow bidding on own auctions
                if (auction.getSellerId().equals(player.getUniqueId())) {
                    plugin.getMessageManager().sendMessage(player, "auction.bid.own_auction");
                    return;
                }
                
                // Close the GUI and prompt the player to use the auction bid command
                player.closeInventory();
                
                // Calculate minimum bid
                double minBid;
                if (auction.getHighestBidderId() != null && auction.getCurrentPrice() > 0) {
                    // If there's an existing bid, the next bid should be higher.
                    // Suggesting 10% more than the current price.
                    minBid = auction.getCurrentPrice() * 1.1;
                } else {
                    // If no bids yet, the bid must be at least the starting price.
                    minBid = auction.getStartingPrice();
                }
                // Ensure minBid is at least a very small positive value if starting price was 0 or less.
                if (minBid <= 0) {
                    // This could be configurable or based on currency's smallest denomination.
                    minBid = 0.01; 
                }
                
                Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
                placeholders.put("id", auctionId.toString());
                placeholders.put("min_bid", plugin.getCurrencyManager().formatCurrency(minBid));
                
                plugin.getMessageManager().sendMessage(player, "auction.bid.prompt", placeholders);
            }
        }
    }
    
    @Override
    public void handleClose() {
        // Nothing special to do when closing
    }
}
