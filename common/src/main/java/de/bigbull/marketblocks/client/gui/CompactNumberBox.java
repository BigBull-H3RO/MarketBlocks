package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Compact numeric text box with gold border and dark interior.
 */
public class CompactNumberBox extends EditBox {
    private static final int BORDER_FOCUSED = 0xFFFFFF77;
    private static final int BORDER_NORMAL = 0xFFFFDD33;
    private static final int BORDER_DISABLED = 0xFF353535;
    private static final int BG_COLOR = 0xFF000000;
    private static final int BG_COLOR_DISABLED = 0xFF181818;
    private static final int TEXT_COLOR = 0xFFFFFF55;
    private static final int TEXT_COLOR_DISABLED = 0xFF707070;
    private static final int TEXT_X_OFFSET = 4;

    private boolean lastActive = true;

    private Predicate<String> filter = s -> true;
    private Consumer<String> customResponder;
    private String lastValidValue = "";
    private boolean reverting = false;

    public CompactNumberBox(Font font, int x, int y, int width, int height, Component message) {
        super(font, x, y, width, height, message);
        this.setBordered(false);
        this.setTextColor(TEXT_COLOR);
        this.setTextColorUneditable(TEXT_COLOR_DISABLED);
        super.setResponder(val -> {
            if (this.reverting) {
                return;
            }
            if (this.filter != null && !this.filter.test(val)) {
                this.reverting = true;
                this.setValue(this.lastValidValue);
                this.reverting = false;
            } else {
                this.lastValidValue = val;
                if (this.customResponder != null) {
                    this.customResponder.accept(val);
                }
            }
        });
    }

    public void setFilter(Predicate<String> filter) {
        this.filter = filter;
    }

    @Override
    public void setResponder(Consumer<String> responder) {
        this.customResponder = responder;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (!focused && this.getValue().isEmpty()) {
            this.setValue("1");
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean isDoubleClick) {
        super.onClick(new MouseButtonEvent(Math.max(getX(), event.x() - TEXT_X_OFFSET), event.y(), event.buttonInfo()),
                isDoubleClick);
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (!this.isVisible()) {
            return;
        }

        boolean active = this.isActive();
        if (active != this.lastActive) {
            this.lastActive = active;
            this.setTextColor(active ? TEXT_COLOR : TEXT_COLOR_DISABLED);
        }

        int x = getX();
        int y = getY();
        int w = this.width;
        int h = this.height;
        int borderColor = !active ? BORDER_DISABLED : (this.isFocused() ? BORDER_FOCUSED : BORDER_NORMAL);
        int bgColor = active ? BG_COLOR : BG_COLOR_DISABLED;

        graphics.fill(x, y, x + w, y + h, borderColor);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bgColor);

        int textYOffset = (h - 8) / 2;
        graphics.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        graphics.pose().pushMatrix();
        graphics.pose().translate(TEXT_X_OFFSET, textYOffset);
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popMatrix();
        graphics.disableScissor();
    }
}
