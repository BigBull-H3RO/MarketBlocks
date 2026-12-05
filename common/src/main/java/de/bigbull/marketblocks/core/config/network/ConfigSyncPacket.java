package de.bigbull.marketblocks.core.config.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Synchronizes server configuration values to connected clients in memory.
 */
public record ConfigSyncPacket(Map<String, Map<String, String>> configs) implements CustomPacketPayload {
    private static final int MAX_CONFIGS = 64;
    private static final int MAX_VALUES_PER_CONFIG = 256;
    private static final int MAX_STRING_LENGTH = 256;

    public static final Type<ConfigSyncPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "config_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSyncPacket> CODEC = new StreamCodec<>() {
        @Override
        public ConfigSyncPacket decode(RegistryFriendlyByteBuf buf) {
            int configCount = buf.readVarInt();
            if (configCount < 0 || configCount > MAX_CONFIGS) {
                throw new IllegalArgumentException("Invalid synced config count: " + configCount);
            }
            Map<String, Map<String, String>> configs = new HashMap<>(configCount);
            for (int i = 0; i < configCount; i++) {
                String configPath = buf.readUtf(MAX_STRING_LENGTH);
                int valueCount = buf.readVarInt();
                if (valueCount < 0 || valueCount > MAX_VALUES_PER_CONFIG) {
                    throw new IllegalArgumentException("Invalid synced value count: " + valueCount);
                }
                Map<String, String> values = new HashMap<>(valueCount);
                for (int j = 0; j < valueCount; j++) {
                    String key = buf.readUtf(MAX_STRING_LENGTH);
                    String val = buf.readUtf(MAX_STRING_LENGTH);
                    values.put(key, val);
                }
                configs.put(configPath, values);
            }
            return new ConfigSyncPacket(configs);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ConfigSyncPacket packet) {
            buf.writeVarInt(packet.configs().size());
            for (Map.Entry<String, Map<String, String>> entry : packet.configs().entrySet()) {
                buf.writeUtf(entry.getKey(), MAX_STRING_LENGTH);
                Map<String, String> values = entry.getValue();
                buf.writeVarInt(values.size());
                for (Map.Entry<String, String> valEntry : values.entrySet()) {
                    buf.writeUtf(valEntry.getKey(), MAX_STRING_LENGTH);
                    buf.writeUtf(valEntry.getValue(), MAX_STRING_LENGTH);
                }
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConfigSyncPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            TomlConfigManager.applySyncedConfigs(packet.configs());
        });
    }
}
