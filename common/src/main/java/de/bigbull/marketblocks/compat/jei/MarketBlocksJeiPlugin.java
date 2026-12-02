package de.bigbull.marketblocks.compat.jei;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.GuiExtraAreaProvider;
import de.bigbull.marketblocks.feature.marketplace.client.screen.MarketplaceScreen;
import de.bigbull.marketblocks.feature.singleoffer.client.screen.SingleOfferShopScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.List;

@JeiPlugin
public class MarketBlocksJeiPlugin implements IModPlugin {
    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registerHandler(registration, SingleOfferShopScreen.class);
        registerHandler(registration, MarketplaceScreen.class);
    }

    private static <M extends AbstractContainerMenu, T extends AbstractContainerScreen<M> & GuiExtraAreaProvider> void registerHandler(
            IGuiHandlerRegistration registration, Class<T> screenClass) {
        registration.addGuiContainerHandler(screenClass, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(T containerScreen) {
                return containerScreen.getExtraAreas();
            }
        });
    }
}
