package de.bigbull.marketblocks.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.feature.singleoffer.block.ShopChestSecurity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * Protects vanilla chests linked to active shop I/O sides on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public class ChestSecurityHandler {

    @SubscribeEvent
    public static void onChestPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()
                || !SingleOfferConfig.ENABLE_CHEST_EXTENSION.get()) {
            return;
        }

        BlockState state = event.getPlacedBlock();
        if (!(state.getBlock() instanceof ChestBlock)) {
            return;
        }

        if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            Direction dir = ChestBlock.getConnectedDirection(state);
            BlockPos otherPos = event.getPos().relative(dir);
            if (ShopChestSecurity.isAdjacentToProtectedShopSide(level, event.getPos())
                    || ShopChestSecurity.isAdjacentToProtectedShopSide(level, otherPos)) {
                level.invalidateCapabilities(event.getPos());
                if (level.isLoaded(otherPos)) {
                    level.invalidateCapabilities(otherPos);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player player = event.getEntity();
        if (level.isClientSide() && player != null
                && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity
                && !ShopChestSecurity.canAccessChest(level, pos, player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            if (!level.isClientSide() && player != null) {
                player.sendOverlayMessage(Component.translatable("message.marketblocks.chest.locked"));
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) {
            return;
        }
        BlockState state = event.getState();
        if (state.getBlock() instanceof ChestBlock
                && !ShopChestSecurity.canAccessChest(level, event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
            Player player = event.getPlayer();
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.marketblocks.chest.locked"));
            }
        }
    }
}
