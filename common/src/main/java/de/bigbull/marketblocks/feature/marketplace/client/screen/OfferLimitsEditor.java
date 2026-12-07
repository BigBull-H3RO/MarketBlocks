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
    private static final int PANEL_WIDTH = 246;
    private static final int PANEL_HEIGHT = 162;
    private static final int INPUT_X_OFFSET = 154;
    private static final int SCOPE_BUTTON_WIDTH = 76;
    private static final String POSITIVE_INT_PATTERN = "\\d{1,9}";

    private boolean globalDailyLimit;
    private final BiConsumer<OfferLimit, Boolean> onSave;
    private String dailyValue;
    private String stockValue;
    private String restockValue;

    private EditBox dailyLimitInput;
    private EditBox stockLimitInput;
    private EditBox restockSecondsInput;

    public OfferLimitsEditor(Screen parent, UUID offerId, OfferLimit currentLimit, boolean effectiveGlobalDailyLimit) {
        this(parent, currentLimit, effectiveGlobalDailyLimit,
                (limit, ignoredGlobal) -> NetworkHandler.sendToServer(new MarketplaceUpdateOfferLimitsPacket(offerId, limit)));
    }

    public OfferLimitsEditor(Screen parent, OfferLimit currentLimit, boolean globalDailyLimit,
            BiConsumer<OfferLimit, Boolean> onSave) {
        super(Component.translatable("gui.marketblocks.marketplace.editor.limits.title"),
                parent,
                PANEL_WIDTH,
                PANEL_HEIGHT);
        OfferLimit safeLimit = currentLimit != null ? currentLimit : OfferLimit.unlimited();
        this.globalDailyLimit = globalDailyLimit;
        this.onSave = Objects.requireNonNull(onSave, "onSave");
        this.dailyValue = safeLimit.dailyLimit().map(String::valueOf).orElse("");
        this.stockValue = safeLimit.stockLimit().map(String::valueOf).orElse("");
        this.restockValue = safeLimit.restockSeconds().map(String::valueOf).orElse("");
    }

    @Override
    protected void init() {
        initModalBounds();

        int inputX = panelLeft + INPUT_X_OFFSET;
        int rowStartY = panelTop + INPUT_START_Y_OFFSET;

        this.addRenderableWidget(Button.builder(dailyScopeMessage(), button -> {
            globalDailyLimit = !globalDailyLimit;
            button.setMessage(dailyScopeMessage());
        }).bounds(inputX, rowStartY - 1, SCOPE_BUTTON_WIDTH, 20).build());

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
        updateRestockFieldState();

        createActionButtons(26, 84, this.panelHeight - 28, Component.translatable("gui.marketblocks.save"),
                this::saveLimits);
        setInitialFocus(dailyLimitInput);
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
    }

    private OfferLimit buildUpdatedLimit() {
        Integer dailyLimit = parseOptionalPositiveInt(dailyLimitInput.getValue());
        Integer stockLimit = parseOptionalPositiveInt(stockLimitInput.getValue());
        Integer restockSeconds = stockLimit != null ? parseOptionalPositiveInt(restockSecondsInput.getValue()) : null;
        return (dailyLimit == null && stockLimit == null)
                ? OfferLimit.unlimited()
                : new OfferLimit(false, dailyLimit, stockLimit, restockSeconds, globalDailyLimit);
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
