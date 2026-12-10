package de.bigbull.marketblocks.client.event;

import de.bigbull.marketblocks.Constants;

import com.mojang.blaze3d.platform.InputConstants;
import de.bigbull.marketblocks.client.render.NeoForgeSingleOfferShopBlockEntityRenderer;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.client.screen.MarketplaceScreen;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.feature.singleoffer.client.render.SingleOfferShopRenderState;
import de.bigbull.marketblocks.feature.singleoffer.client.screen.SingleOfferShopScreen;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.feature.trader.client.ShopBuyerRenderer;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Registers client screens, renderers, keybindings, and block properties on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class ClientEvents {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "marketblocks"));
    private static final KeyMapping OPEN_MARKETPLACE = new KeyMapping(
            "key.marketblocks.open_marketplace",
            InputConstants.KEY_K,
            CATEGORY);

    @SubscribeEvent
    public static void registerClientRegistries(RegisterEvent event) {
        event.register(ClientRegistries.MENU_SCREEN, helper -> {
            helper.register(BuiltInRegistries.MENU.getKey(RegistriesInit.SINGLE_OFFER_SHOP_MENU.get()),
                    (MenuScreens.ScreenConstructor<SingleOfferShopMenu, SingleOfferShopScreen>) SingleOfferShopScreen::new);
            helper.register(BuiltInRegistries.MENU.getKey(RegistriesInit.MARKETPLACE_MENU.get()),
                    (MenuScreens.ScreenConstructor<MarketplaceMenu, MarketplaceScreen>) MarketplaceScreen::new);
        });
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> helper.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(RegistriesInit.SINGLE_OFFER_SHOP_BLOCK_ENTITY.get()),
                (BlockEntityRendererProvider<SingleOfferShopBlockEntity, SingleOfferShopRenderState>) NeoForgeSingleOfferShopBlockEntityRenderer::new));
        event.register(ClientRegistries.ENTITY_RENDERER, helper -> helper.register(
                BuiltInRegistries.ENTITY_TYPE.getKey(RegistriesInit.SHOP_BUYER.get()),
                (EntityRendererProvider<ShopBuyerEntity>) ShopBuyerRenderer::new));
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(OPEN_MARKETPLACE);
    }

    public static KeyMapping getOpenMarketplaceKey() {
        return OPEN_MARKETPLACE;
    }
}
