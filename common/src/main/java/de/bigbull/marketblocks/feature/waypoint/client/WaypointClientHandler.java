package de.bigbull.marketblocks.feature.waypoint.client;

import de.bigbull.marketblocks.compat.journeymap.JourneyMapCompat;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.waypoint.network.CreateWaypointPacket;
import de.bigbull.marketblocks.platform.Services;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/**
 * Creates or prints client-side waypoints for JourneyMap, Xaero's maps, or chat fallback.
 */
public final class WaypointClientHandler {
    private WaypointClientHandler() {
    }

    public static void handle(CreateWaypointPacket packet, Player player) {
        String name = packet.name().replace("_", " ");
        BlockPos pos = new BlockPos(packet.x(), packet.y(), packet.z());

        boolean hasJourneyMap = Services.PLATFORM.isModLoaded("journeymap");
        boolean hasXaero = Config.ENABLE_XAEROS_COMPAT.get()
                && (Services.PLATFORM.isModLoaded("xaerominimap") || Services.PLATFORM.isModLoaded("xaeroworldmap"));
        boolean handled = false;

        if (hasJourneyMap && JourneyMapCompat.createWaypoint(name, pos, packet.dim())) {
            player.displayClientMessage(
                    Component.translatable("command.marketblocks.internal.waypoint.journeymap.success", name)
                            .withStyle(ChatFormatting.GREEN),
                    false);
            handled = true;
        }

        if (hasXaero) {
            String cleanName = name.replace(":", "").trim();
            if (cleanName.isEmpty()) {
                cleanName = "Shop";
            }
            String label = cleanName.substring(0, 1).toUpperCase(Locale.ROOT);
            String xaeroDim = formatXaeroDimension(packet.dim());
            String xaeroWaypoint = String.format(Locale.US,
                    "xaero-waypoint:%s:%s:%d:%d:%d:1:false:0:%s",
                    cleanName, label, packet.x(), packet.y(), packet.z(), xaeroDim);

            player.displayClientMessage(
                    Component.translatable("command.marketblocks.internal.waypoint.xaero")
                            .withStyle(ChatFormatting.YELLOW),
                    false);
            player.displayClientMessage(
                    Component.literal(xaeroWaypoint).withStyle(ChatFormatting.GRAY),
                    false);
            handled = true;
        }

        if (!handled) {
            player.displayClientMessage(
                    Component.translatable("command.marketblocks.internal.waypoint.coords",
                            name, packet.x(), packet.y(), packet.z(), packet.dim())
                            .withStyle(ChatFormatting.GOLD),
                    false);
        }
    }

    private static String formatXaeroDimension(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> "Internal-overworld-waypoints";
            case "minecraft:the_nether" -> "Internal-the-nether-waypoints";
            case "minecraft:the_end" -> "Internal-the-end-waypoints";
            default -> "Internal-dim%" + dim.replace(":", "$") + "-waypoints";
        };
    }
}
