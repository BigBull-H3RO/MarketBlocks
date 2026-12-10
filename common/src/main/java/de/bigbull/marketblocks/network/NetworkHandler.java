package de.bigbull.marketblocks.network;

import de.bigbull.marketblocks.platform.Services;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

public class NetworkHandler {
    public static void sendToServer(CustomPacketPayload packet) {
        if (packet == null) {
            return;
        }
        Services.NETWORK.sendToServer(packet);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload packet) {
        if (player == null || packet == null) {
            return;
        }
        Services.NETWORK.sendToPlayer(player, packet);
    }

    public static void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload packet) {
        if (level == null || chunkPos == null || packet == null) {
            return;
        }
        Services.NETWORK.sendToPlayersTrackingChunk(level, chunkPos, packet);
    }
}
