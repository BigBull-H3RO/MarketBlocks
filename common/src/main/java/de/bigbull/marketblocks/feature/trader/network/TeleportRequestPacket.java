package de.bigbull.marketblocks.feature.trader.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-to-server packet that teleports a player to a shop selected in the Trade Book.
 */
public record TeleportRequestPacket(String shopId) implements CustomPacketPayload {
    private static final long TELEPORT_COOLDOWN_TICKS = 40L;
    private static final Map<UUID, Long> LAST_TELEPORT_TICKS = new ConcurrentHashMap<>();

    public static final Type<TeleportRequestPacket> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "teleport_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TeleportRequestPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), TeleportRequestPacket::shopId,
            TeleportRequestPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void clearCooldowns() {
        LAST_TELEPORT_TICKS.clear();
    }

    public static void handle(TeleportRequestPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || player.level().getServer() == null || !player.isAlive()) {
                return;
            }
            if (!Config.canPlayerTeleport(player)) {
                return;
            }

            long now = player.level().getGameTime();
            Long lastTick = LAST_TELEPORT_TICKS.get(player.getUUID());
            if (lastTick != null && now >= lastTick && now - lastTick < TELEPORT_COOLDOWN_TICKS) {
                return;
            }

            ShopDirectorySavedData shopData = ShopDirectorySavedData.get(player.level());
            ShopDirectorySavedData.ShopEntry shop = shopData.getShopById(packet.shopId());
            if (shop == null) {
                return;
            }

            ServerLevel targetLevel = player.level().getServer().getLevel(shop.pos().dimension());
            if (targetLevel == null) {
                return;
            }

            BlockPos shopPos = shop.pos().pos();
            if (!targetLevel.isInWorldBounds(shopPos)) {
                return;
            }

            LAST_TELEPORT_TICKS.put(player.getUUID(), now);

            BlockEntity be = targetLevel.getBlockEntity(shopPos);
            if (!(be instanceof SingleOfferShopBlockEntity shopBe)) {
                shopData.unregisterShop(shop.pos());
                return;
            }

            boolean isPrivileged = player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
                    || shopBe.isOwner(player);
            if (!isPrivileged && (shopBe.isClosed() || !shopBe.getAccessManager().canPlayerBuy(player))) {
                return;
            }

            BlockPos frontPos = shopPos;
            float yaw = player.getYRot();
            float pitch = player.getXRot();

            BlockState state = targetLevel.getBlockState(shopPos);
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                frontPos = shopPos.relative(facing);
                yaw = facing.getOpposite().toYRot();
                pitch = 0.0F;
            }

            BlockPos safePos = isSafeTeleportPos(targetLevel, frontPos) ? frontPos : shopPos.above();
            if (!isSafeTeleportPos(targetLevel, safePos)) {
                return;
            }

            double tpX = safePos.getX() + 0.5D;
            double tpY = safePos.getY();
            double tpZ = safePos.getZ() + 0.5D;
            if (!Double.isFinite(tpX) || !Double.isFinite(tpY) || !Double.isFinite(tpZ)) {
                return;
            }

            player.teleportTo(targetLevel, tpX, tpY, tpZ, Set.of(), yaw, pitch, false);
        });
    }

    private static boolean isSafeTeleportPos(ServerLevel level, BlockPos pos) {
        BlockPos headPos = pos.above();
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(headPos)) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(headPos);
        if (!feet.getFluidState().isEmpty() || !head.getFluidState().isEmpty()) {
            return false;
        }
        if (below.is(Blocks.LAVA) || below.is(Blocks.MAGMA_BLOCK) || feet.is(BlockTags.FIRE)) {
            return false;
        }
        return feet.getCollisionShape(level, pos).isEmpty() && head.getCollisionShape(level, headPos).isEmpty();
    }
}
