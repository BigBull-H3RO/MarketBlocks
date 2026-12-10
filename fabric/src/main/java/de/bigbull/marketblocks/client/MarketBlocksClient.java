package de.bigbull.marketblocks.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.bigbull.marketblocks.client.tooltip.TradeStandTooltipHandler;
import de.bigbull.marketblocks.compat.journeymap.JourneyMapCompat;
import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import de.bigbull.marketblocks.core.config.network.ConfigSyncPacket;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.client.screen.MarketplaceScreen;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.feature.marketplace.network.LinkedBlocksSyncPacket;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceOpenRequestPacket;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceSyncPacket;
import de.bigbull.marketblocks.feature.singleoffer.client.render.SingleOfferShopBlockEntityRenderer;
import de.bigbull.marketblocks.feature.singleoffer.client.render.SingleOfferShopRenderState;
import de.bigbull.marketblocks.feature.singleoffer.client.screen.SingleOfferShopScreen;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.feature.singleoffer.network.OfferStatusPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.TransactionLogSyncPacket;
import de.bigbull.marketblocks.feature.trader.client.ShopBuyerRenderer;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import de.bigbull.marketblocks.feature.trader.network.TradeBookOpenPacket;
import de.bigbull.marketblocks.feature.visual.render.VisualShopNpcRenderer;
import de.bigbull.marketblocks.feature.waypoint.network.CreateWaypointPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.fabricmc.api.ClientModInitializer;
import de.bigbull.marketblocks.Constants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

public class MarketBlocksClient implements ClientModInitializer {

    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "marketblocks"));

    public static final KeyMapping OPEN_MARKETPLACE = new KeyMapping(
            "key.marketblocks.open_marketplace",
            InputConstants.KEY_K,
            CATEGORY);

    @Override
    public void onInitializeClient() {
        Registry.register(BuiltInClientRegistries.MENU_SCREEN,
                BuiltInRegistries.MENU.getKey(RegistriesInit.SINGLE_OFFER_SHOP_MENU.get()),
                (MenuScreens.ScreenConstructor<SingleOfferShopMenu, SingleOfferShopScreen>) SingleOfferShopScreen::new);
        Registry.register(BuiltInClientRegistries.MENU_SCREEN,
                BuiltInRegistries.MENU.getKey(RegistriesInit.MARKETPLACE_MENU.get()),
                (MenuScreens.ScreenConstructor<MarketplaceMenu, MarketplaceScreen>) MarketplaceScreen::new);

        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(RegistriesInit.SINGLE_OFFER_SHOP_BLOCK_ENTITY.get()),
                (BlockEntityRendererProvider<SingleOfferShopBlockEntity, SingleOfferShopRenderState>) SingleOfferShopBlockEntityRenderer::new);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                BuiltInRegistries.ENTITY_TYPE.getKey(RegistriesInit.SHOP_BUYER.get()),
                (EntityRendererProvider<ShopBuyerEntity>) ShopBuyerRenderer::new);

        FabricBlockOutlineHandler.init();

        ItemTooltipCallback.EVENT.register((stack, context, type, lines) ->
                TradeStandTooltipHandler.appendTooltip(stack, lines));

        KeyMappingHelper.registerKeyMapping(OPEN_MARKETPLACE);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_MARKETPLACE.consumeClick()) {
                if (client.player == null || client.getConnection() == null) {
                    continue;
                }
                if (MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
                    NetworkHandler.sendToServer(new MarketplaceOpenRequestPacket());
                } else {
                    client.player.sendOverlayMessage(
                            Component.translatable("message.marketblocks.marketplace.disabled").withStyle(ChatFormatting.RED));
                }
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(OfferStatusPacket.TYPE, (payload, context) ->
                OfferStatusPacket.handle(payload, makeContext(context)));
        ClientPlayNetworking.registerGlobalReceiver(TransactionLogSyncPacket.TYPE, (payload, context) ->
                TransactionLogSyncPacket.handle(payload, makeContext(context)));
        ClientPlayNetworking.registerGlobalReceiver(MarketplaceSyncPacket.TYPE, (payload, context) ->
                MarketplaceSyncPacket.handle(payload, makeContext(context)));
        ClientPlayNetworking.registerGlobalReceiver(LinkedBlocksSyncPacket.TYPE, (payload, context) ->
                LinkedBlocksSyncPacket.handle(payload, makeContext(context)));
        ClientPlayNetworking.registerGlobalReceiver(TradeBookOpenPacket.TYPE, (payload, context) ->
                TradeBookOpenPacket.handle(payload, makeContext(context)));
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncPacket.TYPE, (payload, context) ->
                ConfigSyncPacket.handle(payload, makeContext(context)));
        ClientPlayNetworking.registerGlobalReceiver(CreateWaypointPacket.TYPE, (payload, context) ->
                CreateWaypointPacket.handle(payload, makeContext(context)));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            TomlConfigManager.onClientDisconnect();
            MarketplaceClientState.reset();
            JourneyMapCompat.clearMarkers();
            VisualShopNpcRenderer.clearAnimationStates();
        });
    }

    private PacketContext makeContext(ClientPlayNetworking.Context context) {
        return new PacketContext() {
            @Override
            public Player player() {
                return context.player();
            }

            @Override
            public void enqueueWork(Runnable runnable) {
                context.client().execute(runnable);
            }
        };
    }
}
