package de.bigbull.marketblocks.feature.marketplace.client.screen;

import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceUpdateOfferLimitsPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Modal dialog for editing purchase limits of a shop offer.
 */
public class OfferLimitsEditor extends BaseModalScreen {
    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT_BASE = 186;
    private static final int PANEL_HEIGHT_CUSTOM = 210;
    private static final int INPUT_X_OFFSET = 164;
    private static final String POSITIVE_INT_PATTERN = "\\d{1,9}";

    private enum RestockPreset {
        PLUS_1(1),
        PLUS_10(10),
        PLUS_64(64),
        PLUS_100(100),
        PLUS_1000(1000),
        FULL(-1),
        CUSTOM(-1);

        final int amount;

        RestockPreset(int amount) {
            this.amount = amount;
        }

        static RestockPreset fromLimit(OfferLimit limit) {
            if (limit.isRestockFull()) {
                return FULL;
            }
            int amount = limit.effectiveRestockAmount();
            for (RestockPreset preset : values()) {
                if (preset.amount == amount) {
                    return preset;
                }
            }
            return CUSTOM;
        }

        Component label() {
            return switch (this) {
                case FULL -> Component.translatable("gui.marketblocks.marketplace.editor.limits.restock_mode.full");
                case CUSTOM -> Component.translatable("gui.marketblocks.marketplace.editor.limits.restock_mode.custom");
                default -> Component.literal("+" + amount);
            };
        }
    }

    private boolean globalDailyLimit;
    private final BiConsumer<OfferLimit, Boolean> onSave;
    private String dailyValue;
    private String stockValue;
    private String restockValue;
    private RestockPreset restockPreset;
    private String customRestockValue;

    private EditBox dailyLimitInput;
    private EditBox stockLimitInput;
    private EditBox restockSecondsInput;
    private Button restockModeButton;
    private EditBox customRestockInput;

    public OfferLimitsEditor(Screen parent, UUID offerId, OfferLimit currentLimit, boolean effectiveGlobalDailyLimit) {
        this(parent, currentLimit, effectiveGlobalDailyLimit,
                (limit, ignoredGlobal) -> NetworkHandler.sendToServer(new MarketplaceUpdateOfferLimitsPacket(offerId, limit)));
    }

    public OfferLimitsEditor(Screen parent, OfferLimit currentLimit, boolean globalDailyLimit,
            BiConsumer<OfferLimit, Boolean> onSave) {
        super(Component.translatable("gui.marketblocks.marketplace.editor.limits.title"),
                parent,
                PANEL_WIDTH,
                PANEL_HEIGHT_BASE);
        OfferLimit safeLimit = currentLimit != null ? currentLimit : OfferLimit.unlimited();
        this.globalDailyLimit = globalDailyLimit;
        this.onSave = Objects.requireNonNull(onSave, "onSave");
        this.dailyValue = safeLimit.dailyLimit().map(String::valueOf).orElse("");
        this.stockValue = safeLimit.stockLimit().map(String::valueOf).orElse("");
        this.restockValue = safeLimit.restockSeconds().map(String::valueOf).orElse("");
        this.restockPreset = RestockPreset.fromLimit(safeLimit);
        this.customRestockValue = this.restockPreset == RestockPreset.CUSTOM
                ? String.valueOf(safeLimit.effectiveRestockAmount())
                : "";
        this.panelHeight = this.restockPreset == RestockPreset.CUSTOM ? PANEL_HEIGHT_CUSTOM : PANEL_HEIGHT_BASE;
    }

