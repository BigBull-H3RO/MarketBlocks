package de.bigbull.marketblocks.feature.singleoffer.client.screen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.datafixers.util.Pair;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.AdminModeToggleButton;
import de.bigbull.marketblocks.client.gui.CustomSlider;
import de.bigbull.marketblocks.client.gui.GuiConstants;
import de.bigbull.marketblocks.client.gui.IconButton;
import de.bigbull.marketblocks.client.gui.OfferEconomyOverlayRenderer;
import de.bigbull.marketblocks.client.gui.OfferTemplateButton;
import de.bigbull.marketblocks.core.config.ClientConfig;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.feature.marketplace.client.screen.OfferLimitsEditor;
import de.bigbull.marketblocks.feature.marketplace.client.screen.OfferPricingEditor;
import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import de.bigbull.marketblocks.feature.singleoffer.block.ShopVisualType;
import de.bigbull.marketblocks.feature.singleoffer.entity.ShopSettingsManager;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.ShopTab;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.feature.singleoffer.network.AutoFillPaymentPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.ClearTransactionLogPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.CreateOfferPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.DeleteOfferPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.UpdateSettingsPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.UpdateShopLimitsPacket;
import de.bigbull.marketblocks.feature.singleoffer.network.UpdateShopPricingPacket;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessMode;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.GeneralSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.NotificationSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.OfferItemSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.VillagerSettings;
import de.bigbull.marketblocks.feature.visual.npc.ShopVisualPlacementValidator;
import de.bigbull.marketblocks.feature.visual.npc.VisualNpcPlacementResult;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Main container screen for the single-offer shop.
 */
