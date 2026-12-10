package de.bigbull.marketblocks.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Custom slider widget with a compact header label and value badge.
 */
public class CustomSlider extends AbstractWidget {
    private static final int TRACK_HEIGHT = 5;
    private static final int THUMB_WIDTH = 6;
    private static final int THUMB_HEIGHT = 9;
    private static final int BADGE_HEIGHT = 9;

    private static final int TRACK_BORDER = 0xFF141414;
    private static final int TRACK_FILLED_TOP = 0xFF626262;
    private static final int TRACK_FILLED_BOTTOM = 0xFF505050;
    private static final int TRACK_EMPTY_TOP = 0xFF383838;
    private static final int TRACK_EMPTY_BOTTOM = 0xFF282828;

    private static final int THUMB_BORDER = 0xFF141414;
    private static final int THUMB_HIGHLIGHT = 0xFFA2A2A2;
    private static final int THUMB_BODY = 0xFF727272;
    private static final int THUMB_SHADOW = 0xFF424242;
    private static final int THUMB_HIGHLIGHT_HOVER = 0xFFC4C4C4;
    private static final int THUMB_BODY_HOVER = 0xFF8A8A8A;
    private static final int THUMB_SHADOW_HOVER = 0xFF545454;

    private static final int BADGE_BG = 0xFF383838;
    private static final int BADGE_BORDER = 0xFF1C1C1C;
    private static final int BADGE_TEXT = 0xFFFFFFFF;
    private static final int LABEL_COLOR = 0xFF303030;
    private static final int LABEL_COLOR_DISABLED = 0xFF808080;

    protected final float min;
    protected final float max;
    protected float currentValue;
    protected float step;
    protected double ratio;
    protected Component prefix;
    protected Consumer<Float> onValueChanged;
    protected Function<Float, Component> valueFormatter;
    protected boolean isDragging = false;
    protected Tooltip badgeTooltip;

    public CustomSlider(int x, int y, int width, int height, @Nullable Component prefix,
            float min, float max, float value, @Nullable Consumer<Float> onValueChanged) {
        super(x, y, width, height, prefix != null ? prefix : Component.empty());
        this.prefix = prefix;
        this.min = min;
        this.max = max;
        this.step = 0.0f;
        this.currentValue = Math.clamp(value, min, max);
        this.ratio = computeRatio(this.currentValue);
        this.onValueChanged = onValueChanged;
    }

    public CustomSlider setStep(float step) {
        this.step = (Float.isFinite(step) && step > 0.0f) ? step : 0.0f;
        this.currentValue = snapValue(this.currentValue);
        this.ratio = computeRatio(this.currentValue);
        return this;
    }

    public CustomSlider setStringFormatter(Function<Float, String> formatter) {
        this.valueFormatter = formatter != null ? val -> Component.literal(formatter.apply(val)) : null;
        return this;
    }

    @Override
    public void setTooltip(@Nullable Tooltip tooltip) {
        super.setTooltip(null);
        this.badgeTooltip = tooltip;
    }

    public boolean isDragging() {
        return this.isDragging;
    }

    public void setValue(float val) {
        float snapped = snapValue(val);
        boolean changed = Math.abs(snapped - this.currentValue) > 1e-6f;
        this.currentValue = snapped;
        this.ratio = computeRatio(snapped);
        if (changed && this.onValueChanged != null) {
            this.onValueChanged.accept(this.currentValue);
        }
    }

    private void setRatio(double r) {
        double clampedRatio = Math.clamp(r, 0.0, 1.0);
        float raw = this.min + (float) clampedRatio * (this.max - this.min);
        float snapped = snapValue(raw);
        this.ratio = computeRatio(snapped);
        if (Math.abs(snapped - this.currentValue) > 1e-6f) {
            this.currentValue = snapped;
            if (this.onValueChanged != null) {
                this.onValueChanged.accept(this.currentValue);
            }
        }
    }

    private float snapValue(float val) {
        float clamped = Float.isFinite(val) ? Math.clamp(val, this.min, this.max) : this.min;
        if (this.step > 0.0f) {
            clamped = Math.round((clamped - this.min) / this.step) * this.step + this.min;
            clamped = Math.clamp(clamped, this.min, this.max);
        }
        return Math.abs(clamped) < 1e-6f ? 0.0f : clamped;
    }

