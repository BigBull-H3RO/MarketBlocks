package de.bigbull.marketblocks.feature.marketplace.client.screen;

import de.bigbull.marketblocks.feature.marketplace.data.DemandPricing;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceUpdateOfferPricingPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Modal dialog for editing demand-pricing settings of a shop offer.
 */
public class OfferPricingEditor extends BaseModalScreen {
    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT = 190;
    private static final int INPUT_X_OFFSET = 164;
    private static final int DEFAULT_BASE_PERCENT = 100;
    private static final int DEFAULT_MIN_PERCENT = 25;
    private static final int DEFAULT_MAX_PERCENT = 400;

    private final Consumer<DemandPricing> onSave;
    private final DemandPricing currentPricing;

    private boolean enablePricing;
    private Volatility volatility;
    private String baseValue;
    private String minValue;
    private String maxValue;

    private Button pricingToggleButton;
    private Button volatilityButton;
    private EditBox baseMultiplierInput;
    private EditBox minMultiplierInput;
    private EditBox maxMultiplierInput;

    public OfferPricingEditor(Screen parent, UUID offerId, DemandPricing currentPricing) {
        this(parent, currentPricing,
                pricing -> NetworkHandler.sendToServer(new MarketplaceUpdateOfferPricingPacket(offerId, pricing)));
    }

    public OfferPricingEditor(Screen parent, DemandPricing currentPricing, Consumer<DemandPricing> onSave) {
        super(Component.translatable("gui.marketblocks.marketplace.editor.pricing.title"), parent, PANEL_WIDTH, PANEL_HEIGHT);
        this.onSave = Objects.requireNonNull(onSave, "onSave");
        this.currentPricing = currentPricing != null ? currentPricing : DemandPricing.disabled();
        this.enablePricing = this.currentPricing.enabled();
        this.volatility = this.currentPricing.volatility();
        int basePercent = (int) Math.round(this.currentPricing.baseMultiplier() * 100);
        int minPercent = (int) Math.round(this.currentPricing.minMultiplier() * 100);
        int maxPercent = (int) Math.round(this.currentPricing.maxMultiplier() * 100);
        boolean isUnconfiguredDisabled = !this.enablePricing
                && basePercent == DEFAULT_BASE_PERCENT
                && minPercent == DEFAULT_MIN_PERCENT
                && maxPercent == DEFAULT_MAX_PERCENT;
        this.baseValue = isUnconfiguredDisabled ? "" : String.valueOf(basePercent);
        this.minValue = isUnconfiguredDisabled ? "" : String.valueOf(minPercent);
        this.maxValue = isUnconfiguredDisabled ? "" : String.valueOf(maxPercent);
    }

    @Override
    protected void init() {
        initModalBounds();

        createPricingInputs();
        createActionButtons(30, 84, PANEL_HEIGHT - 28, Component.translatable("gui.marketblocks.save"), this::savePricing);
        setInitialFocus(enablePricing ? baseMultiplierInput : pricingToggleButton);
    }

    private void createPricingInputs() {
        int inputX = panelLeft + INPUT_X_OFFSET;
        int rowStartY = panelTop + INPUT_START_Y_OFFSET;

        this.pricingToggleButton = this.addRenderableWidget(Button.builder(pricingToggleMessage(), button -> {
            enablePricing = !enablePricing;
            button.setMessage(pricingToggleMessage());
            updatePricingFieldsState();
        }).bounds(inputX, rowStartY - 1, INPUT_WIDTH, 20).build());

        this.baseMultiplierInput = createFilteredInput(inputX, rowStartY + ROW_SPACING, baseValue, OfferPricingEditor::isIntegerInput);
        this.baseMultiplierInput.setHint(Component.literal(String.valueOf(DEFAULT_BASE_PERCENT)).withStyle(ChatFormatting.DARK_GRAY));
        this.baseMultiplierInput.setResponder(v -> baseValue = v);

        this.minMultiplierInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 2), minValue, OfferPricingEditor::isIntegerInput);
        this.minMultiplierInput.setHint(Component.literal(String.valueOf(DEFAULT_MIN_PERCENT)).withStyle(ChatFormatting.DARK_GRAY));
        this.minMultiplierInput.setResponder(v -> minValue = v);

        this.maxMultiplierInput = createFilteredInput(inputX, rowStartY + (ROW_SPACING * 3), maxValue, OfferPricingEditor::isIntegerInput);
        this.maxMultiplierInput.setHint(Component.literal(String.valueOf(DEFAULT_MAX_PERCENT)).withStyle(ChatFormatting.DARK_GRAY));
        this.maxMultiplierInput.setResponder(v -> maxValue = v);

        this.volatilityButton = this.addRenderableWidget(Button.builder(volatilityMessage(), button -> {
            cycleVolatility();
            button.setMessage(volatilityMessage());
        }).bounds(inputX, rowStartY + (ROW_SPACING * 4) - 1, INPUT_WIDTH, 20).build());

        updatePricingFieldsState();
    }

    private void updatePricingFieldsState() {
        setInputEnabled(baseMultiplierInput, enablePricing);
        setInputEnabled(minMultiplierInput, enablePricing);
        setInputEnabled(maxMultiplierInput, enablePricing);
        if (volatilityButton != null) {
            volatilityButton.active = enablePricing;
        }
    }

    private static void setInputEnabled(EditBox input, boolean enabled) {
        if (input == null) {
            return;
        }
        input.active = enabled;
        input.setEditable(enabled);
        if (!enabled && input.isFocused()) {
            input.setFocused(false);
        }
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
        int basePercent = parseIntegerOrDefault(baseMultiplierInput.getValue(), DEFAULT_BASE_PERCENT);
        int minPercent = parseIntegerOrDefault(minMultiplierInput.getValue(), DEFAULT_MIN_PERCENT);
        int maxPercent = parseIntegerOrDefault(maxMultiplierInput.getValue(), DEFAULT_MAX_PERCENT);

        double baseMultiplier = basePercent / 100.0;
        double minMultiplier = minPercent / 100.0;
        double maxMultiplier = maxPercent / 100.0;

        if (minMultiplier > maxMultiplier) {
            notifyClient(Component.translatable("message.marketblocks.marketplace.pricing.invalid_data"));
            return;
        }

        DemandPricing newPricing = new DemandPricing(enablePricing, baseMultiplier, volatility,
                minMultiplier, maxMultiplier);
        onSave.accept(newPricing);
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
