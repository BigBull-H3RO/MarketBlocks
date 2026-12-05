package de.bigbull.marketblocks.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.notification.PendingNotificationsSavedData;
import de.bigbull.marketblocks.feature.trader.ShopBuyerSpawner;
import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import de.bigbull.marketblocks.feature.trader.network.TeleportRequestPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Set;

/**
 * Handles server lifecycle, tick, reload, and login sync events on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public final class MarketBlocksLifecycleEvents {

    private MarketBlocksLifecycleEvents() {
    }

    @SubscribeEvent
    public static void handleServerStart(ServerAboutToStartEvent event) {
        MarketplaceManager.get().initialize(event.getServer());
        TraderEconomyManager.get().load();
    }

    @SubscribeEvent
    public static void handleServerStop(ServerStoppingEvent event) {
        MarketplaceManager.get().shutdown();
        ShopBuyerSpawner.clearAll();
        TraderEconomyManager.get().clearCache();
        TeleportRequestPacket.clearCooldowns();
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "trader_economy"),
                (barrier, resourceManager, backgroundExecutor,
                gameExecutor) -> barrier.wait(null).thenRunAsync(() -> {
                    MarketplaceManager.get().onDatapackReload();
                    TraderEconomyManager.get().load();
                }, gameExecutor));
    }

    @SubscribeEvent
    public static void handleServerTick(ServerTickEvent.Post event) {
        MarketplaceManager.get().tick();
    }

    @SubscribeEvent
    public static void handleLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            ShopBuyerSpawner.tick(serverLevel);
        }
    }

    @SubscribeEvent
    public static void handlePlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MarketplaceLinkSavedData.get(player.serverLevel()).syncToPlayer(player);
            PendingNotificationsSavedData data = PendingNotificationsSavedData.get(player.serverLevel());
            Set<BlockPos> emptyShops = data.getAndClearOutOfStock(player.getUUID());
            Set<BlockPos> fullShops = data.getAndClearOutputFull(player.getUUID());

            if (!emptyShops.isEmpty()) {
                player.sendSystemMessage(
                        Component.translatable("gui.marketblocks.notifications.login.out_of_stock", emptyShops.size()));
                for (BlockPos pos : emptyShops) {
                    player.sendSystemMessage(Component.translatable("gui.marketblocks.notifications.login.coordinate",
                            pos.getX(), pos.getY(), pos.getZ()));
                }
            }
            if (!fullShops.isEmpty()) {
                player.sendSystemMessage(
                        Component.translatable("gui.marketblocks.notifications.login.output_full", fullShops.size()));
                for (BlockPos pos : fullShops) {
                    player.sendSystemMessage(Component.translatable("gui.marketblocks.notifications.login.coordinate",
                            pos.getX(), pos.getY(), pos.getZ()));
                }
            }
        }
    }
}
