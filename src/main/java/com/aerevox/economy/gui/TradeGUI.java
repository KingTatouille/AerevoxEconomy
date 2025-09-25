package com.aerevox.economy.gui;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.market.TradeManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * GUI for player-to-player trading
 */
public class TradeGUI implements GUIManager.GUI {

    private final AerevoxEconomy plugin;
    private final Player player;
    private final UUID tradeId;
    private final Inventory inventory;
    
    // Constants for the trade GUI layout
    private static final int INVENTORY_SIZE = 54; // 6 rows
    private static final int[] PLAYER1_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int[] PLAYER2_SLOTS = {14, 15, 16, 23, 24, 25, 32, 33, 34};
    private static final int PLAYER1_CONFIRM_SLOT = 38;
    private static final int PLAYER2_CONFIRM_SLOT = 42;
    private static final int CANCEL_SLOT = 49;
    
    public TradeGUI(AerevoxEconomy plugin, Player player, UUID tradeId) {
        this.plugin = plugin;
        this.player = player;
        this.tradeId = tradeId;
        this.inventory = Bukkit.createInventory(null, INVENTORY_SIZE, plugin.getMessageManager().getMessage("trade.gui.title"));
        
        initializeGUI();
    }
    
    /**
     * Initialize the GUI with default items
     */
    private void initializeGUI() {
        // Get the trade
        TradeManager.Trade trade = plugin.getTradeManager().getTrade(tradeId);
        if (trade == null) {
            // Trade not found, close the GUI
            player.closeInventory();
            return;
        }
        
        // Get the other player
        UUID otherPlayerId = trade.getPlayer1Id().equals(player.getUniqueId()) ? trade.getPlayer2Id() : trade.getPlayer1Id();
        Player otherPlayer = Bukkit.getPlayer(otherPlayerId);
        String otherPlayerName = otherPlayer != null ? otherPlayer.getName() : "Unknown";
        
        // Set up the GUI layout
        setupBorders();
        
        // Set up player names
        List<String> yourLore = new ArrayList<>();
        yourLore.add(plugin.getMessageManager().getMessage("trade.gui.your_items"));
        inventory.setItem(1, GUIManager.createGuiItem(Material.PLAYER_HEAD, player.getName(), yourLore));
        
        List<String> otherLore = new ArrayList<>();
        otherLore.add(plugin.getMessageManager().getMessage("trade.gui.their_items"));
        inventory.setItem(7, GUIManager.createGuiItem(Material.PLAYER_HEAD, otherPlayerName, otherLore));
        
        // Set up confirm buttons
        boolean isPlayer1 = trade.getPlayer1Id().equals(player.getUniqueId());
        boolean playerConfirmed = isPlayer1 ? trade.isPlayer1Confirmed() : trade.isPlayer2Confirmed();
        boolean otherConfirmed = isPlayer1 ? trade.isPlayer2Confirmed() : trade.isPlayer1Confirmed();
        
        // Your confirm button
        List<String> confirmLore = new ArrayList<>();
        confirmLore.add(playerConfirmed ? 
                plugin.getMessageManager().getMessage("trade.gui.confirmed") : 
                plugin.getMessageManager().getMessage("trade.gui.click_to_confirm"));
        Material confirmMaterial = playerConfirmed ? Material.LIME_WOOL : Material.WHITE_WOOL;
        inventory.setItem(isPlayer1 ? PLAYER1_CONFIRM_SLOT : PLAYER2_CONFIRM_SLOT, 
                GUIManager.createGuiItem(confirmMaterial, plugin.getMessageManager().getMessage("trade.gui.confirm"), confirmLore));
        
        // Other player's confirm button
        List<String> otherConfirmLore = new ArrayList<>();
        otherConfirmLore.add(otherConfirmed ? 
                plugin.getMessageManager().getMessage("trade.gui.confirmed") : 
                plugin.getMessageManager().getMessage("trade.gui.waiting_confirmation"));
        Material otherConfirmMaterial = otherConfirmed ? Material.LIME_WOOL : Material.WHITE_WOOL;
        inventory.setItem(isPlayer1 ? PLAYER2_CONFIRM_SLOT : PLAYER1_CONFIRM_SLOT, 
                GUIManager.createGuiItem(otherConfirmMaterial, plugin.getMessageManager().getMessage("trade.gui.other_confirm"), otherConfirmLore));
        
        // Cancel button
        List<String> cancelLore = new ArrayList<>();
        cancelLore.add(plugin.getMessageManager().getMessage("trade.gui.cancel_description"));
        inventory.setItem(CANCEL_SLOT, GUIManager.createGuiItem(Material.BARRIER, plugin.getMessageManager().getMessage("trade.gui.cancel"), cancelLore));
        
        // Display items
        displayItems(trade, isPlayer1);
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
        
        // Middle divider
        for (int i = 0; i < 6; i++) {
            inventory.setItem(i * 9 + 4, border);
        }
        
        // Side borders
        for (int i = 1; i < 5; i++) {
            inventory.setItem(i * 9, border);
            inventory.setItem(i * 9 + 8, border);
        }
    }
    
    /**
     * Display the items in the trade
     * @param trade Trade to display items for
     * @param isPlayer1 Whether the current player is player 1
     */
    private void displayItems(TradeManager.Trade trade, boolean isPlayer1) {
        // Display player 1 items
        List<ItemStack> player1Items = trade.getPlayer1Items();
        for (int i = 0; i < Math.min(player1Items.size(), PLAYER1_SLOTS.length); i++) {
            inventory.setItem(PLAYER1_SLOTS[i], player1Items.get(i));
        }
        
        // Display player 2 items
        List<ItemStack> player2Items = trade.getPlayer2Items();
        for (int i = 0; i < Math.min(player2Items.size(), PLAYER2_SLOTS.length); i++) {
            inventory.setItem(PLAYER2_SLOTS[i], player2Items.get(i));
        }
    }
    
    @Override
    public Inventory getInventory() {
        return inventory;
    }
    
    @Override
    public void handleClick(int slot, ClickType clickType) {
        // Get the trade
        TradeManager.Trade trade = plugin.getTradeManager().getTrade(tradeId);
        if (trade == null) {
            // Trade not found, close the GUI
            player.closeInventory();
            return;
        }
        
        boolean isPlayer1 = trade.getPlayer1Id().equals(player.getUniqueId());
        
        // Handle confirm button
        if ((isPlayer1 && slot == PLAYER1_CONFIRM_SLOT) || (!isPlayer1 && slot == PLAYER2_CONFIRM_SLOT)) {
            plugin.getTradeManager().confirmTrade(player);
            initializeGUI(); // Refresh the GUI
            return;
        }
        
        // Handle cancel button
        if (slot == CANCEL_SLOT) {
            plugin.getTradeManager().cancelTrade(player);
            player.closeInventory();
            return;
        }
        
        // Handle clicking on own items (to remove them)
        int[] playerSlots = isPlayer1 ? PLAYER1_SLOTS : PLAYER2_SLOTS;
        for (int i = 0; i < playerSlots.length; i++) {
            if (slot == playerSlots[i]) {
                // Find the index of the item in the trade
                List<ItemStack> playerItems = isPlayer1 ? trade.getPlayer1Items() : trade.getPlayer2Items();
                if (i < playerItems.size()) {
                    // Remove the item from the trade
                    plugin.getTradeManager().removeItemFromTrade(player, i);
                    initializeGUI(); // Refresh the GUI
                }
                return;
            }
        }
    }
    
    @Override
    public void handleClose() {
        // Nothing special to do when closing
    }
}
