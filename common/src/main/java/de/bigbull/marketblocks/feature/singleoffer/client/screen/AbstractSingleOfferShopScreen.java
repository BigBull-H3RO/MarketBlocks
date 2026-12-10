package de.bigbull.marketblocks.feature.singleoffer.client.screen;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.feature.singleoffer.network.SwitchTabPacket;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.ShopMenu;
import de.bigbull.marketblocks.feature.singleoffer.menu.ShopTab;
import de.bigbull.marketblocks.client.gui.GuiExtraAreaProvider;
import de.bigbull.marketblocks.client.gui.IconButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Base container screen providing shared side-tab navigation for single-offer shops.
 */
public abstract class AbstractSingleOfferShopScreen<T extends AbstractContainerMenu>
        extends AbstractContainerScreen<T> implements GuiExtraAreaProvider {

    public int getGuiLeft() {
        return this.leftPos;
    }

    public int getGuiTop() {
        return this.topPos;
    }

    protected static final WidgetSprites BUTTON_SPRITES = new WidgetSprites(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button_disabled"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button_highlighted"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button_selected"));

    protected static final WidgetSprites TAB_BUTTON_SPRITES = new WidgetSprites(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "tab_button/tab"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "tab_button/tab"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "tab_button/tab"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "tab_button/tab_selected"));

    private static final Identifier OFFERS_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/singleoffer/home.png");
    private static final Identifier INVENTORY_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/singleoffer/inventory.png");
    private static final Identifier SETTINGS_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/settings.png");
    private static final Identifier LOG_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/log.png");

    protected static final int SIDE_TAB_WIDTH = 30;
    protected static final int SIDE_TAB_SELECTED_WIDTH_OFFSET = 5;
    protected static final int SIDE_TAB_HEIGHT = 26;
    protected static final int SIDE_TAB_X_OFFSET = -7;

    protected static final int SIDE_TAB_OFFERS_Y = -4;
    protected static final int SIDE_TAB_INVENTORY_Y = 26;
    protected static final int SIDE_TAB_SETTINGS_Y = 56;
    protected static final int SIDE_TAB_LOG_Y = 127;

    private boolean lastIsOwner;
    protected List<IconButton> sideTabs = new ArrayList<>();

    protected AbstractSingleOfferShopScreen(T menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    protected AbstractSingleOfferShopScreen(T menu, Inventory inv, Component title, int imageWidth, int imageHeight) {
        super(menu, inv, title, imageWidth, imageHeight);
    }

    protected boolean isOwner() {
        if (menu instanceof ShopMenu shopMenu) {
            return shopMenu.isOwner();
        }
        return false;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        lastIsOwner = isOwner();
    }

    protected void createTabButtons(int x, int y, ShopTab selectedTab, Runnable onOffers, Runnable onInventory,
            Runnable onSettings, Runnable onLog,
            boolean inventoryEnabled, boolean settingsEnabled, boolean logEnabled) {
        sideTabs.clear();
        int tabX = x + SIDE_TAB_X_OFFSET;

        sideTabs.add(createSideTab(tabX, y + SIDE_TAB_OFFERS_Y, OFFERS_ICON,
                Component.translatable("gui.marketblocks.offers_tab"),
                selectedTab == ShopTab.OFFERS, onOffers, true));

        Component inventoryTooltip = inventoryEnabled
                ? Component.translatable("gui.marketblocks.inventory_tab")
                : Component.translatable("gui.marketblocks.inventory_admin_disabled");
        sideTabs.add(createSideTab(tabX, y + SIDE_TAB_INVENTORY_Y, INVENTORY_ICON,
                inventoryTooltip, selectedTab == ShopTab.INVENTORY, onInventory, inventoryEnabled));

        sideTabs.add(createSideTab(tabX, y + SIDE_TAB_SETTINGS_Y, SETTINGS_ICON,
                Component.translatable("gui.marketblocks.settings_tab"),
                selectedTab == ShopTab.SETTINGS, onSettings, settingsEnabled));

        sideTabs.add(createSideTab(tabX, y + SIDE_TAB_LOG_Y, LOG_ICON,
                Component.translatable("gui.marketblocks.log_tab"),
                selectedTab == ShopTab.LOG, onLog, logEnabled));
    }

    private IconButton createSideTab(int x, int y, Identifier icon, Component tooltip,
            boolean selected, Runnable onClick, boolean active) {
        int width = SIDE_TAB_WIDTH + (selected ? SIDE_TAB_SELECTED_WIDTH_OFFSET : 0);
        IconButton button = new IconButton(
                x, y, width, SIDE_TAB_HEIGHT,
                TAB_BUTTON_SPRITES, icon,
                b -> {
                    if (!selected) {
                        onClick.run();
                    }
                },
                tooltip,
                () -> selected)
                .withCustomBackground(35, 27, -3, 0, 0)
                .withIconOffset(0, 0)
                .withSelectedIconOffset(0, 0)
                .withMouseTooltip();
        button.active = active;
        return button;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        for (IconButton tab : sideTabs) {
            if (tab.mouseClicked(event, doubleClick)) {
                return true;
            }
            if (tab.isVisible() && tab.isMouseOver(event.x(), event.y())) {
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public List<Rect2i> getExtraAreas() {
        if (sideTabs.isEmpty()) {
            return Collections.emptyList();
        }
        List<Rect2i> areas = new ArrayList<>();
        for (IconButton tab : sideTabs) {
            if (tab.isVisible()) {
                int width = Math.max(tab.getWidth(), 35);
                int height = Math.max(tab.getHeight(), 27);
                areas.add(new Rect2i(tab.getX(), tab.getY(), width, height));
            }
        }
        return areas;
    }

    protected void switchTab(ShopTab tab) {
        if (menu instanceof ShopMenu shopMenu && (shopMenu.isOwner() || shopMenu.isOperator())) {
            SingleOfferShopBlockEntity blockEntity = shopMenu.getBlockEntity();
            NetworkHandler.sendToServer(new SwitchTabPacket(blockEntity.getBlockPos(), tab));
        }
    }

    protected void renderOwnerInfo(GuiGraphicsExtractor guiGraphics, SingleOfferShopBlockEntity blockEntity, boolean isOwner,
            int imageWidth) {
        if (blockEntity.getOwnerId() == null) {
            return;
        }
        if (!isOwner && blockEntity.getOwnerName() != null && !blockEntity.getOwnerName().isBlank()) {
            String names = blockEntity.getOwnerName();
            if (!blockEntity.getAdditionalOwners().isEmpty()) {
                names += ", " + String.join(", ", blockEntity.getAdditionalOwners().values());
            }
            Component ownerText = Component.translatable("gui.marketblocks.owner", names);
            int ownerWidth = font.width(ownerText);
            guiGraphics.text(font, ownerText, imageWidth - ownerWidth - 8, 6, 0xFF404040, false);
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        boolean owner = isOwner();
        if (owner != lastIsOwner) {
            init();
        }
    }

    protected void playSound(SoundEvent sound) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), 1.0F, 1.0F));
    }
}
