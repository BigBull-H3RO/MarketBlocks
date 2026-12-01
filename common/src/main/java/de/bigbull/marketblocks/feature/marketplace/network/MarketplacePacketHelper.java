package de.bigbull.marketblocks.feature.marketplace.network;

import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Shared server-side edit-permission and sync helpers for marketplace packets.
 */
final class MarketplacePacketHelper {
    private MarketplacePacketHelper() {
    }

    static boolean canMutateInMenu(ServerPlayer player) {
        return MarketplaceManager.get().canMutate(player)
                && player.containerMenu instanceof MarketplaceMenu menu
                && menu.isEditor();
    }

    static void handleMutation(PacketContext context, Function<ServerPlayer, MarketplaceManager.MutationResult<?>> action) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !canMutateInMenu(player)) {
                return;
            }
            MarketplaceManager.MutationResult<?> result = action.apply(player);
            if (result.isSuccess()) {
                MarketplaceManager.get().syncOpenViewers(player);
            } else {
                player.sendSystemMessage(result.errorMessage());
            }
        });
    }

    static void handleBooleanMutation(PacketContext context, Predicate<ServerPlayer> action) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !canMutateInMenu(player)) {
                return;
            }
            if (action.test(player)) {
                MarketplaceManager.get().syncOpenViewers(player);
            }
        });
    }
}
