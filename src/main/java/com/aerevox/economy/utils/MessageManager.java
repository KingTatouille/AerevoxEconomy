package com.aerevox.economy.utils;

import com.aerevox.economy.AerevoxEconomy;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

public class MessageManager {

    private final AerevoxEconomy plugin;
    private final FileConfiguration messagesConfig;
    
    public MessageManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.messagesConfig = plugin.getConfigManager().getMessagesConfig();
    }
    
    /**
     * Get a message from the messages.yml file
     * @param path Path to the message in the config
     * @return Formatted message with color codes translated
     */
    public String getMessage(String path) {
        String message = messagesConfig.getString(path);
        if (message == null) {
            return ChatColor.RED + "Message not found: " + path;
        }
        return ChatColor.translateAlternateColorCodes('&', message);
    }
    
    /**
     * Get a message with placeholders replaced
     * @param path Path to the message in the config
     * @param placeholders Map of placeholders and their values
     * @return Formatted message with placeholders replaced and color codes translated
     */
    public String getMessage(String path, Map<String, String> placeholders) {
        String message = getMessage(path);
        
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        
        return message;
    }
    
    /**
     * Send a message to a player
     * @param player Player to send the message to
     * @param path Path to the message in the config
     */
    public void sendMessage(Player player, String path) {
        String prefix = getMessage("general.prefix");
        player.sendMessage(prefix + getMessage(path));
    }
    
    /**
     * Send a message with placeholders to a player
     * @param player Player to send the message to
     * @param path Path to the message in the config
     * @param placeholders Map of placeholders and their values
     */
    public void sendMessage(Player player, String path, Map<String, String> placeholders) {
        String prefix = getMessage("general.prefix");
        player.sendMessage(prefix + getMessage(path, placeholders));
    }
    
    /**
     * Send a message to a command sender (can be player or console)
     * @param sender CommandSender to send the message to
     * @param path Path to the message in the config
     */
    public void sendMessage(CommandSender sender, String path) {
        String prefix = getMessage("general.prefix");
        sender.sendMessage(prefix + getMessage(path));
    }
    
    /**
     * Send a message with placeholders to a command sender (can be player or console)
     * @param sender CommandSender to send the message to
     * @param path Path to the message in the config
     * @param placeholders Map of placeholders and their values
     */
    public void sendMessage(CommandSender sender, String path, Map<String, String> placeholders) {
        String prefix = getMessage("general.prefix");
        sender.sendMessage(prefix + getMessage(path, placeholders));
    }
    
    /**
     * Create a placeholder map for easy message formatting
     * @return Empty placeholder map
     */
    public Map<String, String> createPlaceholderMap() {
        return new HashMap<>();
    }
    
    /**
     * Add a placeholder to a placeholder map
     * @param map Placeholder map
     * @param key Placeholder key
     * @param value Placeholder value
     * @return Updated placeholder map
     */
    public Map<String, String> addPlaceholder(Map<String, String> map, String key, String value) {
        map.put(key, value);
        return map;
    }
    
    /**
     * Add a placeholder to a placeholder map
     * @param map Placeholder map
     * @param key Placeholder key
     * @param value Placeholder value
     * @return Updated placeholder map
     */
    public Map<String, String> addPlaceholder(Map<String, String> map, String key, int value) {
        return addPlaceholder(map, key, String.valueOf(value));
    }
    
    /**
     * Add a placeholder to a placeholder map
     * @param map Placeholder map
     * @param key Placeholder key
     * @param value Placeholder value
     * @return Updated placeholder map
     */
    public Map<String, String> addPlaceholder(Map<String, String> map, String key, double value) {
        return addPlaceholder(map, key, String.valueOf(value));
    }
    
    /**
     * Add a placeholder to a placeholder map
     * @param map Placeholder map
     * @param key Placeholder key
     * @param value Placeholder value
     * @return Updated placeholder map
     */
    public Map<String, String> addPlaceholder(Map<String, String> map, String key, long value) {
        return addPlaceholder(map, key, String.valueOf(value));
    }
    
    /**
     * Add currency symbols to a placeholder map
     * @param map Placeholder map
     * @return Updated placeholder map with primary and premium currency symbols
     */
    public Map<String, String> addCurrencySymbols(Map<String, String> map) {
        String primarySymbol = plugin.getConfigManager().getConfig().getString("currency.primary.symbol", "⚡");
        String premiumSymbol = plugin.getConfigManager().getConfig().getString("currency.premium.symbol", "💎");
        
        map.put("primary_symbol", primarySymbol);
        map.put("premium_symbol", premiumSymbol);
        
        return map;
    }
}
