package de.bigbull.marketblocks.feature.singleoffer.client.screen;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.CompactCheckbox;
import de.bigbull.marketblocks.client.gui.CompactNumberBox;
import de.bigbull.marketblocks.client.gui.CustomSlider;
import de.bigbull.marketblocks.client.gui.GroupBox;
import de.bigbull.marketblocks.client.gui.GuiConstants;
import de.bigbull.marketblocks.client.gui.IconButton;
import de.bigbull.marketblocks.client.gui.MiniArrowButton;
import de.bigbull.marketblocks.client.gui.SideModeButton;
import de.bigbull.marketblocks.client.gui.StatusToggleButton;
import de.bigbull.marketblocks.feature.singleoffer.block.CrateLayoutMode;
import de.bigbull.marketblocks.feature.singleoffer.block.ShopVisualType;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessMode;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.GeneralSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.NotificationSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.OfferItemSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.VillagerSettings;
import de.bigbull.marketblocks.feature.visual.npc.VisualNpcPlacementResult;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Builds and renders the category sections for the single-offer settings tab.
 */
public final class SingleOfferSettingsSections {
    private static final int SETTINGS_CATEGORY_BUTTON_Y_OFFSET = -28;
    private static final int SETTINGS_CATEGORY_BUTTON_X_OFFSET = 0;
    private static final int SETTINGS_CATEGORY_BUTTON_WIDTH = 26;
    private static final int SETTINGS_CATEGORY_BUTTON_HEIGHT = 32;
    private static final int SETTINGS_CATEGORY_BUTTON_GAP = 1;
    private static final Identifier IO_CENTER_BLOCK_ICON = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/singleoffer/io_center_block.png");

    private SingleOfferSettingsSections() {
    }

    private static WidgetSprites getSettingsTabSprites(int index) {
        String suffix = (index == 0) ? "1" : "2";
        Identifier unselected = Identifier.withDefaultNamespace(
                "container/creative_inventory/tab_top_unselected_" + suffix);
        Identifier selected = Identifier.withDefaultNamespace(
                "container/creative_inventory/tab_top_selected_" + suffix);
        return new WidgetSprites(unselected, unselected, unselected, selected);
    }

    public static List<IconButton> buildCategoryButtons(SingleOfferShopScreen host, SettingsCategory activeCategory,
            Consumer<SettingsCategory> onSwitch) {
        List<IconButton> tabs = new ArrayList<>();
        int x = host.getGuiLeft() + SETTINGS_CATEGORY_BUTTON_X_OFFSET;
        int y = host.getGuiTop() + SETTINGS_CATEGORY_BUTTON_Y_OFFSET;

        int index = 0;
        for (SettingsCategory category : SettingsCategory.values()) {
            if (!category.isEnabled()) {
                continue;
            }
            if (category == SettingsCategory.ACCESS && !host.getMenu().isPrimaryOwner()) {
                continue;
            }

            boolean isSelected = category == activeCategory;
            int currentHeight = isSelected ? SETTINGS_CATEGORY_BUTTON_HEIGHT : 28;
            int currentY = isSelected ? y : y + 1;

            IconButton tabButton = new IconButton(
                    x,
                    currentY,
                    SETTINGS_CATEGORY_BUTTON_WIDTH,
                    currentHeight,
                    getSettingsTabSprites(index),
                    category.icon(),
                    b -> {
                        if (category != activeCategory) {
                            onSwitch.accept(category);
                        }
                    },
                    category.title(),
                    () -> category == activeCategory)
                    .withIconOffset(0, 2)
                    .withSelectedIconOffset(0, -2)
                    .withMouseTooltip();
            tabs.add(tabButton);
            x += SETTINGS_CATEGORY_BUTTON_WIDTH + SETTINGS_CATEGORY_BUTTON_GAP;
            index++;
        }
        return tabs;
    }

