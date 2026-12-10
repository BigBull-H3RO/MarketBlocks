package de.bigbull.marketblocks.core.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.waypoint.network.CreateWaypointPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Shared Brigadier registration and click-action command handlers across loaders.
 */
public final class MarketBlocksCommands {
    private static final int MAX_WAYPOINT_NAME_BYTES = 128;
    private static final double MAX_TP_TARGET_MATCH_DISTANCE_SQ = 2.25;

    private MarketBlocksCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        var rootNode = dispatcher.register(
                Commands.literal("marketblocks")
                        .then(ShopSearchCommand.build(buildContext))
                        .then(ShopStatsCommand.build())
                        .then(Commands.literal("marketplace")
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    MarketplaceManager.get().openShop(player);
                                    return 1;
                                }))
                        .then(MarketplaceAdminCommand.build())
                        .then(Commands.literal("internal")
                                .then(Commands.literal("waypoint")
                                        .then(Commands.argument("x", IntegerArgument.integer())
                                                .then(Commands.argument("y", IntegerArgument.integer())
                                                        .then(Commands.argument("z", IntegerArgument.integer())
                                                                .then(Commands.argument("dim", StringArgument.string())
                                                                        .then(Commands.argument("name", StringArgument.greedyString())
                                                                                .executes(MarketBlocksCommands::executeInternalWaypoint)))))))
                                .then(Commands.literal("tp")
                                        .then(Commands.argument("dim", StringArgument.string())
                                                .then(Commands.argument("x", DoubleArgument.doubleArg())
                                                        .then(Commands.argument("y", DoubleArgument.doubleArg())
                                                                .then(Commands.argument("z", DoubleArgument.doubleArg())
                                                                        .executes(context -> executeInternalTp(context, false))
                                                                        .then(Commands.argument("yaw", DoubleArgument.doubleArg())
                                                                                .then(Commands.argument("pitch", DoubleArgument.doubleArg())
                                                                                        .executes(context -> executeInternalTp(context, true)))))))))));

        dispatcher.register(Commands.literal("mb").redirect(rootNode));
    }

    private static int executeInternalWaypoint(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        int x = IntegerArgument.getInteger(context, "x");
        int y = IntegerArgument.getInteger(context, "y");
        int z = IntegerArgument.getInteger(context, "z");
        String dim = StringArgument.getString(context, "dim");
        if (Identifier.tryParse(dim) == null) {
            return 0;
        }
        String name = truncateUtf8(StringArgument.getString(context, "name"), MAX_WAYPOINT_NAME_BYTES);

        NetworkHandler.sendToPlayer(player, new CreateWaypointPacket(x, y, z, dim, name));
        return 1;
    }

    private static int executeInternalTp(CommandContext<CommandSourceStack> context, boolean withRotation)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();

        if (!Config.canPlayerTeleport(player)) {
            player.sendSystemMessage(
                    Component.translatable("command.marketblocks.internal.tp.no_permission")
                            .withStyle(ChatFormatting.RED));
            return 0;
        }

        String dim = StringArgument.getString(context, "dim");
        Identifier dimLocation = Identifier.tryParse(dim);
        if (dimLocation == null) {
            player.sendSystemMessage(
                    Component.translatable("command.marketblocks.internal.tp.invalid_dimension")
                            .withStyle(ChatFormatting.RED));
            return 0;
        }

        double x = DoubleArgument.getDouble(context, "x");
        double y = DoubleArgument.getDouble(context, "y");
        double z = DoubleArgument.getDouble(context, "z");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return 0;
        }

        ResourceKey<Level> worldKey = ResourceKey.create(Registries.DIMENSION, dimLocation);
        MinecraftServer server = player.level().getServer();
        ServerLevel targetLevel = server != null ? server.getLevel(worldKey) : null;
        BlockPos targetBlock = BlockPos.containing(x, y, z);

        if (targetLevel == null || !targetLevel.isInWorldBounds(targetBlock)) {
            player.sendSystemMessage(
                    Component.translatable("command.marketblocks.internal.tp.invalid_dimension")
                            .withStyle(ChatFormatting.RED));
            return 0;
        }

        // Prevent non-OPs from invoking /marketblocks internal tp manually to arbitrary coordinates.
        if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                && !isRegisteredTeleportTarget(targetLevel, worldKey, server, x, y, z)) {
            player.sendSystemMessage(
                    Component.translatable("command.marketblocks.internal.tp.no_permission")
                            .withStyle(ChatFormatting.RED));
            return 0;
        }

        float yaw = player.getYRot();
        float pitch = player.getXRot();

        if (withRotation) {
            double rawYaw = DoubleArgument.getDouble(context, "yaw");
            double rawPitch = DoubleArgument.getDouble(context, "pitch");
            if (!Double.isFinite(rawYaw) || !Double.isFinite(rawPitch)) {
                return 0;
            }
            yaw = (float) rawYaw;
            pitch = (float) rawPitch;
        } else if (targetLevel.isLoaded(targetBlock)) {
            BlockState state = targetLevel.getBlockState(targetBlock);
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                yaw = facing.toYRot();
            }
        }

        player.teleportTo(targetLevel, x, y, z, Set.of(), yaw, pitch, false);
        player.sendSystemMessage(
                Component.translatable("command.marketblocks.internal.tp.success")
                        .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static boolean isRegisteredTeleportTarget(
            ServerLevel targetLevel,
            ResourceKey<Level> worldKey,
            MinecraftServer server,
            double x,
            double y,
            double z) {
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(targetLevel);
        for (ShopDirectorySavedData.ShopEntry shop : directory.getShops()) {
            if (!shop.isClosed() && shop.pos().dimension().equals(worldKey)) {
                Vec3 expected = CommandUtils.calculateTeleportPos(shop.pos(), server);
                if (expected.distanceToSqr(x, y, z) <= MAX_TP_TARGET_MATCH_DISTANCE_SQ) {
                    return true;
                }
            }
        }

        MarketplaceLinkSavedData links = MarketplaceLinkSavedData.get(targetLevel);
        for (MarketplaceLinkSavedData.LinkInfo link : links.getLinkedBlocks().values()) {
            if (link.blockPos.dimension().equals(worldKey)) {
                Vec3 expected = link.tpPos != null ? link.tpPos : CommandUtils.calculateTeleportPos(link.blockPos, server);
                if (expected.distanceToSqr(x, y, z) <= MAX_TP_TARGET_MATCH_DISTANCE_SQ) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String truncateUtf8(String value, int maxBytes) {
        if (value == null || value.isEmpty()) {
            return "Waypoint";
        }
        if (value.getBytes(StandardCharsets.UTF_8).length <= maxBytes) {
            return value;
        }
        int end = value.length();
        while (end > 0) {
            if (Character.isHighSurrogate(value.charAt(end - 1))) {
                end--;
                continue;
            }
            String sub = value.substring(0, end);
            if (sub.getBytes(StandardCharsets.UTF_8).length <= maxBytes) {
                return sub;
            }
            end--;
        }
        return "Waypoint";
    }
}
