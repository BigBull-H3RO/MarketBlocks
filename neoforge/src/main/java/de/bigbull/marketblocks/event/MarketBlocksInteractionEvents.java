package de.bigbull.marketblocks.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Handles interactions and break protection for shop and marketplace-linked blocks.
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public final class MarketBlocksInteractionEvents {

    private MarketBlocksInteractionEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        GlobalPos globalPos = GlobalPos.of(level.dimension(), event.getPos());
        if (level.isClientSide()) {
            if (MarketplaceClientState.isLinked(globalPos)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (MarketplaceLinkSavedData.get(player.level()).isLinked(globalPos)) {
            MarketplaceManager.get().openShop(player);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onBlockBreakProtection(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide() || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }

        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        if (event.getLevel() instanceof Level level
                && (state.getBlock() instanceof BaseShopBlock || state.is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get()))) {
            if (!BaseShopBlock.canPlayerDestroy(level, pos, player, true)) {
                event.setCanceled(true);
                return;
            }
        }
        GlobalPos globalPos = GlobalPos.of(player.level().dimension(), pos);
        if (MarketplaceLinkSavedData.get(player.level()).isLinked(globalPos)
                && !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            player.sendSystemMessage(Component.translatable("command.marketblocks.break.denied"));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLinkedBlockBroken(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide() || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }

        GlobalPos globalPos = GlobalPos.of(player.level().dimension(), event.getPos());
        MarketplaceLinkSavedData linkData = MarketplaceLinkSavedData.get(player.level());
        if (linkData.removeLink(globalPos)) {
            linkData.syncToAll(player.level().getServer());
            player.sendSystemMessage(Component.translatable("command.marketblocks.break.unlinked"));
        }
    }
}