    private double computeRatio(float val) {
        return (this.max > this.min) ? Math.clamp((double) (val - this.min) / (double) (this.max - this.min), 0.0, 1.0) : 0.0;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (this.active && this.visible && this.isValidClickButton(event.buttonInfo())
                && this.isMouseOver(event.x(), event.y())) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            this.isDragging = true;
            updateFromMouse(event.x());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.visible && this.active && this.isDragging && this.isValidClickButton(event.buttonInfo())) {
            updateFromMouse(event.x());
            return true;
        }
        return false;
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
        if (this.visible && this.active && this.isDragging) {
            updateFromMouse(event.x());
        }
    }

    @Override
    public void onRelease(MouseButtonEvent event) {
        this.isDragging = false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.isValidClickButton(event.buttonInfo())) {
            this.isDragging = false;
        }
        return super.mouseReleased(event);
    }

    private void updateFromMouse(double mouseX) {
        int usableWidth = this.width - THUMB_WIDTH;
        if (usableWidth <= 0) {
            return;
        }
        double r = (mouseX - (double) (getX() + THUMB_WIDTH / 2)) / (double) usableWidth;
        setRatio(r);
    }

    private int getTrackY() {
        boolean compact = this.height < 14;
        return compact ? getY() + (this.height - TRACK_HEIGHT) / 2 : getY() + this.height - TRACK_HEIGHT - 2;
    }

    private int getThumbY() {
        return getTrackY() - (THUMB_HEIGHT - TRACK_HEIGHT) / 2;
    }

    private int getThumbX() {
        int usableWidth = Math.max(0, this.width - THUMB_WIDTH);
        return getX() + (int) (this.ratio * usableWidth);
    }

    private Component formatCurrentValue() {
        return (this.valueFormatter != null)
                ? this.valueFormatter.apply(this.currentValue)
                : Component.literal(String.format(Locale.US, "%.2f", this.currentValue));
    }

    private ScreenRectangle getBadgeRectangle(Font font, Component valText) {
        int badgeW = font.width(valText) + 6;
        int badgeX = getX() + this.width - badgeW;
        int badgeY = getY() - 2;
        return new ScreenRectangle(badgeX, badgeY, badgeW, BADGE_HEIGHT);
    }

    private boolean isBadgeHovered(double mouseX, double mouseY, ScreenRectangle badgeRect) {
        if (!this.visible || this.height < 14 || this.isDragging) {
            return false;
        }
        return mouseX >= badgeRect.left() && mouseX < badgeRect.left() + badgeRect.width()
                && mouseY >= badgeRect.top() && mouseY < badgeRect.top() + badgeRect.height();
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        if (!this.active || !this.visible) {
            return false;
        }
        int thumbY = getThumbY();
        int maxY = Math.max(getY() + this.height, thumbY + THUMB_HEIGHT);
        return mouseX >= getX() && mouseX <= getX() + this.width
                && mouseY >= thumbY && mouseY <= maxY;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxY = Math.max(getY() + this.height, getThumbY() + THUMB_HEIGHT);
        boolean overWidget = mouseX >= getX() && mouseX <= getX() + this.width
                && mouseY >= getY() - 2 && mouseY <= maxY;
        if (this.visible && this.active && overWidget && scrollY != 0.0) {
            float delta = (this.step > 0.0f ? this.step : (this.max - this.min) / 20.0f) * (float) Math.signum(scrollY);
            setValue(this.currentValue + delta);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.active || !this.visible) {
            return false;
        }
        if (event.key() == InputConstants.KEY_LEFT) {
            float delta = this.step > 0.0f ? this.step : (this.max - this.min) / 20.0f;
            setValue(this.currentValue - delta);
            return true;
        } else if (event.key() == InputConstants.KEY_RIGHT) {
            float delta = this.step > 0.0f ? this.step : (this.max - this.min) / 20.0f;
            setValue(this.currentValue + delta);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        Font font = Minecraft.getInstance().font;
        int x = getX();
        int y = getY();
        int w = this.width;
        int h = this.height;

        boolean compact = h < 14;
        int trackY = getTrackY();
        int thumbX = getThumbX();
        int thumbY = getThumbY();

        Component valText = formatCurrentValue();
        ScreenRectangle badgeRect = getBadgeRectangle(font, valText);

        if (!compact) {
            int headerY = y - 2;
            if (this.prefix != null && !this.prefix.getString().isEmpty()) {
                int maxLabelWidth = Math.max(0, badgeRect.left() - x - 2);
                Component label = GuiConstants.truncateCompact(font, this.prefix, maxLabelWidth);
                int curLabelColor = this.active ? LABEL_COLOR : LABEL_COLOR_DISABLED;
                graphics.text(font, label, x, headerY, curLabelColor, false);
            }

            int badgeBg = this.active ? BADGE_BG : 0xFF222222;
            int badgeBorder = this.active ? BADGE_BORDER : 0xFF141414;
            int badgeText = this.active ? BADGE_TEXT : LABEL_COLOR_DISABLED;

            graphics.fill(badgeRect.left(), badgeRect.top(), badgeRect.right(), badgeRect.bottom(), badgeBg);
            drawBorder(graphics, badgeRect.left(), badgeRect.top(), badgeRect.width(), badgeRect.height(), badgeBorder);
            graphics.text(font, valText, badgeRect.left() + 3, badgeRect.top() + 1, badgeText, false);
        }

        int trackFilledTop = this.active ? TRACK_FILLED_TOP : 0xFF3C3C3C;
        int trackFilledBottom = this.active ? TRACK_FILLED_BOTTOM : 0xFF303030;
        int trackEmptyTop = this.active ? TRACK_EMPTY_TOP : 0xFF242424;
        int trackEmptyBottom = this.active ? TRACK_EMPTY_BOTTOM : 0xFF1A1A1A;

        drawBorder(graphics, x, trackY, w, TRACK_HEIGHT, TRACK_BORDER);
        int progressSplit = Math.clamp(thumbX + THUMB_WIDTH / 2, x + 1, x + w - 1);

        if (progressSplit > x + 1) {
            graphics.fill(x + 1, trackY + 1, progressSplit, trackY + 2, trackFilledTop);
            graphics.fill(x + 1, trackY + 2, progressSplit, trackY + TRACK_HEIGHT - 1, trackFilledBottom);
        }
        if (progressSplit < x + w - 1) {
            graphics.fill(progressSplit, trackY + 1, x + w - 1, trackY + 2, trackEmptyTop);
            graphics.fill(progressSplit, trackY + 2, x + w - 1, trackY + TRACK_HEIGHT - 1, trackEmptyBottom);
        }

        int highlight;
        int body;
        int shadow;
        if (!this.active) {
            highlight = 0xFF585858;
            body = 0xFF404040;
            shadow = 0xFF282828;
        } else {
            boolean isMouseOverThumb = mouseX >= thumbX && mouseX < thumbX + THUMB_WIDTH
                    && mouseY >= thumbY && mouseY < thumbY + THUMB_HEIGHT;
            boolean hovered = isMouseOverThumb || this.isDragging || this.isFocused();
            highlight = hovered ? THUMB_HIGHLIGHT_HOVER : THUMB_HIGHLIGHT;
            body = hovered ? THUMB_BODY_HOVER : THUMB_BODY;
            shadow = hovered ? THUMB_SHADOW_HOVER : THUMB_SHADOW;
        }

        drawBorder(graphics, thumbX, thumbY, THUMB_WIDTH, THUMB_HEIGHT, THUMB_BORDER);
        graphics.fill(thumbX + 1, thumbY + 1, thumbX + THUMB_WIDTH - 1, thumbY + 2, highlight);
        graphics.fill(thumbX + 1, thumbY + 2, thumbX + 2, thumbY + THUMB_HEIGHT - 2, highlight);
        graphics.fill(thumbX + 2, thumbY + 2, thumbX + THUMB_WIDTH - 2, thumbY + THUMB_HEIGHT - 2, body);
        graphics.fill(thumbX + THUMB_WIDTH - 2, thumbY + 2, thumbX + THUMB_WIDTH - 1, thumbY + THUMB_HEIGHT - 2, shadow);
        graphics.fill(thumbX + 1, thumbY + THUMB_HEIGHT - 2, thumbX + THUMB_WIDTH - 1, thumbY + THUMB_HEIGHT - 1, shadow);

        Minecraft mc = Minecraft.getInstance();
        if (this.badgeTooltip != null && (isBadgeHovered(mouseX, mouseY, badgeRect) || this.isFocused())) {
            graphics.setTooltipForNextFrame(mc.font, this.badgeTooltip.toCharSequence(mc), mouseX, mouseY);
        }
    }

    private static void drawBorder(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {
        this.defaultButtonNarrationText(narration);
    }
}