    public static EditBox buildGeneralSection(SingleOfferShopScreen host,
            GeneralSettings.Draft draft,
            Runnable onDirty) {
        int leftPos = host.getGuiLeft();
        int topPos = host.getGuiTop();

        host.addSettingsWidget(new StatusToggleButton(
                leftPos + 154, topPos + 5, 14, 14,
                draft.isClosed(),
                (btn, paused) -> {
                    draft.setIsClosed(paused);
                    onDirty.run();
                }));

        EditBox nameField = host.addSettingsWidget(
                new EditBox(host.settingsFont(), leftPos + 44, topPos + 30, 77, 14,
                        Component.translatable("gui.marketblocks.shop_name")));
        nameField.setMaxLength(32);
        nameField.setValue(draft.shopName());
        nameField.setResponder(value -> {
            draft.setShopName(value);
            onDirty.run();
        });
        nameField.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.shop_name.tooltip")));

        host.addSettingsWidget(new ShopIdButton(
                leftPos + 124, topPos + 30, 40, 14, host.getMenu().getShopId()));

        Button categoryBtn = host.addSettingsWidget(Button.builder(
                Component.translatable("gui.marketblocks.category." + draft.shopCategory().getId()),
                b -> {
                    draft.setShopCategory(draft.shopCategory().next());
                    b.setMessage(Component.translatable("gui.marketblocks.category." + draft.shopCategory().getId()));
                    onDirty.run();
                })
                .bounds(leftPos + 12, topPos + 48, 152, 16)
                .build());
        categoryBtn.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.category.tooltip")));

        CompactCheckbox emitCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftPos + 12, topPos + 82,
                Component.translatable("gui.marketblocks.emit_redstone"),
                host.settingsFont(),
                draft.emitRedstone(),
                (checkbox, value) -> {
                    draft.setEmitRedstone(value);
                    onDirty.run();
                }).setCompactText(true).setBoxOnRightEdge(true).setCustomWidth(152));
        emitCheckbox.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.emit_redstone.tooltip")));

        CompactCheckbox xpSoundCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftPos + 12, topPos + 98,
                Component.translatable("gui.marketblocks.purchase_sound"),
                host.settingsFont(),
                draft.purchaseXpFeedbackSound(),
                (checkbox, value) -> {
                    draft.setPurchaseXpFeedbackSound(value);
                    onDirty.run();
                }).setCompactText(true).setBoxOnRightEdge(true).setCustomWidth(152));
        xpSoundCheckbox.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.purchase_sound.tooltip")));

        return nameField;
    }

    public static void renderGeneralBg(GuiGraphics graphics, Font font, int leftPos, int topPos) {
        Component statusLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.general.status_label"));
        graphics.drawString(font, statusLabel, leftPos + 150 - font.width(statusLabel), topPos + 8, 0xFF404040, false);

        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.general.group.shop_profile"),
                leftPos + 7, topPos + 23, 162, 46);

        Component nameLabel = ShopUiHelper.truncateCompact(
                font, Component.translatable("gui.marketblocks.general.shop_name_label"), 32);
        graphics.drawString(font, nameLabel, leftPos + 12, topPos + 33, 0xFF404040, false);

        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.general.group.features"),
                leftPos + 7, topPos + 75, 162, 40);
    }

    public static void buildIoSection(SingleOfferShopScreen host,
            IoSettings.Draft draft,
            Runnable onDirty) {
        int leftPos = host.getGuiLeft();
        int topPos = host.getGuiTop();
        int leftX = leftPos + 12;
        List<Consumer<Boolean>> sectionWidgets = new ArrayList<>();

        host.addSettingsWidget(Button.builder(
                toggleStateLabel(draft.allowIo()),
                b -> {
                    boolean next = !draft.allowIo();
                    draft.setAllowIo(next);
                    b.setMessage(toggleStateLabel(next));
                    for (Consumer<Boolean> updater : sectionWidgets) {
                        updater.accept(next);
                    }
                    onDirty.run();
                })
                .bounds(leftPos + 134, topPos + 5, 34, 14)
                .tooltip(Tooltip.create(Component.translatable("gui.marketblocks.io.master_toggle.tooltip")))
                .build());

        boolean enabled = draft.allowIo();
        int cx = leftPos + 47;
        int cy = topPos + 47;

        SideModeButton backButton = createSideButton(host, cx, cy - 17, "gui.marketblocks.side.back",
                Direction.NORTH, draft, enabled, onDirty);
        SideModeButton leftButton = createSideButton(host, cx - 17, cy, "gui.marketblocks.side.left",
                Direction.WEST, draft, enabled, onDirty);
        SideModeButton rightButton = createSideButton(host, cx + 17, cy, "gui.marketblocks.side.right",
                Direction.EAST, draft, enabled, onDirty);
        SideModeButton bottomButton = createSideButton(host, cx, cy + 17, "gui.marketblocks.side.bottom",
                Direction.DOWN, draft, enabled, onDirty);

        int b2Y = topPos + 91;

        CompactCheckbox autoIoCb = host.addSettingsWidget(new CompactCheckbox(
                leftX, b2Y + 8,
                Component.translatable("gui.marketblocks.io.auto_io"), host.settingsFont(),
                draft.autoIo(),
                12,
                (c, v) -> {
                    draft.setAutoIo(v);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        autoIoCb.active = enabled;
        if (enabled) {
            autoIoCb.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.io.auto_io.tooltip")));
        }

        Button redstoneBtn = host.addSettingsWidget(Button.builder(
                Component.translatable(draft.redstoneControl().translationKey()),
                b -> {
                    draft.setRedstoneControl(draft.redstoneControl().next());
                    b.setMessage(Component.translatable(draft.redstoneControl().translationKey()));
                    onDirty.run();
                })
                .bounds(leftX, b2Y + 23, 152, 16)
                .build());
        redstoneBtn.active = enabled;
        if (enabled) {
            redstoneBtn.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.io.redstone_control.tooltip")));
        }

        sectionWidgets.add(en -> {
            backButton.active = en;
            backButton.updateTooltip();
            leftButton.active = en;
            leftButton.updateTooltip();
            rightButton.active = en;
            rightButton.updateTooltip();
            bottomButton.active = en;
            bottomButton.updateTooltip();

            autoIoCb.active = en;
            autoIoCb.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.io.auto_io.tooltip")) : null);

            redstoneBtn.active = en;
            redstoneBtn.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.io.redstone_control.tooltip")) : null);
        });
    }

    private static SideModeButton createSideButton(SingleOfferShopScreen host, int x, int y, String labelKey,
            Direction direction, IoSettings.Draft draft, boolean enabled, Runnable onDirty) {
        SideModeButton button = host.addSettingsWidget(new SideModeButton(
                x, y, 16, 16,
                Component.translatable(labelKey),
                draft.getMode(direction),
                mode -> {
                    draft.setMode(direction, mode);
                    onDirty.run();
                }));
        button.active = enabled;
        button.updateTooltip();
        return button;
    }

    public static void renderIoBg(GuiGraphics graphics, Font font, int leftPos, int topPos, boolean enabled) {
        int groupTitleColor = enabled ? GroupBox.DEFAULT_TITLE_COLOR : 0xFF808080;
        int groupBorderColor = enabled ? GroupBox.DEFAULT_BORDER_COLOR : 0xFF888888;

        Component statusLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.io.status_label"));
        graphics.drawString(font, statusLabel, leftPos + 130 - font.width(statusLabel), topPos + 8, 0xFF404040, false);

        int b1Y = topPos + 23;
        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.io.group.sides"),
                leftPos + 7, b1Y, 162, 62, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);

        int cx = leftPos + 47;
        int cy = b1Y + 24;

        graphics.blit(RenderPipelines.GUI_TEXTURED, IO_CENTER_BLOCK_ICON, cx, cy, 0.0f, 0.0f, 16, 16, 1, 1, 1, 1);

        int microColor = enabled ? 0xFF404040 : 0xFF888888;
        Component backLbl = GuiConstants.compact(Component.translatable("gui.marketblocks.side.back.letter"));
        Component leftLbl = GuiConstants.compact(Component.translatable("gui.marketblocks.side.left.letter"));
        Component rightLbl = GuiConstants.compact(Component.translatable("gui.marketblocks.side.right.letter"));
        Component bottomLbl = GuiConstants.compact(Component.translatable("gui.marketblocks.side.bottom.letter"));

        graphics.drawString(font, backLbl, cx - 2 - font.width(backLbl), cy - 13, microColor, false);
        graphics.drawString(font, leftLbl, cx - 19 - font.width(leftLbl), cy + 4, microColor, false);
        graphics.drawString(font, rightLbl, cx + 35, cy + 4, microColor, false);
        graphics.drawString(font, bottomLbl, cx - 2 - font.width(bottomLbl), cy + 21, microColor, false);

        int legX = leftPos + 100;
        int legY = b1Y + 16;

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SideModeButton.INPUT_ICON, legX, legY, 11, 11);
        graphics.drawString(font, GuiConstants.compact(Component.translatable("gui.marketblocks.legend.input")),
                legX + 14, legY + 2, enabled ? 0xFF008800 : 0xFF808080, false);

        legY += 14;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SideModeButton.OUTPUT_ICON, legX, legY, 11, 11);
        graphics.drawString(font, GuiConstants.compact(Component.translatable("gui.marketblocks.legend.output")),
                legX + 14, legY + 2, enabled ? 0xFFBC0000 : 0xFF808080, false);

        legY += 14;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SideModeButton.DISABLED_ICON, legX, legY, 11, 11);
        graphics.drawString(font, GuiConstants.compact(Component.translatable("gui.marketblocks.legend.disabled")),
                legX + 14, legY + 2, enabled ? 0xFF505050 : 0xFF808080, false);

        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.io.group.automation"),
                leftPos + 7, b1Y + 68, 162, 45, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);
    }

    public static VillagerSectionWidgets buildVillagerSection(
            SingleOfferShopScreen host,
            VillagerSettings.Draft draft,
            VisualNpcPlacementResult placementResult,
            Runnable onDirty) {
        int leftPos = host.getGuiLeft();
        int topPos = host.getGuiTop();
        int leftX = leftPos + 12;
        List<Consumer<Boolean>> sectionWidgets = new ArrayList<>();

        boolean canSpawn = placementResult == null || placementResult.canSpawn();
        boolean isCurrentlyOn = draft.npcEnabled();

        Button npcToggle = host.addSettingsWidget(Button.builder(
                toggleStateLabel(draft.npcEnabled()),
                b -> {
                    draft.toggleNpcEnabled();
                    boolean next = draft.npcEnabled();
                    b.setMessage(toggleStateLabel(next));
                    for (Consumer<Boolean> updater : sectionWidgets) {
                        updater.accept(next);
                    }
                    if (!canSpawn) {
                        if (!next) {
                            b.active = false;
                        }
                        b.setTooltip(Tooltip.create(Component.translatable(placementResult.translationKey())
                                .withStyle(ChatFormatting.RED)));
                    } else {
                        b.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.npc_enabled.tooltip")));
                    }
                    onDirty.run();
                })
                .bounds(leftPos + 134, topPos + 5, 34, 14)
                .tooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.npc_enabled.tooltip")))
                .build());

        npcToggle.active = canSpawn || isCurrentlyOn;
        if (!canSpawn) {
            npcToggle.setTooltip(Tooltip.create(Component.translatable(placementResult.translationKey())
                    .withStyle(ChatFormatting.RED)));
        }

        boolean enabled = draft.npcEnabled();

        EditBox npcNameField = host.addSettingsWidget(
                new EditBox(host.settingsFont(), leftPos + 44, topPos + 30, 120, 14,
                        Component.translatable("gui.marketblocks.visuals.npc_name")));
        npcNameField.setMaxLength(32);
        npcNameField.setValue(draft.npcName());
        npcNameField.setEditable(enabled);
        npcNameField.active = enabled;
        npcNameField.setResponder(value -> {
            draft.setNpcName(value);
            onDirty.run();
        });
        if (enabled) {
            npcNameField.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.npc_name.tooltip")));
        }
        sectionWidgets.add(en -> {
            npcNameField.setEditable(en);
            npcNameField.active = en;
            npcNameField.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.npc_name.tooltip")) : null);
        });

        Button professionButton = host.addSettingsWidget(Button.builder(professionLabel(draft), b -> {
            draft.cycleProfession();
            onDirty.run();
            b.setMessage(professionLabel(draft));
        }).bounds(leftX, topPos + 48, 152, 15).build());
        boolean profActive = enabled && !draft.usePlayerSkin();
        professionButton.active = profActive;
        if (profActive) {
            professionButton.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.profession.tooltip")));
        }

        EditBox playerSkinNameField = host.addSettingsWidget(
                new EditBox(host.settingsFont(), leftPos + 58, topPos + 66, 106, 14,
                        Component.translatable("gui.marketblocks.visuals.player_skin_name")));
        playerSkinNameField.setMaxLength(36);
        playerSkinNameField.setValue(draft.playerSkinName());
        playerSkinNameField.setEditable(enabled && draft.usePlayerSkin());
        playerSkinNameField.active = enabled && draft.usePlayerSkin();
        playerSkinNameField.setResponder(value -> {
            draft.setPlayerSkinName(value);
            onDirty.run();
        });
        if (enabled && draft.usePlayerSkin()) {
            playerSkinNameField.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.player_skin_name.tooltip")));
        }

        CompactCheckbox usePlayerSkinCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 67,
                Component.translatable("gui.marketblocks.visuals.use_player_skin_short"),
                host.settingsFont(),
                draft.usePlayerSkin(),
                12,
                (checkbox, value) -> {
                    draft.setUsePlayerSkin(value);
                    boolean curEnabled = draft.npcEnabled();
                    boolean skinActive = curEnabled && value;
                    playerSkinNameField.setEditable(skinActive);
                    playerSkinNameField.active = skinActive;
                    playerSkinNameField.setTooltip(skinActive
                            ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.player_skin_name.tooltip"))
                            : null);
                    boolean pActive = curEnabled && !value;
                    professionButton.active = pActive;
                    professionButton.setTooltip(pActive
                            ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.profession.tooltip"))
                            : null);
                    onDirty.run();
                }).setTextOnLeft(true).setCompactText(true));
        usePlayerSkinCheckbox.setCustomWidth(42);
        usePlayerSkinCheckbox.active = enabled;
        if (enabled) {
            usePlayerSkinCheckbox
                    .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.use_player_skin.tooltip")));
        }

        sectionWidgets.add(en -> {
            usePlayerSkinCheckbox.active = en;
            usePlayerSkinCheckbox.setTooltip(en
                    ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.use_player_skin.tooltip"))
                    : null);
            boolean skinActive = en && draft.usePlayerSkin();
            playerSkinNameField.setEditable(skinActive);
            playerSkinNameField.active = skinActive;
            playerSkinNameField.setTooltip(skinActive
                    ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.player_skin_name.tooltip"))
                    : null);
            boolean pActive = en && !draft.usePlayerSkin();
            professionButton.active = pActive;
            professionButton.setTooltip(pActive
                    ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.profession.tooltip"))
                    : null);
        });

        CompactCheckbox particlesCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 98,
                Component.translatable("gui.marketblocks.visuals.purchase_particles"),
                host.settingsFont(),
                draft.purchaseParticlesEnabled(),
                12,
                (checkbox, value) -> {
                    draft.setPurchaseParticlesEnabled(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        particlesCheckbox.active = enabled;
        if (enabled) {
            particlesCheckbox
                    .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.purchase_particles.tooltip")));
        }

        CompactCheckbox purchaseSoundsCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 111,
                Component.translatable("gui.marketblocks.visuals.purchase_sounds"),
                host.settingsFont(),
                draft.purchaseSoundsEnabled(),
                12,
                (checkbox, value) -> {
                    draft.setPurchaseSoundsEnabled(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        purchaseSoundsCheckbox.active = enabled;
        if (enabled) {
            purchaseSoundsCheckbox
                    .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.purchase_sounds.tooltip")));
        }

        CompactCheckbox paymentSoundsCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 124,
                Component.translatable("gui.marketblocks.visuals.payment_sounds"),
                host.settingsFont(),
                draft.paymentSlotSoundsEnabled(),
                12,
                (checkbox, value) -> {
                    draft.setPaymentSlotSoundsEnabled(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        paymentSoundsCheckbox.active = enabled;
        if (enabled) {
            paymentSoundsCheckbox
                    .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.payment_sounds.tooltip")));
        }

        sectionWidgets.add(en -> {
            particlesCheckbox.active = en;
            particlesCheckbox.setTooltip(en
                    ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.purchase_particles.tooltip"))
                    : null);
            purchaseSoundsCheckbox.active = en;
            purchaseSoundsCheckbox.setTooltip(en
                    ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.purchase_sounds.tooltip"))
                    : null);
            paymentSoundsCheckbox.active = en;
            paymentSoundsCheckbox.setTooltip(en
                    ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.payment_sounds.tooltip"))
                    : null);
        });

        return new VillagerSectionWidgets(npcNameField, playerSkinNameField);
    }

    public static void renderVillagerBg(GuiGraphics graphics, Font font, int leftPos, int topPos, boolean enabled,
            boolean canSpawn) {
        int labelColor = enabled ? 0xFF404040 : 0xFF808080;
        int groupTitleColor = enabled ? GroupBox.DEFAULT_TITLE_COLOR : 0xFF808080;
        int groupBorderColor = enabled ? GroupBox.DEFAULT_BORDER_COLOR : 0xFF888888;

        Component npcLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.visuals.npc_short"));
        int labelX = leftPos + 130 - font.width(npcLabel);
        if (!canSpawn) {
            graphics.drawString(font, "!", labelX - 6, topPos + 7, 0xFFCC3333, false);
        }
        graphics.drawString(font, npcLabel, labelX, topPos + 8, !canSpawn ? 0xFF993333 : 0xFF404040, false);

        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.visuals.group.npc_appearance"),
                leftPos + 7, topPos + 23, 162, 62, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);

        Component nameLabel = ShopUiHelper.truncateCompact(
                font, Component.translatable("gui.marketblocks.visuals.npc_name_label"), 32);
        graphics.drawString(font, nameLabel, leftPos + 12, topPos + 33, labelColor, false);

        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.visuals.group.npc_feedback"),
                leftPos + 7, topPos + 91, 162, 47, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);
    }

    public record VillagerSectionWidgets(EditBox npcNameField, EditBox playerSkinNameField) {
    }

    public static void renderVisualsBg(GuiGraphics graphics, Font font, ShopVisualType visualType, int leftPos,
            int topPos, boolean enabled) {
        int labelColor = enabled ? 0xFF404040 : 0xFF808080;
        int groupTitleColor = enabled ? GroupBox.DEFAULT_TITLE_COLOR : 0xFF808080;
        int groupBorderColor = enabled ? GroupBox.DEFAULT_BORDER_COLOR : 0xFF888888;

        Component displayLabel = GuiConstants.compact(Component.translatable("gui.marketblocks.visuals.display"));
        graphics.drawString(font, displayLabel, leftPos + 130 - font.width(displayLabel), topPos + 8, 0xFF404040, false);

        switch (visualType) {
            case MARKET_CRATE -> {
                GroupBox.render(graphics, font,
                        Component.translatable("gui.marketblocks.visuals.group.item_arrangement"),
                        leftPos + 7, topPos + 23, 162, 44, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);

                Component countLabel = ShopUiHelper.truncateCompact(
                        font, Component.translatable("gui.marketblocks.visuals.count_short"), 52);
                graphics.drawString(font, countLabel, leftPos + 12, topPos + 51, labelColor, false);

                GroupBox.render(graphics, font,
                        Component.translatable("gui.marketblocks.visuals.group.visuals_transformations"),
                        leftPos + 7, topPos + 73, 162, 66, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);
            }
            case TRADE_STAND -> GroupBox.render(graphics, font,
                    Component.translatable("gui.marketblocks.visuals.group.visuals_transformations"),
                    leftPos + 7, topPos + 23, 162, 74, groupBorderColor, groupTitleColor, GroupBox.DEFAULT_BG_COLOR);
            case UNKNOWN -> {
            }
        }
    }

    public static void buildOfferItemSection(
            SingleOfferShopScreen host,
            ShopVisualType visualType,
            OfferItemSettings.Draft draft,
            Runnable onDirty,
            Runnable onRebuild) {
        int leftPos = host.getGuiLeft();
        int topPos = host.getGuiTop();
        int leftX = leftPos + 12;
        List<Consumer<Boolean>> sectionWidgets = new ArrayList<>();

        host.addSettingsWidget(Button.builder(
                toggleStateLabel(draft.visible()),
                b -> {
                    boolean next = !draft.visible();
                    draft.setVisible(next);
                    b.setMessage(toggleStateLabel(next));
                    for (Consumer<Boolean> updater : sectionWidgets) {
                        updater.accept(next);
                    }
                    onDirty.run();
                })
                .bounds(leftPos + 134, topPos + 5, 34, 14)
                .tooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.offer_item_visible.tooltip")))
                .build());

        boolean enabled = draft.visible();

        switch (visualType) {
            case MARKET_CRATE -> {
                CrateLayoutMode currentMode = draft.layoutMode();
                Button layoutModeButton = host.addSettingsWidget(Button.builder(
                        Component.translatable("gui.marketblocks.visuals.layout_mode").append(": ")
                                .append(Component.translatable(currentMode.translationKey())),
                        b -> {
                            CrateLayoutMode nextMode = draft.layoutMode().next();
                            draft.setLayoutMode(nextMode);
                            onDirty.run();
                            onRebuild.run();
                        }).bounds(leftX, topPos + 29, 152, 14).build());
                layoutModeButton.active = enabled;
                if (enabled) {
                    layoutModeButton
                            .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.layout_mode.tooltip")));
                }
                sectionWidgets.add(en -> {
                    layoutModeButton.active = en;
                    layoutModeButton.setTooltip(en
                            ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.layout_mode.tooltip"))
                            : null);
                });

                int countBoxX = leftPos + 59;
                int countBoxWidth = 18;
                int boxHeight = 16;

                CompactNumberBox countBox = host.addSettingsWidget(new CompactNumberBox(
                        host.settingsFont(),
                        countBoxX, topPos + 47, countBoxWidth, boxHeight,
                        Component.translatable("gui.marketblocks.visuals.count")));
                countBox.setMaxLength(2);
                countBox.setValue(String.valueOf(draft.count()));
                countBox.setEditable(enabled);
                countBox.active = enabled;
                if (enabled) {
                    countBox.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.count.tooltip")));
                }
                countBox.setFilter(val -> val.isEmpty()
                        || (val.matches("\\d{1,2}") && Integer.parseInt(val) <= OfferItemSettings.MAX_COUNT));
                countBox.setResponder(val -> {
                    if (!val.isEmpty()) {
                        try {
                            int c = Math.clamp(Integer.parseInt(val), 1, OfferItemSettings.MAX_COUNT);
                            draft.setCount(c);
                            onDirty.run();
                        } catch (NumberFormatException ignored) {
                        }
                    }
                });

                MiniArrowButton arrowBtn = host.addSettingsWidget(new MiniArrowButton(
                        countBoxX + countBoxWidth, topPos + 47, 12, boxHeight,
                        () -> {
                            int next = Math.min(OfferItemSettings.MAX_COUNT, draft.count() + 1);
                            draft.setCount(next);
                            countBox.setValue(String.valueOf(next));
                            onDirty.run();
                        },
                        () -> {
                            int next = Math.max(1, draft.count() - 1);
                            draft.setCount(next);
                            countBox.setValue(String.valueOf(next));
                            onDirty.run();
                        }));
                arrowBtn.active = enabled;
                if (enabled) {
                    arrowBtn.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.count.tooltip")));
                }

                sectionWidgets.add(en -> {
                    countBox.setEditable(en);
                    countBox.active = en;
                    arrowBtn.active = en;
                    countBox.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.count.tooltip")) : null);
                    arrowBtn.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.count.tooltip")) : null);
                });

                CompactCheckbox dynamicFillCheckbox = host.addSettingsWidget(new CompactCheckbox(
                        leftPos + 98, topPos + 49,
                        Component.translatable("gui.marketblocks.visuals.dynamic_fill_level"),
                        host.settingsFont(),
                        draft.dynamicFillLevel(),
                        12,
                        (checkbox, value) -> {
                            draft.setDynamicFillLevel(value);
                            onDirty.run();
                        }).setBoxOnRightEdge(true).setCustomWidth(66).setMaxTextWidth(50).setCompactText(true));
                dynamicFillCheckbox.active = enabled;
                if (enabled) {
                    dynamicFillCheckbox.setTooltip(
                            Tooltip.create(Component.translatable("gui.marketblocks.visuals.dynamic_fill_level.tooltip")));
                }

                sectionWidgets.add(en -> {
                    dynamicFillCheckbox.active = en;
                    dynamicFillCheckbox.setTooltip(en
                            ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.dynamic_fill_level.tooltip"))
                            : null);
                });

                CompactCheckbox fullbrightCheckbox = host.addSettingsWidget(new CompactCheckbox(
                        leftX, topPos + 80,
                        Component.translatable("gui.marketblocks.visuals.offer_item_fullbright"),
                        host.settingsFont(),
                        draft.fullbright(),
                        12,
                        (checkbox, value) -> {
                            draft.setFullbright(value);
                            onDirty.run();
                        }).setBoxOnRightEdge(true).setCustomWidth(72).setMaxTextWidth(56).setCompactText(true));
                fullbrightCheckbox.active = enabled;
                if (enabled) {
                    fullbrightCheckbox.setTooltip(Tooltip
                            .create(Component.translatable("gui.marketblocks.visuals.offer_item_fullbright.tooltip")));
                }

                sectionWidgets.add(en -> {
                    fullbrightCheckbox.active = en;
                    fullbrightCheckbox.setTooltip(en
                            ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.offer_item_fullbright.tooltip"))
                            : null);
                });

                CustomSlider scaleSlider = host.addSettingsWidget(new CustomSlider(leftPos + 86, topPos + 78, 78, 17,
                        Component.translatable("gui.marketblocks.visuals.scale"), 0.5f, 1.5f, draft.scale(), value -> {
                            draft.setScale(value);
                            onDirty.run();
                        }).setStringFormatter(v -> String.format(Locale.US, "%.2f", v)));
                scaleSlider.active = enabled;
                if (enabled) {
                    scaleSlider.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.scale.tooltip")));
                }

                CustomSlider rotationSlider = host.addSettingsWidget(new CustomSlider(leftX, topPos + 99, 72, 17,
                        Component.translatable("gui.marketblocks.visuals.rotation"), 0.0f, 360.0f, draft.rotation(),
                        value -> {
                            draft.setRotation(value);
                            onDirty.run();
                        }).setStringFormatter(v -> String.format(Locale.US, "%.0f°", v)));
                rotationSlider.active = enabled;
                if (enabled) {
                    rotationSlider.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.rotation.tooltip")));
                }

                CustomSlider spacingYSlider = host.addSettingsWidget(new CustomSlider(leftPos + 86, topPos + 99, 78, 17,
                        Component.translatable("gui.marketblocks.visuals.spacing_y"), 0.0f, 2.0f, draft.spacingY(),
                        value -> {
                            draft.setSpacingY(value);
                            onDirty.run();
                        }).setStringFormatter(v -> String.format(Locale.US, "%.2f", v)));
                spacingYSlider.active = enabled;
                if (enabled) {
                    spacingYSlider.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.spacing_y.tooltip")));
                }

                CustomSlider modeSlider;
                String modeSliderTooltipKey;
                if (currentMode == CrateLayoutMode.STACKED) {
                    modeSlider = host.addSettingsWidget(new CustomSlider(leftX, topPos + 120, 152, 17,
                            Component.translatable("gui.marketblocks.visuals.spacing_xz"), -0.25f, 0.25f,
                            draft.spacingXZ(), value -> {
                                draft.setSpacingXZ(value);
                                onDirty.run();
                            }).setStringFormatter(v -> String.format(Locale.US, "%+.2f", v)));
                    modeSliderTooltipKey = "gui.marketblocks.visuals.spacing_xz.tooltip";
                } else {
                    modeSlider = host.addSettingsWidget(new CustomSlider(leftX, topPos + 120, 152, 17,
                            Component.translatable("gui.marketblocks.visuals.chaos_rotation"), 0.0f, 1.0f,
                            draft.chaosRotation(), value -> {
                                draft.setChaosRotation(value);
                                onDirty.run();
                            }).setStringFormatter(v -> String.format(Locale.US, "%.0f%%", v * 100.0f)));
                    modeSliderTooltipKey = "gui.marketblocks.visuals.chaos_rotation.tooltip";
                }
                modeSlider.active = enabled;
                if (enabled) {
                    modeSlider.setTooltip(Tooltip.create(Component.translatable(modeSliderTooltipKey)));
                }

                sectionWidgets.add(en -> {
                    scaleSlider.active = en;
                    rotationSlider.active = en;
                    spacingYSlider.active = en;
                    modeSlider.active = en;
                    scaleSlider.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.scale.tooltip")) : null);
                    rotationSlider.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.rotation.tooltip")) : null);
                    spacingYSlider.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.spacing_y.tooltip")) : null);
                    modeSlider.setTooltip(en ? Tooltip.create(Component.translatable(modeSliderTooltipKey)) : null);
                });
            }
            case TRADE_STAND -> {
                CompactCheckbox fullbrightCheckbox = host.addSettingsWidget(new CompactCheckbox(
                        leftX, topPos + 30,
                        Component.translatable("gui.marketblocks.visuals.offer_item_fullbright"),
                        host.settingsFont(),
                        draft.fullbright(),
                        12,
                        (checkbox, value) -> {
                            draft.setFullbright(value);
                            onDirty.run();
                        }).setBoxOnRightEdge(true).setCustomWidth(72).setMaxTextWidth(56).setCompactText(true));
                fullbrightCheckbox.active = enabled;
                if (enabled) {
                    fullbrightCheckbox.setTooltip(Tooltip
                            .create(Component.translatable("gui.marketblocks.visuals.offer_item_fullbright.tooltip")));
                }

                CompactCheckbox bobbingCheckbox = host.addSettingsWidget(new CompactCheckbox(
                        leftPos + 86, topPos + 30,
                        Component.translatable("gui.marketblocks.visuals.bobbing"),
                        host.settingsFont(),
                        draft.bobbing(),
                        12,
                        (checkbox, value) -> {
                            draft.setBobbing(value);
                            onDirty.run();
                        }).setBoxOnRightEdge(true).setCustomWidth(78).setMaxTextWidth(62).setCompactText(true));
                bobbingCheckbox.active = enabled;
                if (enabled) {
                    bobbingCheckbox.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.bobbing.tooltip")));
                }

                CustomSlider scaleSlider = host.addSettingsWidget(new CustomSlider(leftX, topPos + 50, 72, 17,
                        Component.translatable("gui.marketblocks.visuals.scale"), 0.5f, 1.5f, draft.scale(), value -> {
                            draft.setScale(value);
                            onDirty.run();
                        }).setStringFormatter(v -> String.format(Locale.US, "%.2f", v)));
                scaleSlider.active = enabled;
                if (enabled) {
                    scaleSlider.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.scale.tooltip")));
                }

                CustomSlider speedSlider = host.addSettingsWidget(new CustomSlider(leftPos + 86, topPos + 50, 78, 17,
                        Component.translatable("gui.marketblocks.visuals.speed"), 0.0f, 1.5f, draft.speed(), value -> {
                            draft.setSpeed(value);
                            onDirty.run();
                        }).setStringFormatter(v -> String.format(Locale.US, "%.2f", v)));
                speedSlider.active = enabled;
                if (enabled) {
                    speedSlider.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.speed.tooltip")));
                }

                CustomSlider heightSlider = host.addSettingsWidget(new CustomSlider(leftX, topPos + 71, 152, 17,
                        Component.translatable("gui.marketblocks.visuals.height"), -0.25f, 0.25f, draft.heightOffset(),
                        value -> {
                            draft.setHeightOffset(value);
                            onDirty.run();
                        }).setStringFormatter(v -> String.format(Locale.US, "%+.2f", v)));
                heightSlider.active = enabled;
                if (enabled) {
                    heightSlider.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.visuals.height.tooltip")));
                }

                sectionWidgets.add(en -> {
                    fullbrightCheckbox.active = en;
                    fullbrightCheckbox.setTooltip(en
                            ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.offer_item_fullbright.tooltip"))
                            : null);
                    bobbingCheckbox.active = en;
                    bobbingCheckbox.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.bobbing.tooltip")) : null);
                    scaleSlider.active = en;
                    scaleSlider.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.scale.tooltip")) : null);
                    speedSlider.active = en;
                    speedSlider.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.speed.tooltip")) : null);
                    heightSlider.active = en;
                    heightSlider.setTooltip(en ? Tooltip.create(Component.translatable("gui.marketblocks.visuals.height.tooltip")) : null);
                });
            }
            case UNKNOWN -> {
            }
        }
    }

    private static Component toggleStateLabel(boolean enabled) {
        return Component.translatable(enabled ? "gui.marketblocks.toggle.on" : "gui.marketblocks.toggle.off");
    }

    private static Component professionLabel(VillagerSettings.Draft draft) {
        return Component.translatable(draft.profession().translationKey());
    }

    public static void buildNotificationSection(SingleOfferShopScreen host,
            NotificationSettings.Draft draft, Runnable onDirty) {
        int leftX = host.getGuiLeft() + 12;
        int topPos = host.getGuiTop();

        CompactCheckbox purchaseCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 30,
                Component.translatable("gui.marketblocks.notifications.purchase"),
                host.settingsFont(),
                draft.notifyOnPurchase(),
                12,
                (checkbox, value) -> {
                    draft.setNotifyOnPurchase(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        purchaseCheckbox
                .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.notifications.purchase.tooltip")));

        CompactCheckbox coOwnersCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 45,
                Component.translatable("gui.marketblocks.notifications.co_owners"),
                host.settingsFont(),
                draft.notifyCoOwners(),
                12,
                (checkbox, value) -> {
                    draft.setNotifyCoOwners(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        coOwnersCheckbox
                .setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.notifications.co_owners.tooltip")));

        CompactCheckbox outOfStockCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 76,
                Component.translatable("gui.marketblocks.notifications.out_of_stock"),
                host.settingsFont(),
                draft.notifyOnOutOfStock(),
                12,
                (checkbox, value) -> {
                    draft.setNotifyOnOutOfStock(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        outOfStockCheckbox.setTooltip(
                Tooltip.create(Component.translatable("gui.marketblocks.notifications.out_of_stock.tooltip")));

        CompactCheckbox outputFullCheckbox = host.addSettingsWidget(new CompactCheckbox(
                leftX, topPos + 91,
                Component.translatable("gui.marketblocks.notifications.output_full"),
                host.settingsFont(),
                draft.notifyOnOutputFull(),
                12,
                (checkbox, value) -> {
                    draft.setNotifyOnOutputFull(value);
                    onDirty.run();
                }).setBoxOnRightEdge(true).setCustomWidth(152).setCompactText(true));
        outputFullCheckbox.setTooltip(
                Tooltip.create(Component.translatable("gui.marketblocks.notifications.output_full.tooltip")));
    }

    public static void renderNotificationsBg(GuiGraphics graphics, Font font, int leftPos, int topPos) {
        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.notifications.group.trade_activity"),
                leftPos + 7, topPos + 23, 162, 40);

        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.notifications.group.status_warnings"),
                leftPos + 7, topPos + 69, 162, 40);
    }

    public static void buildAccessSection(SingleOfferShopScreen host,
            AccessSettings.Draft accessDraft,
            SingleOfferOwnerListPanel ownerListPanel,
            boolean isPrimaryOwner,
            Runnable saveListPanelToDraft,
            Runnable rebuildUI,
            Runnable onDirty) {
        int leftPos = host.getGuiLeft();
        int topPos = host.getGuiTop();
        boolean isAdminShop = accessDraft != null && accessDraft.adminShopEnabled();
        if (isAdminShop) {
            ownerListPanel.setListMode(SingleOfferOwnerListPanel.ListMode.ACCESS_LIST);
        }
        boolean isOwnersMode = !isAdminShop
                && ownerListPanel.getListMode() == SingleOfferOwnerListPanel.ListMode.OWNERS;

        Button ownersBtn = host.addSettingsWidget(Button.builder(
                SingleOfferOwnerListPanel.ListMode.OWNERS.title(),
                b -> {
                    if (!isAdminShop && !isOwnersMode) {
                        saveListPanelToDraft.run();
                        ownerListPanel.setListMode(SingleOfferOwnerListPanel.ListMode.OWNERS);
                        rebuildUI.run();
                    }
                }).bounds(leftPos + 11, topPos + 30, 76, 14).build());
        ownersBtn.active = isPrimaryOwner && !isAdminShop && !isOwnersMode;
        ownersBtn.setTooltip(Tooltip.create(Component.translatable(isAdminShop
                ? "gui.marketblocks.access.edit_owners.disabled_admin.tooltip"
                : "gui.marketblocks.access.edit_owners.tooltip")));

        Button accessBtn = host.addSettingsWidget(Button.builder(
                SingleOfferOwnerListPanel.ListMode.ACCESS_LIST.title(),
                b -> {
                    if (isOwnersMode) {
                        saveListPanelToDraft.run();
                        ownerListPanel.setListMode(SingleOfferOwnerListPanel.ListMode.ACCESS_LIST);
                        rebuildUI.run();
                    }
                }).bounds(leftPos + 89, topPos + 30, 76, 14).build());
        accessBtn.active = isPrimaryOwner && isOwnersMode;
        accessBtn.setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.access.edit_access_list.tooltip")));

        if (!isOwnersMode && isPrimaryOwner) {
            boolean isWhitelist = accessDraft.accessMode() == AccessMode.WHITELIST;
            Component filterTitle = Component.translatable(isWhitelist
                    ? "gui.marketblocks.access.filter_whitelist"
                    : "gui.marketblocks.access.filter_blacklist");
            Button filterBtn = host.addSettingsWidget(Button.builder(
                    filterTitle,
                    b -> {
                        saveListPanelToDraft.run();
                        accessDraft.setAccessMode(accessDraft.accessMode().next());
                        onDirty.run();
                        rebuildUI.run();
                    }).bounds(leftPos + 11, topPos + 46, 154, 14).build());
            filterBtn.setTooltip(Tooltip.create(Component.translatable(isWhitelist
                    ? "gui.marketblocks.access.filter_whitelist.tooltip"
                    : "gui.marketblocks.access.filter_blacklist.tooltip")));
        }

        ownerListPanel.prepareAndRender(host, accessDraft, topPos + 77, isPrimaryOwner, onDirty);
    }

    public static void renderAccessBg(GuiGraphics graphics, Font font, int leftPos, int topPos,
            SingleOfferOwnerListPanel.ListMode listMode, AccessMode accessMode, int selectedOwnersCount, int maxOwners) {
        GroupBox.render(graphics, font,
                Component.translatable("gui.marketblocks.access.group.management"),
                leftPos + 7, topPos + 23, 162, 40);

        if (listMode == SingleOfferOwnerListPanel.ListMode.OWNERS) {
            int badgeX = leftPos + 11;
            int badgeY = topPos + 46;
            int badgeW = 154;
            int badgeH = 14;

            ShopUiHelper.drawInsetBox(graphics, badgeX, badgeY, badgeW, badgeH, 0xFF222222, 0xFF373737);

            Component counter = Component.translatable("gui.marketblocks.access.counter", selectedOwnersCount, maxOwners);
            int tw = font.width(counter);
            int textX = badgeX + (badgeW - tw) / 2;
            int textY = badgeY + (badgeH - font.lineHeight) / 2 + 1;
            int textColor = selectedOwnersCount >= maxOwners ? 0xFFFFAA00 : 0xFF55FF55;
            graphics.drawString(font, counter, textX, textY, textColor, false);
        }

        Component box2Title;
        if (listMode == SingleOfferOwnerListPanel.ListMode.OWNERS) {
            box2Title = Component.translatable("gui.marketblocks.access.group.players");
        } else if (accessMode == AccessMode.WHITELIST) {
            box2Title = Component.translatable("gui.marketblocks.access.group.whitelist");
        } else {
            box2Title = Component.translatable("gui.marketblocks.access.group.blacklist");
        }
        GroupBox.render(graphics, font, box2Title, leftPos + 7, topPos + 69, 162, 69);
    }

    public static class ShopIdButton extends Button {
        private final String rawId;

        public ShopIdButton(int x, int y, int width, int height, String shopId) {
            super(x, y, width, height, Component.literal("#" + (shopId == null || shopId.isEmpty() ? "----" : shopId)), b -> {
                if (shopId != null && !shopId.isEmpty()) {
                    Minecraft.getInstance().keyboardHandler.setClipboard("#" + shopId);
                    if (Minecraft.getInstance().player != null) {
                        Minecraft.getInstance().player.displayClientMessage(
                                Component.translatable("gui.marketblocks.general.shop_id.copied", "#" + shopId), true);
                    }
                }
            }, DEFAULT_NARRATION);
            this.rawId = (shopId == null || shopId.isEmpty()) ? "----" : shopId;
            setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.general.shop_id.tooltip", "#" + this.rawId)));
        }

        @Override
        protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int bg = isHoveredOrFocused() ? 0xFF2F2F2F : 0xFF222222;
            int border = isHoveredOrFocused() ? 0xFF555555 : 0xFF373737;

            ShopUiHelper.drawInsetBox(graphics, getX(), getY(), width, height, bg, border);

            Font font = Minecraft.getInstance().font;
            Component text = Component.literal("#" + rawId);
            int tw = font.width(text);
            int textX = getX() + (width - tw) / 2;
            int textY = getY() + (height - font.lineHeight) / 2 + 1;
            int textColor = isHoveredOrFocused() ? 0xFFFFAA00 : 0xFFAAAAAA;
            graphics.drawString(font, text, textX, textY, textColor, false);
        }
    }
}
