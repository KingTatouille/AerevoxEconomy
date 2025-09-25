package com.aerevox.economy.gui;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.market.WanderingMerchantManager;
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
 * GUI for the wandering merchant
 */
public class WanderingMerchantGUI implements GUIManager.GUI {

    private final AerevoxEconomy plugin;
    private final Player player;
    private final Inventory inventory;
    private final Map<Integer, UUID> slotToOfferId;
    
    // Constants for the merchant GUI layout
    private static final int INVENTORY_SIZE = 54; // 6 rows
    private static final int[] OFFER_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    };
    
    public WanderingMerchantGUI(AerevoxEconomy plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
        this.inventory = Bukkit.createInventory(null, INVENTORY_SIZE, plugin.getMessageManager().getMessage("merchant.gui.title"));
        this.slotToOfferId = new HashMap<>();
        
        initializeGUI();
    }
    
    /**
     * Initialize the GUI with default items
     */
    private void initializeGUI() {
        WanderingMerchantManager merchantManager = plugin.getWanderingMerchantManager();
        
        // Check if merchant is present
        if (!merchantManager.isPresent()) {
            // Merchant is not present, display a message
            setupBorders();
            
            List<String> lore = new ArrayList<>();
            lore.add(plugin.getMessageManager().getMessage("merchant.gui.not_present"));
            inventory.setItem(22, GUIManager.createGuiItem(Material.BARRIER, 
                    plugin.getMessageManager().getMessage("merchant.gui.not_present_title"), lore));
            
            return;
        }
        
        // Set up the GUI layout
        setupBorders();
        
        // Add merchant information
        List<String> infoLore = new ArrayList<>();
        long timeUntilDeparture = merchantManager.getTimeUntilDeparture();
        long hours = timeUntilDeparture / 3600000;
        long minutes = (timeUntilDeparture % 3600000) / 60000;
        
        infoLore.add(plugin.getMessageManager().getMessage("merchant.gui.info"));
        infoLore.add(plugin.getMessageManager().getMessage("merchant.gui.departure", 
                Map.of("hours", String.valueOf(hours), "minutes", String.valueOf(minutes))));
        
        inventory.setItem(4, GUIManager.createGuiItem(Material.CLOCK, 
                plugin.getMessageManager().getMessage("merchant.gui.merchant_info"), infoLore));
        
        // Display offers
        displayOffers(merchantManager);
    }
    
    /**
     * Set up the borders of the GUI
     */
    private void setupBorders() {
        ItemStack border = GUIManager.createGuiItem(Material.GRAY_STAINED_GLASS_PANE, " ", new ArrayList<>());
        
        // Top and bottom rows
        for (int i = 0; i < 9; i++) {
            inventory.setItem(i, border);
            inventory.setItem(45 + i, border);
        }
        
        // Side borders
        for (int i = 1; i < 5; i++) {
            inventory.setItem(i * 9, border);
            inventory.setItem(i * 9 + 8, border);
        }
    }
    
    /**
     * Display the merchant offers
     * @param merchantManager Merchant manager to get offers from
     */
    private void displayOffers(WanderingMerchantManager merchantManager) {
        Map<UUID, WanderingMerchantManager.MerchantOffer> offers = merchantManager.getOffers();
        int offerIndex = 0;
        
        for (Map.Entry<UUID, WanderingMerchantManager.MerchantOffer> entry : offers.entrySet()) {
            if (offerIndex >= OFFER_SLOTS.length) {
                break; // No more slots available
            }
            
            UUID offerId = entry.getKey();
            WanderingMerchantManager.MerchantOffer offer = entry.getValue();
            
            // Create a copy of the item to display
            ItemStack displayItem = offer.getItem().clone();
            ItemMeta meta = displayItem.getItemMeta();
            
            if (meta != null) {
                // Add price and other information to the lore
                List<String> lore = meta.hasLore() ? meta.getLore() : new ArrayList<>();
                if (lore == null) {
                    lore = new ArrayList<>();
                }
                
                lore.add("");
                
                // Add price information
                if (offer.isPremium()) {
                    String symbol = plugin.getConfigManager().getConfig().getString("currency.premium.symbol", "💎");
                    String currency = plugin.getConfigManager().getConfig().getString("currency.premium.name", "Gemmes");
                    lore.add(plugin.getMessageManager().getMessage("merchant.gui.premium_price", 
                            Map.of("price", String.valueOf(offer.getPrice()), 
                                  "currency", currency,
                                  "symbol", symbol)));
                } else {
                    String symbol = plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡");
                    String currency = plugin.getConfigManager().getConfig().getString("currency.primary.name", "Drachmes");
                    lore.add(plugin.getMessageManager().getMessage("merchant.gui.price", 
                            Map.of("price", plugin.getCurrencyManager().formatCurrency(offer.getPrice()), 
                                  "currency", currency,
                                  "symbol", symbol)));
                }
                
                // Add stock information
                lore.add(plugin.getMessageManager().getMessage("merchant.gui.stock", 
                        Map.of("stock", String.valueOf(offer.getStock()))));
                
                // Add click to buy information
                lore.add(plugin.getMessageManager().getMessage("merchant.gui.click_to_buy"));
                
                meta.setLore(lore);
                displayItem.setItemMeta(meta);
            }
            
            // Add the item to the inventory
            int slot = OFFER_SLOTS[offerIndex++];
            inventory.setItem(slot, displayItem);
            slotToOfferId.put(slot, offerId);
        }
    }
    
    @Override
    public Inventory getInventory() {
        return inventory;
    }
    
    @Override
    public void handleClick(int slot, ClickType clickType) {
        // Check if the clicked slot contains an offer
        if (slotToOfferId.containsKey(slot)) {
            UUID offerId = slotToOfferId.get(slot);
            
            // Attempt to buy the offer
            boolean success = plugin.getWanderingMerchantManager().buyOffer(player, offerId);
            
            if (success) {
                // Refresh the GUI to update stock
                initializeGUI();
            }
        }
    }
    
    @Override
    public void handleClose() {
        // Nothing special to do when closing
    }
}
