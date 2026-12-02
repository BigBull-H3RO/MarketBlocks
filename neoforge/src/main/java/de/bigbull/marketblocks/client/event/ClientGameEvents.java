package de.bigbull.marketblocks.client.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.compat.journeymap.JourneyMapCompat;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;

import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceOpenRequestPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;

import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Handles gameplay-related client events.
 * Currently listens for the custom "Open Marketplace" keybind and sends a
 * packet
 * to the server to open the UI when pressed.
 */
@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class ClientGameEvents {
    private ClientGameEvents() {
    }

    @SubscribeEvent
    public static void handleClientTick(ClientTickEvent.Post event) {
        while (ClientEvents.getOpenMarketplaceKey().consumeClick()) {
            if (MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
                NetworkHandler.sendToServer(new MarketplaceOpenRequestPacket());
            } else {
                Minecraft.getInstance().gui.setOverlayMessage(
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
    }

    @SubscribeEvent
    public static void onItemTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        de.bigbull.marketblocks.client.tooltip.TradeStandTooltipHandler.appendTooltip(event.getItemStack(), event.getToolTip());
    }
}
