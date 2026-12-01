package de.bigbull.marketblocks.feature.marketplace.client.screen;

import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceUpdateOfferLimitsPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/**
 * Modal dialog for editing the purchase limits of a single marketplace offer.
 */
public class OfferLimitsEditor extends BaseModalScreen {
    private static final int PANEL_WIDTH = 236;
    private static final int PANEL_HEIGHT = 138;
    private static final int INPUT_X_OFFSET = 154;
    private static final String POSITIVE_INT_PATTERN = "\\d{1,9}";

    private final UUID offerId;
    private String dailyValue;
    private String stockValue;
    private String restockValue;

    private EditBox dailyLimitInput;
    private EditBox stockLimitInput;
    private EditBox restockSecondsInput;

    public OfferLimitsEditor(Screen parent, UUID offerId, OfferLimit currentLimit) {
        super(Component.translatable("gui.marketblocks.marketplace.editor.limits.title"), parent, PANEL_WIDTH, PANEL_HEIGHT);
        OfferLimit safeLimit = currentLimit != null ? currentLimit : OfferLimit.unlimited();
        this.offerId = offerId;
        this.dailyValue = safeLimit.dailyLimit().map(String::valueOf).orElse("");
        this.stockValue = safeLimit.stockLimit().map(String::valueOf).orElse("");
        this.restockValue = safeLimit.restockSeconds().map(String::valueOf).orElse("");
    }

    @Override
    protected void init() {
        initModalBounds();

        int inputX = panelLeft + INPUT_X_OFFSET;
        int rowStartY = panelTop + INPUT_START_Y_OFFSET;

        this.dailyLimitInput = createFilteredInput(inputX, rowStartY, dailyValue, OfferLimitsEditor::isPositiveIntInput);
        this.dailyLimitInput.setResponder(v -> dailyValue = v);
        this.stockLimitInput = createFilteredInput(inputX, rowStartY + ROW_SPACING, stockValue, OfferLimitsEditor::isPositiveIntInput);
        this.stockLimitInput.setResponder(v -> stockValue = v);
        this.restockSecondsInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 2), restockValue, OfferLimitsEditor::isPositiveIntInput);
        this.restockSecondsInput.setResponder(v -> restockValue = v);

        createActionButtons(26, 84, PANEL_HEIGHT - 28, Component.translatable("gui.marketblocks.save"), this::saveLimits);
        setInitialFocus(dailyLimitInput);
    }

    private static boolean isPositiveIntInput(String raw) {
        return raw.isEmpty() || raw.matches(POSITIVE_INT_PATTERN);
    }

    private void saveLimits() {
        try {
            OfferLimit newLimit = buildUpdatedLimit();
            NetworkHandler.sendToServer(new MarketplaceUpdateOfferLimitsPacket(offerId, newLimit));
            this.onClose();
        } catch (IllegalArgumentException e) {
            notifyClient(Component.translatable("message.marketblocks.marketplace.limits.invalid_positive_int"));
        }
    }

    private OfferLimit buildUpdatedLimit() {
        Integer dailyLimit = parseOptionalPositiveInt(dailyLimitInput.getValue());
        Integer stockLimit = parseOptionalPositiveInt(stockLimitInput.getValue());
        Integer restockSeconds = parseOptionalPositiveInt(restockSecondsInput.getValue());
        return (dailyLimit == null && stockLimit == null && restockSeconds == null)
                ? OfferLimit.unlimited()
                : new OfferLimit(false, dailyLimit, stockLimit, restockSeconds);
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

        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.daily",
                "gui.marketblocks.marketplace.editor.limits.daily.tooltip", labelX, rowStartY, maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.stock",
                "gui.marketblocks.marketplace.editor.limits.stock.tooltip", labelX, rowStartY + ROW_SPACING, maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.limits.restock",
                "gui.marketblocks.marketplace.editor.limits.restock.tooltip", labelX, rowStartY + (ROW_SPACING * 2), maxLabelW, mouseX, mouseY);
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
