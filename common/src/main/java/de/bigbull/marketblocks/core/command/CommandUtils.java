package de.bigbull.marketblocks.core.command;

import java.util.Locale;

import de.bigbull.marketblocks.core.config.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Shared chat formatting and teleport helpers for MarketBlocks commands.
 */
public final class CommandUtils {

    public static final int ITEMS_PER_PAGE = 8;
    private static final int MAX_WAYPOINT_NAME_LENGTH = 64;

    private CommandUtils() {
    }

    public static void appendWaypointsAndTp(CommandSourceStack source, MutableComponent text, GlobalPos pos,
            String name) {
        appendWaypointsAndTp(source, text, pos, name, null, null, null, true);
    }

    public static void appendWaypointsAndTp(CommandSourceStack source, MutableComponent text, GlobalPos pos,
            String name, boolean allowTeleport) {
        appendWaypointsAndTp(source, text, pos, name, null, null, null, allowTeleport);
    }

    public static void appendWaypointsAndTp(CommandSourceStack source, MutableComponent text, GlobalPos pos,
            String name, Vec3 customTpPos, Float customTpYaw, Float customTpPitch, boolean allowTeleport) {
        if (allowTeleport && source.getEntity() instanceof ServerPlayer player && Config.canPlayerTeleport(player)) {
            Vec3 tpPos = customTpPos != null ? customTpPos : calculateTeleportPos(pos, source.getServer());
            String tpCommand;
            if (customTpYaw != null && customTpPitch != null) {
                tpCommand = String.format(Locale.US, "/marketblocks internal tp \"%s\" %.2f %.2f %.2f %.2f %.2f",
                        pos.dimension().location(), tpPos.x, tpPos.y, tpPos.z, customTpYaw, customTpPitch);
            } else {
                tpCommand = String.format(Locale.US, "/marketblocks internal tp \"%s\" %.2f %.2f %.2f",
                        pos.dimension().location(), tpPos.x, tpPos.y, tpPos.z);
            }

            text.append(Component.literal(" ")
                    .append(Component.translatable("command.marketblocks.list.tp").withStyle(ChatFormatting.GRAY))
                    .withStyle(style -> style
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, tpCommand))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                    Component.translatable("command.marketblocks.list.click_to_teleport")))));
        }

        String waypointName = sanitizeWaypointName(name);
        text.append(Component.literal(" ")
                .append(Component.translatable("command.marketblocks.list.waypoint").withStyle(ChatFormatting.AQUA))
                .withStyle(style -> style
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                String.format(Locale.US, "/marketblocks internal waypoint %d %d %d \"%s\" %s",
                                        pos.pos().getX(), pos.pos().getY(), pos.pos().getZ(),
                                        pos.dimension().location(), waypointName)))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.translatable("command.marketblocks.list.click_to_waypoint")))));
    }

    private static String sanitizeWaypointName(String name) {
        if (name == null) {
            return "Waypoint";
        }
        StringBuilder cleaned = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch >= 0x20 && ch != 0x7F) {
                cleaned.append(ch);
            }
        }
        String normalized = cleaned.toString().trim().replaceAll("\\s+", "_");
        if (normalized.isEmpty()) {
            return "Waypoint";
        }
        if (normalized.length() > MAX_WAYPOINT_NAME_LENGTH) {
            return normalized.substring(0, MAX_WAYPOINT_NAME_LENGTH);
        }
        return normalized;
    }

    public static void sendPaginationFooter(CommandSourceStack source, int page, int totalPages, String baseCmd) {
        if (totalPages <= 1) {
            return;
        }

        boolean hasPrev = page > 1;
        boolean hasNext = page < totalPages;
        String border = (hasPrev && hasNext) ? "========" : "=============";
        MutableComponent footer = Component.literal(border + " ").withStyle(ChatFormatting.DARK_GRAY);

        if (hasPrev) {
            footer.append(Component.translatable("command.marketblocks.list.prev")
                    .withStyle(style -> style
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, baseCmd + (page - 1)))
                            .withColor(ChatFormatting.YELLOW)));
        }
        if (hasPrev && hasNext) {
            footer.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (hasNext) {
            footer.append(Component.translatable("command.marketblocks.list.next")
                    .withStyle(style -> style
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, baseCmd + (page + 1)))
                            .withColor(ChatFormatting.YELLOW)));
        }

        footer.append(Component.literal(" " + border).withStyle(ChatFormatting.DARK_GRAY));
        source.sendSuccess(() -> footer, false);
    }

    public static Vec3 calculateTeleportPos(GlobalPos pos, MinecraftServer server) {
        double tpX = pos.pos().getX() + 0.5;
        double tpY = pos.pos().getY();
        double tpZ = pos.pos().getZ() + 0.5;

        ServerLevel level = server.getLevel(pos.dimension());
        if (level != null && level.isLoaded(pos.pos())) {
            BlockState state = level.getBlockState(pos.pos());
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                tpX += facing.getStepX();
                tpZ += facing.getStepZ();
            } else {
                tpZ += 1.0;
            }
        } else {
            tpZ += 1.0;
        }
        return new Vec3(tpX, tpY, tpZ);
    }

    public static int clampPage(int page, int totalPages) {
        if (page < 1) {
            return 1;
        }
        if (page > totalPages) {
            return totalPages;
        }
        return page;
    }

    public static int totalPages(int itemCount) {
        int pages = (int) Math.ceil((double) itemCount / ITEMS_PER_PAGE);
        return pages == 0 ? 1 : pages;
    }
}
