package com.aerevox.economy.gui;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages GUI interfaces for the economy plugin
 */
public class GUIManager implements Listener {

    private final AerevoxEconomy plugin;
    private final Map<UUID, GUI> openGUIs;
    
    public GUIManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.openGUIs = new HashMap<>();
        
        // Register events
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }
    
    /**
     * Open a market GUI for a player
     * @param player Player to open GUI for
     */
    public void openMarketGUI(Player player) {
        MarketGUI gui = new MarketGUI(plugin, player);
        openGUI(player, gui);
    }
    
    /**
     * Open a trade GUI for a player
     * @param player Player to open GUI for
     * @param tradeId Trade ID
     */
    public void openTradeGUI(Player player, UUID tradeId) {
        TradeGUI gui = new TradeGUI(plugin, player, tradeId);
        openGUI(player, gui);
    }
    
    /**
     * Open an auction GUI for a player
     * @param player Player to open GUI for
     */
    public void openAuctionGUI(Player player) {
        AuctionGUI gui = new AuctionGUI(plugin, player);
        openGUI(player, gui);
    }
    
    /**
     * Open a territorial market GUI for a player
     * @param player Player to open GUI for
     * @param territoryId Territory ID
     */
    public void openTerritorialMarketGUI(Player player, UUID territoryId) {
        TerritorialMarketGUI gui = new TerritorialMarketGUI(plugin, player, territoryId);
        openGUI(player, gui);
    }
    
    /**
     * Open a wandering merchant GUI for a player
     * @param player Player to open GUI for
     */
    public void openWanderingMerchantGUI(Player player) {
        WanderingMerchantGUI gui = new WanderingMerchantGUI(plugin, player);
        openGUI(player, gui);
    }
    
    /**
     * Open a GUI for a player
     * @param player Player to open GUI for
     * @param gui GUI to open
     */
    private void openGUI(Player player, GUI gui) {
        // Close any open GUI first
        if (openGUIs.containsKey(player.getUniqueId())) {
            player.closeInventory();
        }
        
        // Open the new GUI
        player.openInventory(gui.getInventory());
        openGUIs.put(player.getUniqueId(), gui);
    }
    
    /**
     * Handle inventory click events
     */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getWhoClicked();
        UUID playerId = player.getUniqueId();
        
        if (!openGUIs.containsKey(playerId)) {
            return;
        }
        
        // Get the GUI and handle the click
        GUI gui = openGUIs.get(playerId);
        if (event.getClickedInventory() != null && event.getClickedInventory().equals(gui.getInventory())) {
            event.setCancelled(true);
            gui.handleClick(event.getSlot(), event.getClick());
        }
    }
    
    /**
     * Handle inventory close events
     */
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getPlayer();
        UUID playerId = player.getUniqueId();
        
        if (!openGUIs.containsKey(playerId)) {
            return;
        }
        
        // Get the GUI and handle the close
        GUI gui = openGUIs.get(playerId);
        gui.handleClose();
        openGUIs.remove(playerId);
    }
    
    /**
     * Create an item stack for a GUI button
     * @param material Material for the item
     * @param name Display name for the item
     * @param lore Lore for the item
     * @return ItemStack for the button
     */
    public static ItemStack createGuiItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        
        return item;
    }
    
    /**
     * Base interface for all GUIs
     */
    public interface GUI {
        /**
         * Get the inventory for this GUI
         * @return Inventory
         */
        Inventory getInventory();
        
        /**
         * Handle a click in the GUI
         * @param slot Slot that was clicked
         * @param clickType Type of click
         */
        void handleClick(int slot, org.bukkit.event.inventory.ClickType clickType);
        
        /**
         * Handle closing the GUI
         */
        void handleClose();
    }
}
