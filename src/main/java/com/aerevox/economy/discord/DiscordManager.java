package com.aerevox.economy.discord;

import com.aerevox.economy.AerevoxEconomy;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.EnumSet;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Gère l'intégration Discord pour les annonces du plugin
 */
public class DiscordManager {

    private final AerevoxEconomy plugin;
    private JDA jda;
    private boolean enabled;
    private String token;
    private String auctionChannelId;
    private String merchantChannelId;
    private String generalChannelId;

    public DiscordManager(AerevoxEconomy plugin) {
        this.plugin = plugin;
        this.enabled = false;
        loadConfig();
    }

    /**
     * Charge la configuration Discord depuis config.yml
     */
    public void loadConfig() {
        FileConfiguration config = plugin.getConfigManager().getConfig();
        this.enabled = config.getBoolean("discord.enabled", false);
        
        if (!enabled) {
            plugin.getLogger().info("Intégration Discord désactivée dans la configuration.");
            return;
        }
        
        this.token = config.getString("discord.token", "");
        this.auctionChannelId = config.getString("discord.channels.auction", "");
        this.merchantChannelId = config.getString("discord.channels.merchant", "");
        this.generalChannelId = config.getString("discord.channels.general", "");
        
        if (token.isEmpty()) {
            plugin.getLogger().warning("Token Discord non configuré. L'intégration Discord est désactivée.");
            this.enabled = false;
            return;
        }
        
        // Initialiser la connexion Discord
        initializeJDA();
    }

    /**
     * Initialise la connexion à l'API Discord
     */
    private void initializeJDA() {
        try {
            jda = JDABuilder.createDefault(token)
                    .setEnabledIntents(EnumSet.of(
                            GatewayIntent.GUILD_MESSAGES,
                            GatewayIntent.MESSAGE_CONTENT
                    ))
                    .build();
            
            // Attendre que la connexion soit établie
            jda.awaitReady();
            plugin.getLogger().info("Connexion à Discord établie avec succès!");
            
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Erreur lors de la connexion à Discord", e);
            this.enabled = false;
        }
    }

    /**
     * Envoie un message dans le canal des enchères
     * @param message Message à envoyer
     */
    public void sendAuctionMessage(String message) {
        if (!enabled || auctionChannelId.isEmpty()) return;
        
        sendMessageToChannel(auctionChannelId, message);
    }

    /**
     * Envoie un message dans le canal du marchand itinérant
     * @param message Message à envoyer
     */
    public void sendMerchantMessage(String message) {
        if (!enabled || merchantChannelId.isEmpty()) return;
        
        sendMessageToChannel(merchantChannelId, message);
    }

    /**
     * Envoie un message dans le canal général
     * @param message Message à envoyer
     */
    public void sendGeneralMessage(String message) {
        if (!enabled || generalChannelId.isEmpty()) return;
        
        sendMessageToChannel(generalChannelId, message);
    }

    /**
     * Envoie un message dans un canal spécifique
     * @param channelId ID du canal
     * @param message Message à envoyer
     */
    private void sendMessageToChannel(String channelId, String message) {
        if (!enabled || jda == null) return;
        
        try {
            TextChannel channel = jda.getTextChannelById(channelId);
            if (channel != null) {
                channel.sendMessage(message).queue();
            } else {
                plugin.getLogger().warning("Canal Discord non trouvé: " + channelId);
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Erreur lors de l'envoi d'un message Discord", e);
        }
    }

    /**
     * Ferme la connexion à Discord
     */
    public void shutdown() {
        if (jda != null) {
            jda.shutdown();
            try {
                // Attendre la fermeture de la connexion
                if (!jda.awaitShutdown(5, TimeUnit.SECONDS)) {
                    jda.shutdownNow();
                }
            } catch (InterruptedException e) {
                jda.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Vérifie si l'intégration Discord est activée
     * @return true si activée, false sinon
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Recharge la configuration Discord
     */
    public void reload() {
        // Fermer la connexion existante
        shutdown();
        
        // Recharger la configuration
        loadConfig();
    }
}
