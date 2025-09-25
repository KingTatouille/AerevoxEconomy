package com.aerevox.economy.listeners;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Handles player-related events for the economy plugin
 */
public class PlayerListener implements Listener {

    private final AerevoxEconomy plugin;
    
    public PlayerListener(AerevoxEconomy plugin) {
        this.plugin = plugin;
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // Initialize player economy data if they're new
        if (!player.hasPlayedBefore() || !plugin.getEconomyManager().hasAccount(player.getUniqueId())) {
            plugin.getEconomyManager().createAccount(player.getUniqueId());
            plugin.getLogger().info("Created new economy account for player: " + player.getName());
        }
        
        // Load player data
        plugin.getEconomyManager().loadPlayerData(player.getUniqueId());
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        
        // Save player data when they log out
        plugin.getEconomyManager().savePlayerData(player.getUniqueId());
    }
}
