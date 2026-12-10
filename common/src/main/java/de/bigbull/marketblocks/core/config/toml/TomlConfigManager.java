package de.bigbull.marketblocks.core.config.toml;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.network.ConfigSyncPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.platform.Services;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registers, loads, and synchronizes TOML configuration specs.
 */
public class TomlConfigManager {

    private record ConfigEntry(TomlConfigSpec spec, String relativePath, TomlConfigType type) {
    }

    private static final Map<String, ConfigEntry> REGISTERED_CONFIGS = new LinkedHashMap<>();

    public static void register(TomlConfigSpec spec, String relativePath, TomlConfigType type) {
        REGISTERED_CONFIGS.put(relativePath, new ConfigEntry(spec, relativePath, type));
    }

    /**
     * Loads all applicable configs from disk and writes updated comments/defaults.
     */
    public static void loadAll() {
        Path configDir = Services.PLATFORM.getConfigDirectory();
        boolean isClient = Services.PLATFORM.isPhysicalClient();
        for (ConfigEntry entry : REGISTERED_CONFIGS.values()) {
            if (entry.type() == TomlConfigType.CLIENT && !isClient) {
                continue;
            }
            Path filePath = configDir.resolve(entry.relativePath());
            Constants.LOG.info("Loading configuration file: {}", filePath);
            entry.spec().load(filePath, true);
        }
    }

    /**
     * Builds a sync packet containing all server-authoritative configuration values.
     */
    public static ConfigSyncPacket createSyncPacket() {
        Map<String, Map<String, String>> data = new HashMap<>();
        for (ConfigEntry entry : REGISTERED_CONFIGS.values()) {
            if (entry.type() == TomlConfigType.SERVER) {
                data.put(entry.relativePath(), entry.spec().exportValues());
            }
        }
        return new ConfigSyncPacket(data);
    }

    /**
     * Applies server-synchronized configuration values strictly in memory.
     */
    public static void applySyncedConfigs(Map<String, Map<String, String>> configs) {
        if (configs == null || configs.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Map<String, String>> entry : configs.entrySet()) {
            String path = entry.getKey();
            ConfigEntry registered = REGISTERED_CONFIGS.get(path);
            if (registered != null && registered.type() == TomlConfigType.SERVER) {
                registered.spec().applyValues(entry.getValue());
                Constants.LOG.info("Applied synchronized server config for {}", path);
            }
        }
    }

    /**
     * Sends the current server configuration to a player.
     */
    public static void syncToPlayer(ServerPlayer player) {
        if (player != null) {
            Constants.LOG.info("Syncing server configs to player {}", player.getName().getString());
            NetworkHandler.sendToPlayer(player, createSyncPacket());
        }
    }

    /**
     * Broadcasts the current server configuration to all connected players.
     */
    public static void syncToAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        ConfigSyncPacket packet = createSyncPacket();
        Constants.LOG.info("Broadcasting server config sync to {} connected players", server.getPlayerList().getPlayerCount());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            NetworkHandler.sendToPlayer(player, packet);
        }
    }

    /**
     * Restores local server-config values from disk on client disconnect without rewriting files.
     */
    public static void onClientDisconnect() {
        Constants.LOG.info("Disconnected from server. Restoring local configuration values from disk...");
        Path configDir = Services.PLATFORM.getConfigDirectory();
        for (ConfigEntry entry : REGISTERED_CONFIGS.values()) {
            if (entry.type() == TomlConfigType.SERVER) {
                entry.spec().load(configDir.resolve(entry.relativePath()), false);
            }
        }
    }
}
