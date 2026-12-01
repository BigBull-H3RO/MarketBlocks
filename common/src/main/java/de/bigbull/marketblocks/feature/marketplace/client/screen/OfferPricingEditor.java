package de.bigbull.marketblocks.feature.marketplace.client.screen;

import de.bigbull.marketblocks.feature.marketplace.data.DemandPricing;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceUpdateOfferPricingPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/**
 * Modal dialog for editing the demand-pricing configuration of a single marketplace offer.
 */
public class OfferPricingEditor extends BaseModalScreen {
    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT = 190;
    private static final int INPUT_X_OFFSET = 164;

    private final UUID offerId;
    private final DemandPricing currentPricing;

    private boolean enablePricing;
    private Volatility volatility;
    private String baseValue;
    private String minValue;
    private String maxValue;

    private EditBox baseMultiplierInput;
    private EditBox minMultiplierInput;
    private EditBox maxMultiplierInput;

    public OfferPricingEditor(Screen parent, UUID offerId, DemandPricing currentPricing) {
        super(Component.translatable("gui.marketblocks.marketplace.editor.pricing.title"), parent, PANEL_WIDTH, PANEL_HEIGHT);
        this.offerId = offerId;
        this.currentPricing = currentPricing != null ? currentPricing : DemandPricing.disabled();
        this.enablePricing = this.currentPricing.enabled();
        this.volatility = this.currentPricing.volatility();
        this.baseValue = String.valueOf((int) Math.round(this.currentPricing.baseMultiplier() * 100));
        this.minValue = String.valueOf((int) Math.round(this.currentPricing.minMultiplier() * 100));
        this.maxValue = String.valueOf((int) Math.round(this.currentPricing.maxMultiplier() * 100));
    }

    @Override
    protected void init() {
        initModalBounds();

        createPricingInputs();
        createActionButtons(30, 84, PANEL_HEIGHT - 28, Component.translatable("gui.marketblocks.save"), this::savePricing);
        setInitialFocus(baseMultiplierInput);
    }

    private void createPricingInputs() {
        int inputX = panelLeft + INPUT_X_OFFSET;
        int rowStartY = panelTop + INPUT_START_Y_OFFSET;

        this.addRenderableWidget(Button.builder(pricingToggleMessage(), button -> {
            enablePricing = !enablePricing;
            button.setMessage(pricingToggleMessage());
        }).bounds(inputX, rowStartY - 1, INPUT_WIDTH, 20).build());

        this.baseMultiplierInput = createFilteredInput(inputX, rowStartY + ROW_SPACING, baseValue, OfferPricingEditor::isIntegerInput);
        this.baseMultiplierInput.setResponder(v -> baseValue = v);
        this.minMultiplierInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 2), minValue, OfferPricingEditor::isIntegerInput);
        this.minMultiplierInput.setResponder(v -> minValue = v);
        this.maxMultiplierInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 3), maxValue, OfferPricingEditor::isIntegerInput);
        this.maxMultiplierInput.setResponder(v -> maxValue = v);

        this.addRenderableWidget(Button.builder(volatilityMessage(), button -> {
            cycleVolatility();
            button.setMessage(volatilityMessage());
        }).bounds(inputX, rowStartY + (ROW_SPACING * 4) - 1, INPUT_WIDTH, 20).build());
    }

    private void cycleVolatility() {
        Volatility[] vals = Volatility.values();
        this.volatility = vals[(this.volatility.ordinal() + 1) % vals.length];
    }

    private Component volatilityMessage() {
        return Component.translatable("gui.marketblocks.marketplace.editor.pricing.volatility."
                + volatility.getSerializedName());
    }

    private Component pricingToggleMessage() {
        return Component.translatable(enablePricing
                ? "gui.marketblocks.marketplace.editor.pricing.enabled"
                : "gui.marketblocks.marketplace.editor.pricing.disabled");
    }

    private void savePricing() {
        int basePercent = parseIntegerOrDefault(baseMultiplierInput.getValue(),
                (int) Math.round(currentPricing.baseMultiplier() * 100));
        int minPercent = parseIntegerOrDefault(minMultiplierInput.getValue(),
                (int) Math.round(currentPricing.minMultiplier() * 100));
        int maxPercent = parseIntegerOrDefault(maxMultiplierInput.getValue(),
                (int) Math.round(currentPricing.maxMultiplier() * 100));

        double baseMultiplier = basePercent / 100.0;
        double minMultiplier = minPercent / 100.0;
        double maxMultiplier = maxPercent / 100.0;

        if (minMultiplier > maxMultiplier) {
            notifyClient(Component.translatable("message.marketblocks.marketplace.pricing.invalid_data"));
            return;
        }

        DemandPricing newPricing = new DemandPricing(enablePricing, baseMultiplier, volatility,
                minMultiplier, maxMultiplier);
        NetworkHandler.sendToServer(new MarketplaceUpdateOfferPricingPacket(offerId, newPricing));
        this.onClose();
    }

    private static boolean isIntegerInput(String value) {
        return value.isEmpty() || value.matches("\\d{0,6}");
    }

    private static int parseIntegerOrDefault(String rawValue, int fallback) {
        String value = rawValue == null ? "" : rawValue.trim();
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    protected void renderPanelForeground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int labelX = panelLeft + LABEL_X_OFFSET;
        int rowStartY = panelTop + LABEL_START_Y_OFFSET;
        int maxLabelW = (panelLeft + INPUT_X_OFFSET) - labelX - 6;

        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.pricing.label",
                "gui.marketblocks.marketplace.editor.pricing.label.tooltip", labelX, rowStartY, maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.pricing.base",
                "gui.marketblocks.marketplace.editor.pricing.base.tooltip", labelX, rowStartY + ROW_SPACING, maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.pricing.min",
                "gui.marketblocks.marketplace.editor.pricing.min.tooltip", labelX, rowStartY + (ROW_SPACING * 2), maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.pricing.max",
                "gui.marketblocks.marketplace.editor.pricing.max.tooltip", labelX, rowStartY + (ROW_SPACING * 3), maxLabelW, mouseX, mouseY);
        renderLabelRow(guiGraphics, "gui.marketblocks.marketplace.editor.pricing.volatility",
                "gui.marketblocks.marketplace.editor.pricing.volatility.tooltip", labelX, rowStartY + (ROW_SPACING * 4), maxLabelW, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isConfirmKey(keyCode)) {
            savePricing();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