    @Override
    protected void init() {
        this.panelHeight = restockPreset == RestockPreset.CUSTOM ? PANEL_HEIGHT_CUSTOM : PANEL_HEIGHT_BASE;
        initModalBounds();

        int inputX = panelLeft + INPUT_X_OFFSET;
        int rowStartY = panelTop + INPUT_START_Y_OFFSET;

        this.addRenderableWidget(Button.builder(dailyScopeMessage(), button -> {
            globalDailyLimit = !globalDailyLimit;
            button.setMessage(dailyScopeMessage());
        }).bounds(inputX, rowStartY - 1, INPUT_WIDTH, 20).build());

        this.dailyLimitInput = createFilteredInput(inputX, rowStartY + ROW_SPACING, dailyValue,
                OfferLimitsEditor::isPositiveIntInput);
        this.dailyLimitInput.setHint(Component.literal("5").withStyle(ChatFormatting.DARK_GRAY));
        this.dailyLimitInput.setResponder(v -> dailyValue = v);

        this.stockLimitInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 2), stockValue,
                OfferLimitsEditor::isPositiveIntInput);
        this.stockLimitInput.setHint(Component.literal("64").withStyle(ChatFormatting.DARK_GRAY));
        this.stockLimitInput.setResponder(v -> {
            stockValue = v;
            updateRestockFieldState();
        });

        this.restockSecondsInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 3), restockValue,
                OfferLimitsEditor::isPositiveIntInput);
        this.restockSecondsInput.setHint(Component.literal("300").withStyle(ChatFormatting.DARK_GRAY));
        this.restockSecondsInput.setResponder(v -> restockValue = v);

        this.restockModeButton = this.addRenderableWidget(Button.builder(restockPreset.label(), ignored -> cycleRestockPreset())
                .bounds(inputX, rowStartY + (ROW_SPACING * 4) - 1, INPUT_WIDTH, 20)
                .build());

        if (restockPreset == RestockPreset.CUSTOM) {
            this.customRestockInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 5), customRestockValue,
                    OfferLimitsEditor::isPositiveIntInput);
            this.customRestockInput.setHint(Component.literal("16").withStyle(ChatFormatting.DARK_GRAY));
            this.customRestockInput.setResponder(v -> customRestockValue = v);
        } else {
            this.customRestockInput = null;
        }

        updateRestockFieldState();

        createActionButtons(30, 84, this.panelHeight - 28, Component.translatable("gui.marketblocks.save"),
                this::saveLimits);
        setInitialFocus(dailyLimitInput);
    }

    private void cycleRestockPreset() {
        RestockPreset[] presets = RestockPreset.values();
        RestockPreset previous = restockPreset;
        restockPreset = presets[(restockPreset.ordinal() + 1) % presets.length];
        if ((previous == RestockPreset.CUSTOM) != (restockPreset == RestockPreset.CUSTOM)) {
            rebuildWidgets();
        } else if (restockModeButton != null) {
            restockModeButton.setMessage(restockPreset.label());
        }
    }

    private Component dailyScopeMessage() {
        return Component.translatable(globalDailyLimit
                ? "gui.marketblocks.singleoffer.editor.limits.daily_scope.global"
                : "gui.marketblocks.singleoffer.editor.limits.daily_scope.per_player");
    }

    private static boolean isPositiveIntInput(String raw) {
        return raw.isEmpty() || raw.matches(POSITIVE_INT_PATTERN);
    }

    private void saveLimits() {
        try {
            OfferLimit newLimit = buildUpdatedLimit();
            onSave.accept(newLimit, globalDailyLimit);
            this.onClose();
        } catch (IllegalArgumentException e) {
            notifyClient(Component.translatable("message.marketblocks.marketplace.limits.invalid_positive_int"));
        }
    }

    private void updateRestockFieldState() {
        if (restockSecondsInput == null || stockLimitInput == null) {
            return;
        }
        boolean hasStock = !stockLimitInput.getValue().trim().isEmpty();
        restockSecondsInput.active = hasStock;
        restockSecondsInput.setEditable(hasStock);
        if (!hasStock && restockSecondsInput.isFocused()) {
            restockSecondsInput.setFocused(false);
        }
        if (restockModeButton != null) {
            restockModeButton.active = hasStock;
        }
        if (customRestockInput != null) {
            customRestockInput.active = hasStock;
            customRestockInput.setEditable(hasStock);
            if (!hasStock && customRestockInput.isFocused()) {
                customRestockInput.setFocused(false);
            }
        }
    }

    private OfferLimit buildUpdatedLimit() {
        Integer dailyLimit = parseOptionalPositiveInt(dailyLimitInput.getValue());
        Integer stockLimit = parseOptionalPositiveInt(stockLimitInput.getValue());
        Integer restockSeconds = stockLimit != null ? parseOptionalPositiveInt(restockSecondsInput.getValue()) : null;
        if (dailyLimit == null && stockLimit == null) {
            return OfferLimit.unlimited();
        }

        Integer restockAmount = null;
        Boolean restockFull = null;
        if (stockLimit != null && restockSeconds != null) {
            if (restockPreset == RestockPreset.FULL) {
                restockFull = true;
            } else if (restockPreset == RestockPreset.CUSTOM) {
                Integer custom = parseOptionalPositiveInt(
                        customRestockInput != null ? customRestockInput.getValue() : customRestockValue);
                if (custom == null) {
                    throw new IllegalArgumentException("Custom restock amount must be > 0");
                }
                restockAmount = custom;
            } else {
                restockAmount = restockPreset.amount;
            }
        }

        return new OfferLimit(false, dailyLimit, stockLimit, restockSeconds, globalDailyLimit, restockAmount, restockFull);
    }

    private static Integer parseOptionalPositiveInt(String rawValue) {
        String value = rawValue == null ? "" : rawValue.trim();
        if (value.isEmpty()) {
            return null;
        }
        int parsed = Integer.parseInt(value);
        if (parsed <= 0) {
            throw new IllegalArgumentException("Limit must be > 0");
        }
        return parsed;
    }

    @Override
    protected void renderPanelForeground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int labelX = panelLeft + LABEL_X_OFFSET;
        int rowStartY = panelTop + LABEL_START_Y_OFFSET;
        int maxLabelW = (panelLeft + INPUT_X_OFFSET) - labelX - 6;

        renderLabelRow(guiGraphics, "gui.marketblocks.singleoffer.editor.limits.daily_scope",
                "gui.marketblocks.singleoffer.editor.limits.daily_scope.tooltip", labelX, rowStartY, maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.daily",
                "gui.marketblocks.marketplace.editor.limits.daily.tooltip", labelX, rowStartY + ROW_SPACING, maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.stock",
                "gui.marketblocks.marketplace.editor.limits.stock.tooltip", labelX, rowStartY + (ROW_SPACING * 2), maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.restock",
                "gui.marketblocks.marketplace.editor.limits.restock.tooltip", labelX, rowStartY + (ROW_SPACING * 3), maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.restock_mode",
                "gui.marketblocks.marketplace.editor.limits.restock_mode.tooltip", labelX, rowStartY + (ROW_SPACING * 4), maxLabelW, mouseX, mouseY);
        if (restockPreset == RestockPreset.CUSTOM) {
            renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.restock_custom",
                    "gui.marketblocks.marketplace.editor.limits.restock_custom.tooltip", labelX, rowStartY + (ROW_SPACING * 5), maxLabelW, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isConfirmKey(keyCode)) {
            saveLimits();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