public class SingleOfferShopScreen extends AbstractSingleOfferShopScreen<SingleOfferShopMenu> {
    private static final Identifier OFFERS_BG = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/singleoffer/singleoffer_offers.png");
    private static final Identifier INVENTORY_BG = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/singleoffer/singleoffer_inventory.png");
    private static final Identifier SETTINGS_BG = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/singleoffer/singleoffer_settings.png");
    private static final Identifier OUT_OF_STOCK_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/out_of_stock.png");
    private static final Identifier OUTPUT_FULL_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/singleoffer/output_full.png");
    private static final Identifier SHOP_PAUSED_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/singleoffer/shop_paused.png");
    private static final Identifier CREATE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/create.png");
    private static final Identifier DELETE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/delete.png");
    private static final Identifier CREATE_DISABLED_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/create_disabled.png");
    private static final Identifier DELETE_DISABLED_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/delete_disabled.png");
    private static final Identifier CLEAR_LOG = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/clear_log.png");
    private static final Identifier RESET_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/reset.png");
    private static final Identifier INPUT_OUTPUT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/singleoffer/input_output.png");
    private static final Identifier LIMITS_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/edit_limits.png");
    private static final Identifier PRICING_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/edit_pricing.png");
    private static final WidgetSprites BUTTON_SPRITES_18 = new WidgetSprites(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "18x18/button"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "18x18/button_disabled"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "18x18/button_highlighted"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "18x18/button_selected"));

    private static final int OWNER_HEAD_X_OFFSET = 13;
    private static final int OWNER_HEAD_Y_OFFSET = 5;

    private static final int ADMIN_ECONOMY_BUTTON_SIZE = 20;
    private static final int ADMIN_ECONOMY_BUTTON_GAP = 2;
    private static final int ADMIN_ECONOMY_LIMITS_X_OFFSET = 130;
    private static final int ADMIN_ECONOMY_LIMITS_Y_OFFSET = -22;
    private static final int ADMIN_ECONOMY_PRICING_X_OFFSET = ADMIN_ECONOMY_LIMITS_X_OFFSET
            + ADMIN_ECONOMY_BUTTON_SIZE + ADMIN_ECONOMY_BUTTON_GAP;
    private static final int ADMIN_ECONOMY_PRICING_Y_OFFSET = ADMIN_ECONOMY_LIMITS_Y_OFFSET;

    private record IconRect(int x, int y, int width, int height) {
    }

    private static final IconRect STATUS_ICON_RECT = new IconRect(82, 50, 28, 21);

    private ShopTab lastTab;
    private boolean lastHasOffer;
    private int lastMenuFlags;
    private boolean lastAdminShop;
    private SettingsCategory activeSettingsCategory = SettingsCategory.GENERAL;

    private OfferTemplateButton offerButton;
    private EditBox nameField;
    private EditBox npcNameField;
    private EditBox playerSkinNameField;

    private List<IconButton> categoryTabs = new ArrayList<>();
    private final List<IconButton> adminEconomyButtons = new ArrayList<>();
    private final List<OfferEconomyOverlayRenderer.HoverRegion> economyHoverRegions = new ArrayList<>();

    private GeneralSettings originalGeneral;
    private VillagerSettings originalVillager;
    private OfferItemSettings originalOfferItem;
    private IoSettings originalIo;
    private AccessSettings originalAccess;
    private NotificationSettings originalNotification;
    private Button saveButton;

    private GeneralSettings.Draft generalDraft;
    private VillagerSettings.Draft villagerDraft;
    private OfferItemSettings.Draft offerItemDraft;
    private IoSettings.Draft ioDraft;
    private AccessSettings.Draft accessDraft;
    private NotificationSettings.Draft notificationDraft;

    private VisualNpcPlacementResult visualPlacementResult = VisualNpcPlacementResult.OK;

    private final SingleOfferOwnerListPanel ownerListPanel = new SingleOfferOwnerListPanel();
    private final SingleOfferTransactionLogPanel logPanel = new SingleOfferTransactionLogPanel();
    private int lastSettingsVersion = -1;

    public SingleOfferShopScreen(SingleOfferShopMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, GuiConstants.IMAGE_WIDTH, GuiConstants.IMAGE_HEIGHT);
        this.inventoryLabelY = GuiConstants.PLAYER_INV_LABEL_Y;
    }

    @Override
    protected void init() {
        super.init();
        discardUnsavedSettings();
        lastTab = menu.getActiveTab();
        if (!menu.canUseTab(lastTab)) {
            menu.setActiveTabClient(ShopTab.OFFERS);
            lastTab = ShopTab.OFFERS;
        }
        lastHasOffer = menu.getBlockEntity().hasOffer();
        lastMenuFlags = menu.getFlags();
        lastAdminShop = menu.getBlockEntity().isAdminShopEnabled();
        lastSettingsVersion = menu.getBlockEntity().getSettingsVersion();
        sideTabs.clear();
        if (canUseManagementTabs()) {
            createTabButtons(leftPos + imageWidth + 4, topPos + 8, lastTab,
                    () -> switchTab(ShopTab.OFFERS),
                    () -> switchTab(ShopTab.INVENTORY),
                    () -> switchTab(ShopTab.SETTINGS),
                    () -> switchTab(ShopTab.LOG),
                    isInventoryTabEnabled(),
                    menu.canUseTab(ShopTab.SETTINGS),
                    menu.canUseTab(ShopTab.LOG));
        }
        buildCurrentTabUI();
    }

    @Override
    public void containerTick() {
        super.containerTick();
        ShopTab current = menu.getActiveTab();
        boolean offerChanged = menu.getBlockEntity().hasOffer() != lastHasOffer;
        boolean flagsChanged = menu.getFlags() != lastMenuFlags;
        boolean adminShopChanged = menu.getBlockEntity().isAdminShopEnabled() != lastAdminShop;
        int currentSettingsVersion = menu.getBlockEntity().getSettingsVersion();
        boolean settingsVersionChanged = currentSettingsVersion != lastSettingsVersion;

        if (settingsVersionChanged) {
            lastSettingsVersion = currentSettingsVersion;
            lastAdminShop = menu.getBlockEntity().isAdminShopEnabled();
            if (current == ShopTab.SETTINGS) {
                syncServerSettings(menu.getBlockEntity());
            } else if (current == ShopTab.OFFERS) {
                rebuildUI();
            } else {
                discardUnsavedSettings();
            }
            return;
        }

        if (flagsChanged || adminShopChanged) {
            lastMenuFlags = menu.getFlags();
            lastAdminShop = menu.getBlockEntity().isAdminShopEnabled();
            if (!menu.canUseTab(current)) {
                switchTab(ShopTab.OFFERS);
            } else {
                rebuildUI();
            }
            return;
        }

        if (!menu.canUseTab(current)) {
            switchTab(ShopTab.OFFERS);
            return;
        }

        if (current != lastTab) {
            if (lastTab == ShopTab.SETTINGS && current != ShopTab.SETTINGS) {
                discardUnsavedSettings();
            }
            lastTab = current;
            lastHasOffer = menu.getBlockEntity().hasOffer();
            rebuildUI();
            return;
        }

        if (offerChanged) {
            lastHasOffer = menu.getBlockEntity().hasOffer();
            if (current == ShopTab.OFFERS) {
                rebuildUI();
            }
        }
    }

    @Override
    protected void switchTab(ShopTab tab) {
        if (!menu.canUseTab(tab)) {
            return;
        }
        if (lastTab == ShopTab.SETTINGS && tab != ShopTab.SETTINGS) {
            discardUnsavedSettings();
        }
        menu.setActiveTabClient(tab);
        lastTab = tab;
        rebuildUI();
        super.switchTab(tab);
    }

    private void rebuildUI() {
        clearWidgets();
        sideTabs.clear();
        adminEconomyButtons.clear();
        economyHoverRegions.clear();
        if (canUseManagementTabs()) {
            createTabButtons(leftPos + imageWidth + 4, topPos + 8, menu.getActiveTab(),
                    () -> switchTab(ShopTab.OFFERS),
                    () -> switchTab(ShopTab.INVENTORY),
                    () -> switchTab(ShopTab.SETTINGS),
                    () -> switchTab(ShopTab.LOG),
                    isInventoryTabEnabled(),
                    menu.canUseTab(ShopTab.SETTINGS),
                    menu.canUseTab(ShopTab.LOG));
        }
        buildCurrentTabUI();
    }

    private void buildCurrentTabUI() {
        switch (menu.getActiveTab()) {
            case OFFERS -> buildOffersUI();
            case INVENTORY -> {
            }
            case SETTINGS -> buildSettingsUI();
            case LOG -> buildLogUI();
        }
    }

    private void buildOffersUI() {
        adminEconomyButtons.clear();
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        boolean isOwner = menu.isOwner();
        offerButton = addRenderableWidget(new OfferTemplateButton(leftPos + 44, topPos + 17, b -> onOfferClicked()));
        offerButton.active = be.hasOffer();
        if (!be.hasOffer()) {
            if (menu.canManageOffer()) {
                IconButton createBtn = addRenderableWidget(new IconButton(leftPos + 143, topPos + 17, 20, 20, BUTTON_SPRITES, CREATE_ICON,
                        b -> createOffer(), Component.translatable("gui.marketblocks.create_offer"), () -> false)
                        .withDisabledIcon(CREATE_DISABLED_ICON));
                if (menu.isShopLimitReached()) {
                    createBtn.active = false;
                    int maxShops = SingleOfferConfig.MAX_SHOPS_PER_PLAYER.get();
                    createBtn.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.error.shop_limit_reached", maxShops)));
                }
            }
        } else {
            if (isOwner) {
                addRenderableWidget(new IconButton(leftPos + 143, topPos + 17, 20, 20, BUTTON_SPRITES, DELETE_ICON,
                        b -> deleteOffer(), Component.translatable("gui.marketblocks.delete_offer"), () -> false)
                        .withDisabledIcon(DELETE_DISABLED_ICON));
            }
            if (be.isAdminShopEnabled() && canToggleAdminShop()) {
                IconButton limitsBtn = addRenderableWidget(new IconButton(
                        leftPos + ADMIN_ECONOMY_LIMITS_X_OFFSET,
                        topPos + ADMIN_ECONOMY_LIMITS_Y_OFFSET,
                        ADMIN_ECONOMY_BUTTON_SIZE,
                        ADMIN_ECONOMY_BUTTON_SIZE,
                        BUTTON_SPRITES,
                        LIMITS_ICON,
                        b -> openLimitsEditor(),
                        Component.translatable("gui.marketblocks.marketplace.inline.limits"),
                        () -> false));
                IconButton pricingBtn = addRenderableWidget(new IconButton(
                        leftPos + ADMIN_ECONOMY_PRICING_X_OFFSET,
                        topPos + ADMIN_ECONOMY_PRICING_Y_OFFSET,
                        ADMIN_ECONOMY_BUTTON_SIZE,
                        ADMIN_ECONOMY_BUTTON_SIZE,
                        BUTTON_SPRITES,
                        PRICING_ICON,
                        b -> openPricingEditor(),
                        Component.translatable("gui.marketblocks.marketplace.inline.pricing"),
                        () -> false));
                adminEconomyButtons.add(limitsBtn);
                adminEconomyButtons.add(pricingBtn);
            }
        }
    }

    @Override
    public List<Rect2i> getExtraAreas() {
        List<Rect2i> areas = new ArrayList<>(super.getExtraAreas());
        for (IconButton button : adminEconomyButtons) {
            if (button.visible) {
                areas.add(new Rect2i(button.getX(), button.getY(), button.getWidth(), button.getHeight()));
            }
        }
        return areas;
    }

    private void openLimitsEditor() {
        if (minecraft == null) {
            return;
        }
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        minecraft.gui.setScreen(new OfferLimitsEditor(this, be.getOfferLimit(), be.isGlobalDailyLimit(),
                (limit, globalDaily) -> NetworkHandler.sendToServer(
                        new UpdateShopLimitsPacket(be.getBlockPos(), limit, globalDaily))));
    }

    private void openPricingEditor() {
        if (minecraft == null) {
            return;
        }
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        minecraft.gui.setScreen(new OfferPricingEditor(this, be.getDemandPricing(),
                pricing -> NetworkHandler.sendToServer(new UpdateShopPricingPacket(be.getBlockPos(), pricing))));
    }

    private void buildLogUI() {
        if (menu.isPrimaryOwner()) {
            addRenderableWidget(new IconButton(
                    leftPos + 7,
                    topPos + imageHeight - 23,
                    18,
                    18,
                    BUTTON_SPRITES_18,
                    CLEAR_LOG,
                    ignored -> clearTransactionLog(),
                    Component.translatable("gui.marketblocks.log.clear"),
                    () -> false));
        }
    }

    private void buildSettingsUI() {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();

        ensureSettingsDrafts(be);
        visualPlacementResult = resolveVisualPlacementResult(be);

        boolean isOwner = menu.isOwner();
        boolean canToggleAdminShop = canToggleAdminShop();

        if (isOwner) {
            if (activeSettingsCategory == SettingsCategory.ACCESS && !menu.isPrimaryOwner()) {
                activeSettingsCategory = SettingsCategory.GENERAL;
            }
            categoryTabs = SingleOfferSettingsSections.buildCategoryButtons(this, activeSettingsCategory,
                    this::switchSettingsCategory);
        } else {
            categoryTabs.clear();
            activeSettingsCategory = SettingsCategory.GENERAL;
        }

        nameField = null;
        npcNameField = null;
        playerSkinNameField = null;

        switch (activeSettingsCategory) {
            case GENERAL -> {
                if (isOwner) {
                    nameField = SingleOfferSettingsSections.buildGeneralSection(this, generalDraft, this::markDirty);
                }
                if (canToggleAdminShop) {
                    buildAdminShopToggleButton(be);
                }
            }
            case IO -> {
                if (isOwner) {
                    SingleOfferSettingsSections.buildIoSection(this, ioDraft, this::markDirty);
                }
            }
            case VILLAGER -> {
                if (isOwner) {
                    SingleOfferSettingsSections.VillagerSectionWidgets widgets = SingleOfferSettingsSections
                            .buildVillagerSection(this, villagerDraft, visualPlacementResult, this::markDirty);
                    npcNameField = widgets.npcNameField();
                    playerSkinNameField = widgets.playerSkinNameField();
                }
            }
            case VISUALS -> {
                if (isOwner) {
                    ShopVisualType visualType = ShopVisualType.from(be.getBlockState().getBlock());
                    if (visualType != ShopVisualType.UNKNOWN) {
                        SingleOfferSettingsSections.buildOfferItemSection(this, visualType, offerItemDraft,
                                this::markDirty, this::rebuildUI);
                    }
                }
            }
            case ACCESS -> {
                if (menu.isPrimaryOwner()) {
                    SingleOfferSettingsSections.buildAccessSection(this, accessDraft, ownerListPanel,
                            true, this::saveListPanelToDraft, this::rebuildUI, this::markDirty);
                }
            }
            case NOTIFICATIONS -> SingleOfferSettingsSections.buildNotificationSection(
                    this, notificationDraft, this::markDirty);
        }

        if (isOwner) {
            buildSaveButton(be);
            buildResetButton();
        }
    }

    private void buildResetButton() {
        addRenderableWidget(new IconButton(
                leftPos + 6,
                topPos + imageHeight - 24,
                18,
                18,
                BUTTON_SPRITES_18,
                RESET_ICON,
                ignored -> resetCurrentCategorySettings(),
                Component.translatable("gui.marketblocks.settings.reset"),
                () -> false));
    }

    private void resetCurrentCategorySettings() {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        ShopSettingsManager sm = be.getSettingsManager();

        switch (activeSettingsCategory) {
            case GENERAL -> {
                generalDraft = new GeneralSettings.Draft(sm.createDefaultGeneralSettings());
                if (accessDraft != null && originalAccess != null) {
                    accessDraft.setAdminShopEnabled(originalAccess.adminShopEnabled());
                }
            }
            case IO -> ioDraft = new IoSettings.Draft(sm.createDefaultIoSettings());
            case VILLAGER -> villagerDraft = new VillagerSettings.Draft(sm.createDefaultVillagerSettings());
            case VISUALS -> offerItemDraft = new OfferItemSettings.Draft(sm.createDefaultOfferItemSettings());
            case ACCESS -> {
                if (!menu.isPrimaryOwner()) {
                    return;
                }
                boolean adminEnabled = accessDraft != null && accessDraft.adminShopEnabled();
                UUID ownerId = accessDraft != null ? accessDraft.ownerId() : null;
                String ownerName = accessDraft != null ? accessDraft.ownerName() : "";
                accessDraft = new AccessSettings.Draft(new AccessSettings(
                        adminEnabled, ownerId, ownerName, Map.of(), AccessMode.WHITELIST, Map.of()));
                ownerListPanel.clearData();
            }
            case NOTIFICATIONS -> notificationDraft = new NotificationSettings.Draft(sm.createDefaultNotificationSettings());
        }
        markDirty();
        rebuildUI();
    }

    private void buildSaveButton(SingleOfferShopBlockEntity be) {
        saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.marketblocks.save"), b -> {
            ensureSettingsDrafts(be);
            if (nameField != null) {
                generalDraft.setShopName(nameField.getValue());
            }
            if (npcNameField != null) {
                villagerDraft.setNpcName(npcNameField.getValue());
            }
            if (playerSkinNameField != null) {
                villagerDraft.setPlayerSkinName(playerSkinNameField.getValue());
            }

            GeneralSettings general = generalDraft.toSettings();
            VillagerSettings villager = villagerDraft.toSettings();
            OfferItemSettings offerItem = offerItemDraft.toSettings();
            IoSettings io = ioDraft.toSettings();

            if (menu.isPrimaryOwner() && activeSettingsCategory == SettingsCategory.ACCESS) {
                saveListPanelToDraft();
            }

            AccessSettings access = accessDraft.toSettings();
            if (access.adminShopEnabled()) {
                access = new AccessSettings(true, null, "", Map.of(), access.accessMode(), access.accessList());
                accessDraft = new AccessSettings.Draft(access);
            }
            NotificationSettings notifications = notificationDraft.toSettings();

            be.setGeneralSettings(general, false);
            be.setVillagerSettings(villager, false);
            be.setOfferItemSettings(offerItem, false);
            be.setIoSettings(io, false);
            be.setAccessSettings(access, false);
            be.setNotificationSettings(notifications, false);

            NetworkHandler.sendToServer(new UpdateSettingsPacket(
                    be.getBlockPos(), io, general, villager, offerItem, access, notifications));

            originalGeneral = general;
            originalVillager = villager;
            originalOfferItem = offerItem;
            originalIo = io;
            originalAccess = access;
            originalNotification = notifications;
            lastAdminShop = be.isAdminShopEnabled();
            lastSettingsVersion = be.getSettingsVersion();
            updateSaveButtonState();
            rebuildUI();
        }).bounds(leftPos + imageWidth - 76, topPos + imageHeight - 24, 70, 18).build());
        updateSaveButtonState();
    }

    private void saveListPanelToDraft() {
        if (!menu.isPrimaryOwner() || accessDraft == null) {
            return;
        }
        ownerListPanel.flushToDraft(accessDraft);
    }

    private void switchSettingsCategory(SettingsCategory category) {
        if (!menu.isPrimaryOwner() && category == SettingsCategory.ACCESS) {
            return;
        }
        if (activeSettingsCategory == category) {
            return;
        }
        if (activeSettingsCategory == SettingsCategory.ACCESS) {
            saveListPanelToDraft();
        }
        if (generalDraft != null && nameField != null) {
            generalDraft.setShopName(nameField.getValue());
        }
        if (villagerDraft != null && npcNameField != null) {
            villagerDraft.setNpcName(npcNameField.getValue());
        }
        if (villagerDraft != null && playerSkinNameField != null) {
            villagerDraft.setPlayerSkinName(playerSkinNameField.getValue());
        }
        activeSettingsCategory = category;
        rebuildUI();
    }

    private void ensureSettingsDrafts(SingleOfferShopBlockEntity be) {
        if (generalDraft == null) {
            originalGeneral = be.getGeneralSettings();
            generalDraft = new GeneralSettings.Draft(originalGeneral);
        }
        if (villagerDraft == null) {
            originalVillager = be.getVillagerSettings();
            villagerDraft = new VillagerSettings.Draft(originalVillager);
        }
        if (offerItemDraft == null) {
            originalOfferItem = be.getOfferItemSettings();
            offerItemDraft = new OfferItemSettings.Draft(originalOfferItem);
        }
        if (ioDraft == null) {
            originalIo = be.getIoSettings();
            ioDraft = new IoSettings.Draft(originalIo);
        }
        if (accessDraft == null) {
            originalAccess = be.getAccessSettings();
            accessDraft = new AccessSettings.Draft(originalAccess);
        }
        if (notificationDraft == null) {
            originalNotification = be.getNotificationSettings();
            notificationDraft = new NotificationSettings.Draft(originalNotification);
        }
    }

    public boolean hasUnsavedChanges() {
        return hasUnsavedChangesInGeneral()
                || hasUnsavedChangesInVillager()
                || hasUnsavedChangesInOfferItem()
                || hasUnsavedChangesInIo()
                || hasUnsavedChangesInAccess()
                || hasUnsavedChangesInNotification();
    }

    private boolean hasUnsavedChangesInGeneral() {
        return generalDraft != null && originalGeneral != null && !Objects.equals(generalDraft.toSettings(), originalGeneral);
    }

    private boolean hasUnsavedChangesInVillager() {
        return villagerDraft != null && originalVillager != null && !Objects.equals(villagerDraft.toSettings(), originalVillager);
    }

    private boolean hasUnsavedChangesInOfferItem() {
        return offerItemDraft != null && originalOfferItem != null && !Objects.equals(offerItemDraft.toSettings(), originalOfferItem);
    }

    private boolean hasUnsavedChangesInIo() {
        return ioDraft != null && originalIo != null && !Objects.equals(ioDraft.toSettings(), originalIo);
    }

    private boolean hasUnsavedChangesInAccess() {
        if (activeSettingsCategory == SettingsCategory.ACCESS) {
            saveListPanelToDraft();
        }
        return accessDraft != null && originalAccess != null && !Objects.equals(accessDraft.toSettings(), originalAccess);
    }

    private boolean hasUnsavedChangesInNotification() {
        return notificationDraft != null && originalNotification != null && !Objects.equals(notificationDraft.toSettings(), originalNotification);
    }

    private void syncServerSettings(SingleOfferShopBlockEntity be) {
        if (be == null) {
            return;
        }

        boolean nameFocused = nameField != null && nameField.isFocused();
        boolean npcNameFocused = npcNameField != null && npcNameField.isFocused();
        boolean playerSkinFocused = playerSkinNameField != null && playerSkinNameField.isFocused();

        boolean hadGeneralChanges = hasUnsavedChangesInGeneral();
        boolean hadVillagerChanges = hasUnsavedChangesInVillager();
        boolean hadOfferItemChanges = hasUnsavedChangesInOfferItem();
        boolean hadIoChanges = hasUnsavedChangesInIo();
        boolean hadAccessChanges = hasUnsavedChangesInAccess();
        boolean hadNotificationChanges = hasUnsavedChangesInNotification();

        GeneralSettings serverGeneral = be.getGeneralSettings();
        if (generalDraft == null || !hadGeneralChanges) {
            generalDraft = new GeneralSettings.Draft(serverGeneral);
            if (nameField != null && !nameFocused) {
                nameField.setValue(serverGeneral.shopName());
            } else if (nameField != null) {
                generalDraft.setShopName(nameField.getValue());
            }
        }
        originalGeneral = serverGeneral;

        VillagerSettings serverVillager = be.getVillagerSettings();
        if (villagerDraft == null || !hadVillagerChanges) {
            villagerDraft = new VillagerSettings.Draft(serverVillager);
            if (npcNameField != null && !npcNameFocused) {
                npcNameField.setValue(serverVillager.npcName());
            } else if (npcNameField != null) {
                villagerDraft.setNpcName(npcNameField.getValue());
            }
            if (playerSkinNameField != null && !playerSkinFocused) {
                playerSkinNameField.setValue(serverVillager.playerSkinName());
            } else if (playerSkinNameField != null) {
                villagerDraft.setPlayerSkinName(playerSkinNameField.getValue());
            }
        }
        originalVillager = serverVillager;

        originalOfferItem = be.getOfferItemSettings();
        if (offerItemDraft == null || !hadOfferItemChanges) {
            offerItemDraft = new OfferItemSettings.Draft(originalOfferItem);
        }

        originalIo = be.getIoSettings();
        if (ioDraft == null || !hadIoChanges) {
            ioDraft = new IoSettings.Draft(originalIo);
        }

        originalAccess = be.getAccessSettings();
        if (accessDraft == null || !hadAccessChanges) {
            accessDraft = new AccessSettings.Draft(originalAccess);
            ownerListPanel.syncWithDraft(accessDraft);
        }

        originalNotification = be.getNotificationSettings();
        if (notificationDraft == null || !hadNotificationChanges) {
            notificationDraft = new NotificationSettings.Draft(originalNotification);
        }

        visualPlacementResult = resolveVisualPlacementResult(be);
        updateSaveButtonState();

        if (!nameFocused && !npcNameFocused && !playerSkinFocused) {
            rebuildUI();
        }
    }

    public void updateSaveButtonState() {
        if (saveButton != null) {
            boolean active = hasUnsavedChanges();
            saveButton.active = active;
            saveButton.setTooltip(Tooltip.create(Component.translatable(active
                    ? "gui.marketblocks.save.active.tooltip"
                    : "gui.marketblocks.save.inactive.tooltip")));
        }
    }

    private void markDirty() {
        updateSaveButtonState();
    }

    public void discardUnsavedSettings() {
        generalDraft = null;
        villagerDraft = null;
        offerItemDraft = null;
        ioDraft = null;
        accessDraft = null;
        notificationDraft = null;
        originalGeneral = null;
        originalVillager = null;
        originalOfferItem = null;
        originalIo = null;
        originalAccess = null;
        originalNotification = null;
        nameField = null;
        npcNameField = null;
        playerSkinNameField = null;
        ownerListPanel.clearData();
        updateSaveButtonState();
    }

    private boolean canUseManagementTabs() {
        if (!menu.getBlockEntity().hasOffer()) {
            return false;
        }
        return menu.isOwner() || menu.canUseTab(ShopTab.SETTINGS) || menu.canUseTab(ShopTab.LOG)
                || menu.canUseTab(ShopTab.INVENTORY);
    }

    private boolean canToggleAdminShop() {
        return menu.isOperator() && menu.isGlobalAdminModeEnabled();
    }

    private boolean isInventoryTabEnabled() {
        boolean adminActive = accessDraft != null ? accessDraft.adminShopEnabled()
                : menu.getBlockEntity().isAdminShopEnabled();
        return menu.canUseTab(ShopTab.INVENTORY) && !adminActive;
    }

    private void buildAdminShopToggleButton(SingleOfferShopBlockEntity be) {
        boolean initial = accessDraft != null ? accessDraft.adminShopEnabled() : be.isAdminShopEnabled();
        addSettingsWidget(new AdminModeToggleButton(leftPos + 12, topPos + 120, 152, 18, font, initial, (btn, next) -> {
            if (accessDraft != null) {
                accessDraft.setAdminShopEnabled(next);
                if (!next && accessDraft.ownerId() == null && minecraft != null && minecraft.player != null) {
                    accessDraft.setOwner(minecraft.player.getUUID(), minecraft.player.getName().getString());
                }
            }
            markDirty();
            rebuildUI();
        }));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        for (IconButton tab : sideTabs) {
            if (tab.isHoveredBounds(mouseX, mouseY) && tab.getTooltipMessage() != null) {
                graphics.setTooltipForNextFrame(font, font.split(tab.getTooltipMessage(), 100), mouseX, mouseY);
            }
        }

        if (menu.getActiveTab() == ShopTab.SETTINGS) {
            for (IconButton tab : categoryTabs) {
                if (tab.isHoveredBounds(mouseX, mouseY) && tab.getTooltipMessage() != null) {
                    graphics.setTooltipForNextFrame(font, tab.getTooltipMessage(), mouseX, mouseY);
                }
            }
            Component fullHeaderTitle = activeSettingsCategory != null ? activeSettingsCategory.headerTitle()
                    : Component.translatable("gui.marketblocks.settings_title");
            int maxHeaderW = getSettingsHeaderAvailableWidth(activeSettingsCategory);
            if (font.width(fullHeaderTitle) > maxHeaderW
                    && isHovering(8, 6, maxHeaderW, font.lineHeight, mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(font, fullHeaderTitle, mouseX, mouseY);
            }
        } else if (menu.getActiveTab() == ShopTab.OFFERS) {
            SingleOfferShopBlockEntity be = menu.getBlockEntity();
            boolean showAdminBadge = be.isAdminShopEnabled();
            boolean hasOwner = be.getOwnerId() != null && be.getOwnerName() != null && !be.getOwnerName().isBlank();
            boolean showRightIcon = showAdminBadge || (!menu.isOwner() && hasOwner);

            if (showRightIcon && isHovering(imageWidth - OWNER_HEAD_X_OFFSET - 1, OWNER_HEAD_Y_OFFSET - 1, 10, 10,
                    mouseX, mouseY)) {
                if (showAdminBadge) {
                    graphics.setTooltipForNextFrame(font, Component.translatable("gui.marketblocks.admin_shop.tooltip"),
                            mouseX, mouseY);
                } else {
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(Component.translatable("gui.marketblocks.owner", be.getOwnerName()));
                    if (!be.getAdditionalOwners().isEmpty()) {
                        tooltip.add(Component.translatable("gui.marketblocks.access.edit_owners")
                                .append(": ")
                                .append(String.join(", ", be.getAdditionalOwners().values())));
                    }
                    graphics.setComponentTooltipForNextFrame(font, tooltip, mouseX, mouseY);
                }
            } else {
                String name = be.getShopName();
                Component fullTitle = (name != null && !name.isEmpty()) ? Component.literal(name)
                        : be.getBlockState().getBlock().getName();
                int maxTitleW = showRightIcon ? (imageWidth - OWNER_HEAD_X_OFFSET - 12) : (imageWidth - 16);
                if (font.width(fullTitle) > maxTitleW && isHovering(8, 6, maxTitleW, font.lineHeight, mouseX, mouseY)) {
                    graphics.setTooltipForNextFrame(font, fullTitle, mouseX, mouseY);
                } else if (be.hasOffer()
                        && isHovering(STATUS_ICON_RECT.x(), STATUS_ICON_RECT.y(), STATUS_ICON_RECT.width(),
                                STATUS_ICON_RECT.height(), mouseX, mouseY)) {
                    if (be.isClosed()) {
                        graphics.setTooltipForNextFrame(font, Component.translatable("gui.marketblocks.shop_closed"), mouseX,
                                mouseY);
                    } else if (be.isAdminShopEnabled() && menu.isAdminLimitBlocked()) {
                        graphics.setTooltipForNextFrame(font, buildAdminUnavailableTooltip(), mouseX, mouseY);
                    } else if (!be.isAdminShopEnabled()) {
                        if (!be.hasResultItemInInput(false)) {
                            graphics.setTooltipForNextFrame(font, Component.translatable("gui.marketblocks.out_of_stock"),
                                    mouseX, mouseY);
                        } else if (be.isOutputSpaceMissing()) {
                            graphics.setTooltipForNextFrame(font, Component.translatable("gui.marketblocks.output_full"), mouseX,
                                    mouseY);
                        }
                    }
                } else {
                    OfferEconomyOverlayRenderer.renderTooltip(graphics, font, economyHoverRegions, mouseX, mouseY);
                }
            }
        } else if (menu.getActiveTab() == ShopTab.LOG) {
            logPanel.renderHoverTooltip(graphics, font, leftPos, topPos, mouseX, mouseY,
                    menu.getTransactionLogEntries());

            int count = menu.getTransactionLogEntries().size();
            int badgeW = Math.max(18, font.width(String.valueOf(count)) + 8);
            int badgeH = 14;
            int badgeX = imageWidth - 7 - badgeW;
            int badgeY = imageHeight - 21;
            int labelW = font.width(Component.translatable("gui.marketblocks.log.entries_label"));
            int labelX = badgeX - 4 - labelW;

            if (isHovering(labelX, badgeY, labelW + 4 + badgeW, badgeH, mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(font, Component.translatable("gui.marketblocks.log.count_tooltip"), mouseX,
                        mouseY);
            }
        }

        extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.getFocused() instanceof EditBox editBox && editBox.canConsumeInput()) {
            if (event.key() == 256) {
                this.setFocused(null);
                return true;
            }
            if (event.key() == 258) {
                return super.keyPressed(event);
            }
            editBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.getFocused() instanceof EditBox editBox && editBox.canConsumeInput()) {
            if (editBox.charTyped(event)) {
                return true;
            }
        }
        return super.charTyped(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractTransparentBackground(graphics);

        for (IconButton tab : sideTabs) {
            if (!tab.isSelected()) {
                tab.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }

        switch (menu.getActiveTab()) {
            case OFFERS -> renderOffersBg(graphics);
            case INVENTORY -> renderInventoryBg(graphics);
            case SETTINGS -> renderSettingsBg(graphics, mouseX, mouseY, partialTick);
            case LOG -> renderLogBg(graphics, mouseX, mouseY);
        }

        for (IconButton tab : sideTabs) {
            if (tab.isSelected()) {
                tab.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    private void renderOffersBg(GuiGraphicsExtractor graphics) {
        economyHoverRegions.clear();
        graphics.blit(RenderPipelines.GUI_TEXTURED, OFFERS_BG, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        offerButton.active = be.hasOffer();
        if (be.hasOffer()) {
            boolean isLimitBlocked = be.isAdminShopEnabled() && menu.isAdminLimitBlocked();
            boolean arrowActive = !be.isClosed()
                    && (be.isAdminShopEnabled() ? !isLimitBlocked : be.hasResultItemInInput(false));
            offerButton.update(
                    be.getOfferPayment1(),
                    be.getOfferPayment2(),
                    be.getBaseOfferPayment1(),
                    be.getBaseOfferPayment2(),
                    be.getOfferResult(),
                    arrowActive,
                    isLimitBlocked);
            offerButton.setSaleHighlight(isClientSaleActive(be));
        } else {
            ItemStack p1 = menu.slots.get(0).getItem();
            ItemStack p2 = menu.slots.get(1).getItem();
            Pair<ItemStack, ItemStack> norm = normalizePayments(p1, p2);
            offerButton.update(norm.getFirst(), norm.getSecond(), menu.slots.get(2).getItem(), true);
            offerButton.setSaleHighlight(false);
        }
        int iconX = leftPos + STATUS_ICON_RECT.x();
        int iconY = topPos + STATUS_ICON_RECT.y();

        boolean paused = be.isClosed();
        boolean adminUnavailable = be.isAdminShopEnabled() && be.hasOffer() && menu.isAdminLimitBlocked();
        boolean outOfStock = adminUnavailable
                || (!be.isAdminShopEnabled() && be.hasOffer() && !be.hasResultItemInInput(false));
        boolean outputBlocked = !be.isAdminShopEnabled() && be.hasOffer() && be.isOutputSpaceMissing();

        if (paused) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, SHOP_PAUSED_ICON, iconX, iconY, 0.0F, 0.0F, STATUS_ICON_RECT.width(), STATUS_ICON_RECT.height(),
                    STATUS_ICON_RECT.width(), STATUS_ICON_RECT.height());
        } else if (outOfStock) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, OUT_OF_STOCK_ICON, iconX, iconY, 0.0F, 0.0F, STATUS_ICON_RECT.width(), STATUS_ICON_RECT.height(),
                    STATUS_ICON_RECT.width(), STATUS_ICON_RECT.height());
        } else if (outputBlocked || (be.hasOffer() && be.isOfferAvailable() && be.isOutputAlmostFull())) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, OUTPUT_FULL_ICON, iconX, iconY, 0.0F, 0.0F, STATUS_ICON_RECT.width(), STATUS_ICON_RECT.height(),
                    STATUS_ICON_RECT.width(), STATUS_ICON_RECT.height());
        }

        if (be.isAdminShopEnabled() && be.hasOffer()) {
            renderEconomyOverlay(graphics, be);
        }
    }

    private Component buildAdminUnavailableTooltip() {
        if (menu.isDailyLimitReached()) {
            return Component.translatable(menu.getBlockEntity().isGlobalDailyLimit()
                    ? "gui.marketblocks.marketplace.tooltip.unavailable_daily_global"
                    : "gui.marketblocks.marketplace.tooltip.unavailable_daily");
        }
        if (menu.isStockLimitReached()) {
            if (menu.hasRestockTimer()) {
                return Component.translatable("gui.marketblocks.marketplace.tooltip.unavailable_restock");
            }
            return Component.translatable("gui.marketblocks.marketplace.tooltip.unavailable_stock");
        }
        return Component.translatable("gui.marketblocks.marketplace.tooltip.unavailable_generic");
    }

    private boolean isClientSaleActive(SingleOfferShopBlockEntity be) {
        if (!be.isAdminShopEnabled() || !be.hasOffer() || !be.isSaleActive() || be.getSalePercent() == null) {
            return false;
        }
        long saleEndTick = be.getSaleEndGameTick();
        return saleEndTick <= 0L || be.getLevel() == null || be.getLevel().getGameTime() < saleEndTick;
    }

    private void renderEconomyOverlay(GuiGraphicsExtractor graphics, SingleOfferShopBlockEntity be) {
        OfferLimit limit = be.getOfferLimit();
        int remainingDaily = menu.getRemainingDaily();
        int remainingStock = menu.getRemainingStock();
        int restockSeconds = menu.getRestockSeconds();
        boolean saleActive = isClientSaleActive(be);
        Optional<Double> salePercent = saleActive ? Optional.of(be.getSalePercent()) : Optional.empty();
        Optional<Integer> saleSecondsRemaining = Optional.empty();
        if (saleActive && be.getSaleEndGameTick() > 0L && be.getLevel() != null) {
            long remTicks = Math.max(0L, be.getSaleEndGameTick() - be.getLevel().getGameTime());
            saleSecondsRemaining = Optional.of((int) Math.min(Integer.MAX_VALUE, (remTicks + 19L) / 20L));
        }

        OfferEconomyOverlayRenderer.RenderInput input = new OfferEconomyOverlayRenderer.RenderInput(
                leftPos + 24,
                topPos + 22,
                leftPos + 143,
                topPos + 48,
                ClientConfig.SHOW_SHOP_PRICE_FACTOR.get(),
                ClientConfig.SHOW_SHOP_LIMIT_BARS.get(),
                be.getDemandPricing().enabled(),
                menu.getEffectivePriceMultiplier(),
                remainingDaily >= 0 ? Optional.of(remainingDaily) : Optional.empty(),
                limit.dailyLimit(),
                be.isGlobalDailyLimit(),
                remainingStock >= 0 ? Optional.of(remainingStock) : Optional.empty(),
                limit.stockLimit(),
                restockSeconds >= 0 ? Optional.of(restockSeconds) : Optional.empty(),
                limit.restockSeconds(),
                saleActive,
                salePercent,
                saleSecondsRemaining);
        OfferEconomyOverlayRenderer.render(graphics, font, input, economyHoverRegions);
    }

    private void renderInventoryBg(GuiGraphicsExtractor graphics) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_BG, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, INPUT_OUTPUT_ICON, leftPos + 77, topPos + 33, 0.0F, 0.0F, 22, 22, 22, 22);
    }

    private void renderSettingsBg(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        for (IconButton tab : categoryTabs) {
            if (!tab.isSelected()) {
                tab.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, SETTINGS_BG, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);

        for (IconButton tab : categoryTabs) {
            if (tab.isSelected()) {
                tab.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }

        if (activeSettingsCategory == null) {
            return;
        }

        switch (activeSettingsCategory) {
            case GENERAL -> {
                if (menu.isOwner()) {
                    SingleOfferSettingsSections.renderGeneralBg(graphics, font, leftPos, topPos);
                }
            }
            case IO -> {
                if (menu.isOwner()) {
                    SingleOfferSettingsSections.renderIoBg(graphics, font, leftPos, topPos,
                            ioDraft != null && ioDraft.allowIo());
                }
            }
            case VILLAGER -> {
                if (menu.isOwner()) {
                    boolean enabled = villagerDraft != null && villagerDraft.npcEnabled();
                    boolean canSpawn = visualPlacementResult == null || visualPlacementResult.canSpawn();
                    SingleOfferSettingsSections.renderVillagerBg(graphics, font, leftPos, topPos, enabled, canSpawn);
                }
            }
            case VISUALS -> {
                if (menu.isOwner()) {
                    ShopVisualType visualType = ShopVisualType.from(menu.getBlockEntity().getBlockState().getBlock());
                    SingleOfferSettingsSections.renderVisualsBg(graphics, font, visualType, leftPos, topPos,
                            offerItemDraft != null && offerItemDraft.visible());
                }
            }
            case ACCESS -> {
                if (menu.isPrimaryOwner()) {
                    SingleOfferSettingsSections.renderAccessBg(graphics, font, leftPos, topPos,
                            ownerListPanel.getListMode(),
                            accessDraft != null ? accessDraft.accessMode() : AccessMode.WHITELIST,
                            ownerListPanel.countSelectedOwners(),
                            SingleOfferConfig.MAX_CO_OWNERS_PER_SHOP.get());
                    ownerListPanel.renderBackground(graphics, font, leftPos, topPos, mouseX, mouseY);
                }
            }
            case NOTIFICATIONS -> {
                if (menu.isOwner()) {
                    SingleOfferSettingsSections.renderNotificationsBg(graphics, font, leftPos, topPos);
                }
            }
        }
    }

    private void renderLogBg(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, SETTINGS_BG, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
        logPanel.renderBackground(graphics, font, leftPos, topPos, mouseX, mouseY, menu.getTransactionLogEntries(),
                menu.isTransactionLogLoaded());
    }

    private void clearTransactionLog() {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        NetworkHandler.sendToServer(new ClearTransactionLogPacket(be.getBlockPos()));
        menu.setTransactionLogEntries(List.of());
        logPanel.reset();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        switch (menu.getActiveTab()) {
            case OFFERS -> renderOffersLabels(graphics);
            case INVENTORY -> renderInventoryLabels(graphics);
            case SETTINGS -> renderSettingsLabels(graphics);
            case LOG -> renderLogLabels(graphics);
        }
    }

    private void renderOffersLabels(GuiGraphicsExtractor graphics) {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        boolean showAdminBadge = be.isAdminShopEnabled();
        boolean hasOwner = be.getOwnerId() != null && be.getOwnerName() != null && !be.getOwnerName().isBlank();
        int maxTitleWidth;

        if (showAdminBadge) {
            renderAdminIcon(graphics, imageWidth - OWNER_HEAD_X_OFFSET, OWNER_HEAD_Y_OFFSET);
            maxTitleWidth = imageWidth - OWNER_HEAD_X_OFFSET - 12;
        } else if (!menu.isOwner() && hasOwner) {
            renderOwnerHead(graphics, be.getOwnerId(), be.getOwnerName(), imageWidth - OWNER_HEAD_X_OFFSET,
                    OWNER_HEAD_Y_OFFSET);
            maxTitleWidth = imageWidth - OWNER_HEAD_X_OFFSET - 12;
        } else {
            maxTitleWidth = imageWidth - 16;
        }

        String name = be.getShopName();
        Component fullTitle = (name != null && !name.isEmpty()) ? Component.literal(name)
                : be.getBlockState().getBlock().getName();
        Component displayTitle = font.width(fullTitle) > maxTitleWidth
                ? Component.literal(ShopUiHelper.truncate(font, fullTitle.getString(), maxTitleWidth))
                : fullTitle;
        graphics.text(font, displayTitle, 8, 6, 0xFF404040, false);
        graphics.text(font, playerInventoryTitle, 8, GuiConstants.PLAYER_INV_LABEL_Y, 0xFF404040, false);
    }

    private void renderAdminIcon(GuiGraphicsExtractor graphics, int x, int y) {
        AdminModeToggleButton.drawAdminStar(graphics, x, y, true, false);
    }

    private void renderOwnerHead(GuiGraphicsExtractor graphics, UUID id, String name, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 9, y + 9, 0xFF2A2A2A);
        graphics.fill(x, y, x + 8, y + 8, 0xFF181818);
        ShopUiHelper.renderPlayerHead(graphics, id, name, x, y);
    }

    private void renderInventoryLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, Component.translatable("gui.marketblocks.input"), 8, 6, 0xFF404040, false);
        graphics.text(font, Component.translatable("gui.marketblocks.output"), 98, 6, 0xFF404040, false);
        graphics.text(font, playerInventoryTitle, 8, GuiConstants.PLAYER_INV_LABEL_Y, 0xFF404040, false);
    }

    private int getSettingsHeaderAvailableWidth(SettingsCategory category) {
        if (category == null) {
            return imageWidth - 16;
        }
        return switch (category) {
            case GENERAL -> {
                Component statusLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.general.status_label"));
                yield Math.max(20, 138 - font.width(statusLabel));
            }
            case IO -> {
                Component ioLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.io.status_label"));
                yield Math.max(20, 118 - font.width(ioLabel));
            }
            case VILLAGER -> {
                Component npcLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.visuals.npc_short"));
                yield Math.max(20, 118 - font.width(npcLabel));
            }
            case VISUALS -> {
                Component displayLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.visuals.display"));
                yield Math.max(20, 118 - font.width(displayLabel));
            }
            default -> imageWidth - 16;
        };
    }

    private void renderSettingsLabels(GuiGraphicsExtractor graphics) {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        Component fullHeaderTitle = activeSettingsCategory != null ? activeSettingsCategory.headerTitle()
                : Component.translatable("gui.marketblocks.settings_title");
        int maxHeaderW = getSettingsHeaderAvailableWidth(activeSettingsCategory);
        Component headerTitle = font.width(fullHeaderTitle) > maxHeaderW
                ? Component.literal(ShopUiHelper.truncate(font, fullHeaderTitle.getString(), maxHeaderW))
                : fullHeaderTitle;
        graphics.text(font, headerTitle, 8, 6, 0xFF404040, false);
        renderOwnerInfo(graphics, be, menu.isOwner(), imageWidth);
    }

    private void renderLogLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, Component.translatable("gui.marketblocks.log_title"), 8, 6, 0xFF404040, false);

        boolean isLoaded = menu.isTransactionLogLoaded();
        int count = menu.getTransactionLogEntries().size();
        Component label = Component.translatable("gui.marketblocks.log.entries_label");
        Component countComp = isLoaded ? Component.literal(String.valueOf(count)) : Component.literal("-");

        int numW = font.width(countComp);
        int badgeW = Math.max(18, numW + 8);
        int badgeH = 14;
        int badgeX = imageWidth - 7 - badgeW;
        int badgeY = imageHeight - 21;

        int labelW = font.width(label);
        int labelX = badgeX - 4 - labelW;
        int labelY = badgeY + (badgeH - font.lineHeight) / 2 + 1;
        graphics.text(font, label, labelX, labelY, 0xFF404040, false);

        ShopUiHelper.drawInsetBox(graphics, badgeX, badgeY, badgeW, badgeH, 0xFF222222, 0xFF373737);

        int textX = badgeX + (badgeW - numW) / 2;
        int textY = badgeY + (badgeH - font.lineHeight) / 2 + 1;
        int textColor = isLoaded && count > 0 ? 0xFF55FF55 : 0xFF808080;
        graphics.text(font, countComp, textX, textY, textColor, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (menu.getActiveTab() == ShopTab.SETTINGS) {
            for (IconButton tab : categoryTabs) {
                if (tab.mouseClicked(event, doubleClick)) {
                    return true;
                }
            }
        }

        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            if (menu.getActiveTab() == ShopTab.LOG) {
                if (logPanel.onMouseClicked(mouseX, mouseY, leftPos, topPos, menu.getTransactionLogEntries())) {
                    this.setDragging(true);
                    return true;
                }
            }
            if (menu.getActiveTab() == ShopTab.SETTINGS && activeSettingsCategory == SettingsCategory.ACCESS
                    && menu.isPrimaryOwner()) {
                if (ownerListPanel.onMouseClicked(mouseX, mouseY, leftPos)) {
                    this.setDragging(true);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseY = event.y();
        if (menu.getActiveTab() == ShopTab.LOG) {
            if (logPanel.onMouseDragged(mouseY, topPos, menu.getTransactionLogEntries())) {
                return true;
            }
        }
        if (menu.getActiveTab() == ShopTab.SETTINGS && activeSettingsCategory == SettingsCategory.ACCESS
                && menu.isPrimaryOwner()) {
            if (ownerListPanel.onMouseDragged(mouseY)) {
                return true;
            }
        }
        if (this.getFocused() != null && this.isDragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (this.getFocused().mouseDragged(event, dragX, dragY)) {
                return true;
            }
        }
        for (var child : this.children()) {
            if (child instanceof CustomSlider slider && slider.isDragging()) {
                if (slider.mouseDragged(event, dragX, dragY)) {
                    return true;
                }
            }
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        logPanel.onMouseReleased();
        ownerListPanel.onMouseReleased();
        for (var child : this.children()) {
            if (child instanceof CustomSlider slider) {
                slider.mouseReleased(event);
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (menu.getActiveTab() == ShopTab.LOG) {
            if (logPanel.onMouseScrolled(mouseX, mouseY, scrollY, leftPos, topPos, menu.getTransactionLogEntries())) {
                return true;
            }
        }
        if (menu.getActiveTab() == ShopTab.SETTINGS && activeSettingsCategory == SettingsCategory.ACCESS
                && menu.isPrimaryOwner()) {
            if (ownerListPanel.onMouseScrolled(mouseX, mouseY, scrollY, leftPos)) {
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void createOffer() {
        try {
            ItemStack p1 = menu.slots.get(0).getItem().copy();
            ItemStack p2 = menu.slots.get(1).getItem().copy();
            ItemStack result = menu.slots.get(2).getItem().copy();
            Pair<ItemStack, ItemStack> norm = normalizePayments(p1, p2);
            p1 = norm.getFirst();
            p2 = norm.getSecond();
            if (result.isEmpty()) {
                minecraft.gui.hud.getChat().addClientSystemMessage(
                        Component.translatable("gui.marketblocks.error.no_result_item").withStyle(ChatFormatting.RED));
                playSound(SoundEvents.ITEM_BREAK.value());
                return;
            }
            if (p1.isEmpty() && p2.isEmpty()) {
                minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable("gui.marketblocks.error.no_payment_items")
                        .withStyle(ChatFormatting.RED));
                playSound(SoundEvents.ITEM_BREAK.value());
                return;
            }
            SingleOfferShopBlockEntity be = menu.getBlockEntity();
            NetworkHandler.sendToServer(new CreateOfferPacket(be.getBlockPos(), p1, p2, result));
            playSound(SoundEvents.EXPERIENCE_ORB_PICKUP);
        } catch (Exception e) {
            Constants.LOG.error("Error creating offer", e);
            playSound(SoundEvents.ITEM_BREAK.value());
        }
    }

    private void deleteOffer() {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        NetworkHandler.sendToServer(new DeleteOfferPacket(be.getBlockPos()));
        be.setHasOfferClient(false);
        rebuildUI();
    }

    private void onOfferClicked() {
        SingleOfferShopBlockEntity be = menu.getBlockEntity();
        if (!be.hasOffer()) {
            return;
        }
        if (be.isClosed() && !menu.isOwner() && !menu.isOperator()) {
            return;
        }
        NetworkHandler.sendToServer(new AutoFillPaymentPacket(be.getBlockPos()));
    }

    private Pair<ItemStack, ItemStack> normalizePayments(ItemStack p1, ItemStack p2) {
        if (p1.isEmpty() && !p2.isEmpty()) {
            return Pair.of(p2, ItemStack.EMPTY);
        }
        return Pair.of(p1, p2);
    }

    private VisualNpcPlacementResult resolveVisualPlacementResult(SingleOfferShopBlockEntity be) {
        if (be.getLevel() == null) {
            return VisualNpcPlacementResult.OK;
        }
        return ShopVisualPlacementValidator
                .validate(be.getLevel(), be.getBlockPos(), be.getBlockState().getValue(BaseShopBlock.FACING)).result();
    }

    <T extends AbstractWidget> T addSettingsWidget(T widget) {
        return addRenderableWidget(widget);
    }

    void removeSettingsWidget(AbstractWidget widget) {
        removeWidget(widget);
    }

    Font settingsFont() {
        return font;
    }
}
