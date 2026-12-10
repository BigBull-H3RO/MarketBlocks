package de.bigbull.marketblocks.feature.marketplace.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.Predicate;

/**
 * Base class for modal dialogs rendered over an existing screen.
 */
public abstract class BaseModalScreen extends Screen {
    static final int BACKGROUND_MOUSE_OFFSCREEN = -10000;

    protected static final int ROW_SPACING = 24;
    protected static final int INPUT_WIDTH = 66;
    protected static final int INPUT_HEIGHT = 18;
    protected static final int LABEL_X_OFFSET = 14;
    protected static final int LABEL_START_Y_OFFSET = 35;
    protected static final int INPUT_START_Y_OFFSET = 30;

    protected final Screen parent;
    protected final int panelWidth;
    protected int panelHeight;

    protected int panelLeft;
    protected int panelTop;

    protected BaseModalScreen(Component title, Screen parent, int panelWidth, int panelHeight) {
        super(title);
        this.parent = parent;
        this.panelWidth = panelWidth;
        this.panelHeight = panelHeight;
    }

    protected final void initModalBounds() {
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
    }

    @Override
    public void resize(int width, int height) {
        if (this.parent != null) {
            this.parent.resize(width, height);
        }
        super.resize(width, height);
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.parent != null) {
            this.parent.extractBackground(guiGraphics, BACKGROUND_MOUSE_OFFSCREEN, BACKGROUND_MOUSE_OFFSCREEN, partialTick);
        } else {
            this.extractTransparentBackground(guiGraphics);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderParentBackdrop(guiGraphics, partialTick);
        guiGraphics.nextStratum();
        renderDimLayer(guiGraphics);
        renderModalPanel(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void renderDimLayer(GuiGraphicsExtractor guiGraphics) {
        guiGraphics.fill(0, 0, this.width, this.height, 0x88000000);
    }

    private void renderModalPanel(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderPanelBackground(guiGraphics);
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        renderPanelForeground(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void renderParentBackdrop(GuiGraphicsExtractor guiGraphics, float partialTick) {
        if (this.parent instanceof MarketplaceScreen marketplaceScreen) {
            marketplaceScreen.renderModalBackdrop(guiGraphics, partialTick);
        } else if (this.parent != null) {
            this.parent.extractRenderState(guiGraphics, BACKGROUND_MOUSE_OFFSCREEN, BACKGROUND_MOUSE_OFFSCREEN, partialTick);
        }
    }

    protected void renderPanelBackground(GuiGraphicsExtractor guiGraphics) {
        guiGraphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth,
                this.panelTop + this.panelHeight, 0xFF151515);
        guiGraphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + 20,
                0xFF2B2B2B);
        guiGraphics.outline(this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight, 0xFF555555);
        guiGraphics.text(this.font, this.title,
                this.panelLeft + (this.panelWidth - this.font.width(this.title)) / 2, this.panelTop + 6, 0xFFFFFFFF,
                false);
    }

    protected abstract void renderPanelForeground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick);

    protected EditBox createFilteredInput(int x, int y, String value, Predicate<String> filter) {
        String initialValue = value == null ? "" : value;
        final String[] lastValid = new String[] { initialValue };
        final boolean[] reverting = new boolean[] { false };
        EditBox input = new EditBox(this.font, x, y, INPUT_WIDTH, INPUT_HEIGHT, Component.empty()) {
            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                if (!this.isActive()) {
                    graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0xFF3A3A3A);
                    graphics.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1,
                            0xFF1A1A1A);
                    if (!this.getValue().isEmpty()) {
                        graphics.text(font, this.getValue(), getX() + 4, getY() + (getHeight() - 8) / 2,
                                0xFF555555, false);
                    }
                    return;
                }
                super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            }
        };
        input.setResponder(raw -> {
            if (reverting[0]) {
                return;
            }
            if (filter == null || filter.test(raw)) {
                lastValid[0] = raw;
            } else {
                reverting[0] = true;
                input.setValue(lastValid[0]);
                reverting[0] = false;
            }
        });
        input.setValue(initialValue);
        this.addRenderableWidget(input);
        return input;
    }

    protected Button createActionButtons(int leftInset, int buttonWidth, int yOffset, Component confirmLabel,
            Runnable onConfirm) {
        Button confirmButton = Button.builder(confirmLabel, ignored -> onConfirm.run())
                .bounds(panelLeft + leftInset, panelTop + yOffset, buttonWidth, 20)
                .build();
        this.addRenderableWidget(confirmButton);
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, ignored -> this.onClose())
                .bounds(panelLeft + panelWidth - leftInset - buttonWidth, panelTop + yOffset, buttonWidth, 20)
                .build());
        return confirmButton;
    }

    protected void renderLabelRow(GuiGraphicsExtractor guiGraphics, String labelKey, String tooltipKey, int x, int y,
            int maxWidth, int mouseX, int mouseY) {
        Component comp = Component.translatable(labelKey);
        int textWidth;
        if (this.font.width(comp) > maxWidth) {
            String truncated = this.font.plainSubstrByWidth(comp.getString(), Math.max(0, maxWidth - this.font.width("..."))) + "...";
            guiGraphics.text(this.font, truncated, x, y, 0xFFCFCFCF, false);
            textWidth = this.font.width(truncated);
        } else {
            guiGraphics.text(this.font, comp, x, y, 0xFFCFCFCF, false);
            textWidth = this.font.width(comp);
        }

        if (mouseX >= x && mouseX <= x + textWidth && mouseY >= y && mouseY <= y + this.font.lineHeight) {
            List<FormattedCharSequence> lines = this.font.split(Component.translatable(tooltipKey), 200);
            guiGraphics.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    protected static boolean isConfirmKey(int keyCode) {
        return keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER;
    }

    protected void notifyClient(Component message) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.sendOverlayMessage(message);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    protected void renderTooltipIfHovered(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int x, int y,
            String translationKey) {
        int w = 80;
        if (mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + font.lineHeight) {
            List<FormattedCharSequence> lines = font.split(Component.translatable(translationKey), 200);
            guiGraphics.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }
}
