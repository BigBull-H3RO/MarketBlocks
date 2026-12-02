package de.bigbull.marketblocks.client.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.tooltip.TradeStandTooltipHandler;
import de.bigbull.marketblocks.compat.journeymap.JourneyMapCompat;
import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceOpenRequestPacket;
import de.bigbull.marketblocks.feature.visual.render.VisualShopNpcRenderer;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Handles client tick keybinds, logout cleanup, and item tooltips on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class ClientGameEvents {
    private ClientGameEvents() {
    }

    @SubscribeEvent
    public static void handleClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (ClientEvents.getOpenMarketplaceKey().consumeClick()) {
            if (mc.player == null || mc.getConnection() == null) {
                continue;
            }
            if (MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
                NetworkHandler.sendToServer(new MarketplaceOpenRequestPacket());
            } else if (mc.gui != null) {
                mc.gui.setOverlayMessage(
                        Component.translatable("message.marketblocks.marketplace.disabled").withStyle(ChatFormatting.RED),
                        false);
            }
        }
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TomlConfigManager.onClientDisconnect();
        MarketplaceClientState.reset();
        JourneyMapCompat.clearMarkers();
        VisualShopNpcRenderer.clearAnimationStates();
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        TradeStandTooltipHandler.appendTooltip(event.getItemStack(), event.getToolTip());
    }
}
