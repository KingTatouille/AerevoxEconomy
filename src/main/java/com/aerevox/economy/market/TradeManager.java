package com.aerevox.economy.market;

import com.aerevox.economy.AerevoxEconomy;
import com.aerevox.economy.utils.MessageManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TradeManager {

    private final AerevoxEconomy plugin;
    private final Map<UUID, TradeRequest> pendingRequests;
    private final Map<UUID, Trade> activeTrades;
    
    public TradeManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.pendingRequests = new HashMap<>();
        this.activeTrades = new HashMap<>();
    }
    
    /**
     * Save all trade data
     * This method is called during plugin shutdown
     */
    public void saveAllData() {
        // Currently trades are not persistent between server restarts
        // Return all items to players for active trades
        for (Trade trade : activeTrades.values()) {
            returnItems(trade);
        }
        
        // Clear all pending requests and active trades
        pendingRequests.clear();
        activeTrades.clear();
    }
    
    /**
     * Send a trade request to another player
     * @param sender Player sending the request
     * @param receiver Player receiving the request
     * @return true if request was sent, false otherwise
     */
    public boolean sendTradeRequest(Player sender, Player receiver) {
        // Check if sender already has a pending request to this player
        if (pendingRequests.containsKey(sender.getUniqueId()) && 
                pendingRequests.get(sender.getUniqueId()).getReceiverId().equals(receiver.getUniqueId())) {
            plugin.getMessageManager().sendMessage(sender, "&cVous avez déjà envoyé une demande de troc à ce joueur.");
            return false;
        }
        
        // Check if sender is already in a trade
        if (activeTrades.containsKey(sender.getUniqueId())) {
            plugin.getMessageManager().sendMessage(sender, "&cVous êtes déjà en train de troquer avec quelqu'un.");
            return false;
        }
        
        // Check if receiver is already in a trade
        if (activeTrades.containsKey(receiver.getUniqueId())) {
            plugin.getMessageManager().sendMessage(sender, "&cCe joueur est déjà en train de troquer avec quelqu'un.");
            return false;
        }
        
        // Create the trade request
        TradeRequest request = new TradeRequest(sender.getUniqueId(), receiver.getUniqueId(), System.currentTimeMillis());
        pendingRequests.put(sender.getUniqueId(), request);
        
        // Notify sender
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("player", receiver.getName());
        plugin.getMessageManager().sendMessage(sender, "market.trade.request_sent", placeholders);
        
        // Notify receiver
        placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("player", sender.getName());
        plugin.getMessageManager().sendMessage(receiver, "market.trade.request_received", placeholders);
        
        // Expire the request after 60 seconds
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (pendingRequests.containsKey(sender.getUniqueId()) && 
                    pendingRequests.get(sender.getUniqueId()).equals(request)) {
                pendingRequests.remove(sender.getUniqueId());
                
                // Notify sender if online
                Player senderPlayer = plugin.getServer().getPlayer(sender.getUniqueId());
                if (senderPlayer != null && senderPlayer.isOnline()) {
                    plugin.getMessageManager().sendMessage(senderPlayer, "&cVotre demande de troc a expiré.");
                }
            }
        }, 1200); // 60 seconds * 20 ticks
        
        return true;
    }
    
    /**
     * Accept a trade request
     * @param receiver Player accepting the request
     * @param sender Player who sent the request
     * @return true if request was accepted, false otherwise
     */
    public boolean acceptTradeRequest(Player receiver, Player sender) {
        // Check if there is a pending request from sender to receiver
        if (!pendingRequests.containsKey(sender.getUniqueId()) || 
                !pendingRequests.get(sender.getUniqueId()).getReceiverId().equals(receiver.getUniqueId())) {
            plugin.getMessageManager().sendMessage(receiver, "&cVous n'avez pas de demande de troc de ce joueur.");
            return false;
        }
        
        // Check if either player is already in a trade
        if (activeTrades.containsKey(sender.getUniqueId()) || activeTrades.containsKey(receiver.getUniqueId())) {
            plugin.getMessageManager().sendMessage(receiver, "&cL'un de vous est déjà en train de troquer avec quelqu'un.");
            return false;
        }
        
        // Remove the pending request
        pendingRequests.remove(sender.getUniqueId());
        
        // Create the trade
        Trade trade = new Trade(sender.getUniqueId(), receiver.getUniqueId());
        activeTrades.put(sender.getUniqueId(), trade);
        activeTrades.put(receiver.getUniqueId(), trade);
        
        // Notify both players
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("player", receiver.getName());
        plugin.getMessageManager().sendMessage(sender, "market.trade.started", placeholders);
        
        placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("player", sender.getName());
        plugin.getMessageManager().sendMessage(receiver, "market.trade.started", placeholders);
        
        // Open trade GUI for both players
        // This would typically be implemented with a GUI library
        
        return true;
    }

    /**
     * Deny a trade request
     * @param denier Player denying the request
     * @param sender Player who sent the request
     * @return true if request was denied, false otherwise
     */
    public boolean denyTradeRequest(Player denier, Player sender) {
        // Find the request. pendingRequests should be keyed by the SENDER's UUID.
        TradeRequest request = pendingRequests.get(sender.getUniqueId());

        // Check if the request exists and is indeed for the 'denier'
        if (request == null || !request.getReceiverId().equals(denier.getUniqueId())) {
            plugin.getMessageManager().sendMessage(denier, "&cVous n'avez aucune demande de troc en attente de la part de " + sender.getName() + ".");
            return false;
        }

        // Remove the pending request
        pendingRequests.remove(sender.getUniqueId());

        // Notify denier
        Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
        placeholders.put("player", sender.getName());
        plugin.getMessageManager().sendMessage(denier, "market.trade.request_denied_feedback", placeholders); // TODO: Ensure this message key exists in your messages.yml

        // Notify sender if they are online
        Player senderOnline = Bukkit.getPlayer(sender.getUniqueId());
        if (senderOnline != null && senderOnline.isOnline()) {
            placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("player", denier.getName());
            plugin.getMessageManager().sendMessage(senderOnline, "market.trade.request_denied_notification", placeholders); // TODO: Ensure this message key exists in your messages.yml
        }

        return true;
    }
    
    /**
     * Get an active trade by player ID.
     * This is used by the TradeGUI to retrieve the trade details.
     * @param playerId UUID of the player involved in the trade.
     * @return The Trade object if the player is in an active trade, null otherwise.
     */
    public Trade getTrade(UUID playerId) {
        return activeTrades.get(playerId);
    }

    /**
     * Add an item to a trade
     * @param player Player adding the item
     * @param item Item to add
     * @return true if item was added, false otherwise
     */
    public boolean addItemToTrade(Player player, ItemStack item) {
        // Check if player is in a trade
        if (!activeTrades.containsKey(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "&cVous n'êtes pas en train de troquer avec quelqu'un.");
            return false;
        }
        
        Trade trade = activeTrades.get(player.getUniqueId());
        
        // Check if trade is already confirmed
        if (trade.isConfirmed(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "&cVous avez déjà confirmé le troc. Annulez votre confirmation pour modifier votre offre.");
            return false;
        }
        
        // Add the item to the trade
        trade.addItem(player.getUniqueId(), item);
        
        // Remove the item from player's inventory
        player.getInventory().removeItem(item);
        
        // Notify both players
        plugin.getMessageManager().sendMessage(player, "market.trade.offer_updated");
        
        Player otherPlayer = plugin.getServer().getPlayer(trade.getOtherPlayerId(player.getUniqueId()));
        if (otherPlayer != null && otherPlayer.isOnline()) {
            plugin.getMessageManager().sendMessage(otherPlayer, "&aL'autre joueur a mis à jour son offre.");
        }
        
        // Update trade GUI for both players
        // This would typically be implemented with a GUI library
        
        return true;
    }
    
    /**
     * Remove an item from a trade
     * @param player Player removing the item
     * @param index Index of the item to remove
     * @return true if item was removed, false otherwise
     */
    public boolean removeItemFromTrade(Player player, int index) {
        // Check if player is in a trade
        if (!activeTrades.containsKey(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "&cVous n'êtes pas en train de troquer avec quelqu'un.");
            return false;
        }
        
        Trade trade = activeTrades.get(player.getUniqueId());
        
        // Check if trade is already confirmed
        if (trade.isConfirmed(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "&cVous avez déjà confirmé le troc. Annulez votre confirmation pour modifier votre offre.");
            return false;
        }
        
        // Remove the item from the trade
        ItemStack item = trade.removeItem(player.getUniqueId(), index);
        if (item == null) {
            plugin.getMessageManager().sendMessage(player, "&cImpossible de trouver cet item dans votre offre.");
            return false;
        }
        
        // Return the item to player's inventory
        player.getInventory().addItem(item);
        
        // Notify both players
        plugin.getMessageManager().sendMessage(player, "market.trade.offer_updated");
        
        Player otherPlayer = plugin.getServer().getPlayer(trade.getOtherPlayerId(player.getUniqueId()));
        if (otherPlayer != null && otherPlayer.isOnline()) {
            plugin.getMessageManager().sendMessage(otherPlayer, "&aL'autre joueur a mis à jour son offre.");
        }
        
        // Update trade GUI for both players
        // This would typically be implemented with a GUI library
        
        return true;
    }
    
    /**
     * Confirm a trade
     * @param player Player confirming the trade
     * @return true if trade was confirmed, false otherwise
     */
    public boolean confirmTrade(Player player) {
        // Check if player is in a trade
        if (!activeTrades.containsKey(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "&cVous n'êtes pas en train de troquer avec quelqu'un.");
            return false;
        }
        
        Trade trade = activeTrades.get(player.getUniqueId());
        
        // Set player's confirmation status
        trade.setConfirmed(player.getUniqueId(), true);
        
        // Notify both players
        plugin.getMessageManager().sendMessage(player, "market.trade.confirmed");
        
        Player otherPlayer = plugin.getServer().getPlayer(trade.getOtherPlayerId(player.getUniqueId()));
        if (otherPlayer != null && otherPlayer.isOnline()) {
            Map<String, String> placeholders = plugin.getMessageManager().createPlaceholderMap();
            placeholders.put("player", player.getName());
            plugin.getMessageManager().sendMessage(otherPlayer, "market.trade.other_confirmed", placeholders);
        }
        
        // Check if both players have confirmed
        if (trade.isConfirmed(player.getUniqueId()) && trade.isConfirmed(trade.getOtherPlayerId(player.getUniqueId()))) {
            // Complete the trade
            completeTrade(trade);
        }
        
        return true;
    }
    
    /**
     * Cancel a trade
     * @param player Player cancelling the trade
     * @return true if trade was cancelled, false otherwise
     */
    public boolean cancelTrade(Player player) {
        // Check if player is in a trade
        if (!activeTrades.containsKey(player.getUniqueId())) {
            plugin.getMessageManager().sendMessage(player, "&cVous n'êtes pas en train de troquer avec quelqu'un.");
            return false;
        }
        
        Trade trade = activeTrades.get(player.getUniqueId());
        
        // Return items to both players
        returnItems(trade);
        
        // Remove the trade
        activeTrades.remove(trade.getPlayer1Id());
        activeTrades.remove(trade.getPlayer2Id());
        
        // Notify both players
        plugin.getMessageManager().sendMessage(player, "market.trade.cancelled");
        
        Player otherPlayer = plugin.getServer().getPlayer(trade.getOtherPlayerId(player.getUniqueId()));
        if (otherPlayer != null && otherPlayer.isOnline()) {
            plugin.getMessageManager().sendMessage(otherPlayer, "market.trade.cancelled");
        }
        
        return true;
    }
    
    /**
     * Complete a trade
     * @param trade Trade to complete
     */
    private void completeTrade(Trade trade) {
        // Get both players
        Player player1 = plugin.getServer().getPlayer(trade.getPlayer1Id());
        Player player2 = plugin.getServer().getPlayer(trade.getPlayer2Id());
        
        // Give player1's items to player2
        if (player2 != null && player2.isOnline()) {
            for (ItemStack item : trade.getPlayer1Items()) {
                player2.getInventory().addItem(item);
            }
        }
        
        // Give player2's items to player1
        if (player1 != null && player1.isOnline()) {
            for (ItemStack item : trade.getPlayer2Items()) {
                player1.getInventory().addItem(item);
            }
        }
        
        // Remove the trade
        activeTrades.remove(trade.getPlayer1Id());
        activeTrades.remove(trade.getPlayer2Id());
        
        // Notify both players
        if (player1 != null && player1.isOnline()) {
            plugin.getMessageManager().sendMessage(player1, "market.trade.completed");
        }
        
        if (player2 != null && player2.isOnline()) {
            plugin.getMessageManager().sendMessage(player2, "market.trade.completed");
        }
    }
    
    /**
     * Return items to players when a trade is cancelled
     * @param trade Trade to return items for
     */
    private void returnItems(Trade trade) {
        // Return player1's items
        Player player1 = plugin.getServer().getPlayer(trade.getPlayer1Id());
        if (player1 != null && player1.isOnline()) {
            for (ItemStack item : trade.getPlayer1Items()) {
                player1.getInventory().addItem(item);
            }
        }
        
        // Return player2's items
        Player player2 = plugin.getServer().getPlayer(trade.getPlayer2Id());
        if (player2 != null && player2.isOnline()) {
            for (ItemStack item : trade.getPlayer2Items()) {
                player2.getInventory().addItem(item);
            }
        }
    }
    
    /**
     * Trade request class
     */
    private static class TradeRequest {
        private final UUID senderId;
        private final UUID receiverId;
        private final long timestamp;
        
        public TradeRequest(UUID senderId, UUID receiverId, long timestamp) {
            this.senderId = senderId;
            this.receiverId = receiverId;
            this.timestamp = timestamp;
        }
        
        public UUID getSenderId() {
            return senderId;
        }
        
        public UUID getReceiverId() {
            return receiverId;
        }
        
        public long getTimestamp() {
            return timestamp;
        }
    }
    
    /**
     * Trade class
     */
    public static class Trade {
        private final UUID player1Id;
        private final UUID player2Id;
        private final List<ItemStack> player1Items;
        private final List<ItemStack> player2Items;
        private boolean player1Confirmed;
        private boolean player2Confirmed;
        
        public Trade(UUID player1Id, UUID player2Id) {
            this.player1Id = player1Id;
            this.player2Id = player2Id;
            this.player1Items = new ArrayList<>();
            this.player2Items = new ArrayList<>();
            this.player1Confirmed = false;
            this.player2Confirmed = false;
        }
        
        public UUID getPlayer1Id() {
            return player1Id;
        }
        
        public UUID getPlayer2Id() {
            return player2Id;
        }
        
        public UUID getOtherPlayerId(UUID playerId) {
            if (playerId.equals(player1Id)) {
                return player2Id;
            } else if (playerId.equals(player2Id)) {
                return player1Id;
            }
            return null;
        }
        
        public List<ItemStack> getPlayer1Items() {
            return player1Items;
        }
        
        public List<ItemStack> getPlayer2Items() {
            return player2Items;
        }
        
        public List<ItemStack> getPlayerItems(UUID playerId) {
            if (playerId.equals(player1Id)) {
                return player1Items;
            } else if (playerId.equals(player2Id)) {
                return player2Items;
            }
            return null;
        }
        
        public void addItem(UUID playerId, ItemStack item) {
            if (playerId.equals(player1Id)) {
                player1Items.add(item);
            } else if (playerId.equals(player2Id)) {
                player2Items.add(item);
            }
        }
        
        public ItemStack removeItem(UUID playerId, int index) {
            List<ItemStack> items = getPlayerItems(playerId);
            if (items != null && index >= 0 && index < items.size()) {
                return items.remove(index);
            }
            return null;
        }
        
        public boolean isConfirmed(UUID playerId) {
            if (playerId.equals(player1Id)) {
                return player1Confirmed;
            } else if (playerId.equals(player2Id)) {
                return player2Confirmed;
            }
            return false;
        }
        
        public void setConfirmed(UUID playerId, boolean confirmed) {
            if (playerId.equals(player1Id)) {
                player1Confirmed = confirmed;
            } else if (playerId.equals(player2Id)) {
                player2Confirmed = confirmed;
            }
        }
    }
}