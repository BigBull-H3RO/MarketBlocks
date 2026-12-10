package de.bigbull.marketblocks.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.SideMode;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

/**
 * Button cycling a block face between Disabled, Input, and Output I/O modes.
 */
public class SideModeButton extends Button {
    private static final Identifier BUTTON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/button");
    private static final Identifier HIGHLIGHTED = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/button_highlighted");
    private static final Identifier SELECTED = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/button_selected");
    public static final Identifier INPUT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/input_icon");
    public static final Identifier OUTPUT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/output_icon");
    public static final Identifier DISABLED_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/disabled_icon");
    private static final long PRESS_HIGHLIGHT_MS = 160L;

    private final Component sideName;
    private SideMode mode;
    private final Consumer<SideMode> callback;
    private long pressHighlightUntilMs;
    private boolean isPressing;

    public SideModeButton(int x, int y, int width, int height, Component sideName, SideMode initialMode,
            Consumer<SideMode> callback) {
        super(x, y, width, height, Component.empty(), b -> {
        }, DEFAULT_NARRATION);
        this.sideName = sideName;
        this.mode = initialMode != null ? initialMode : SideMode.DISABLED;
        this.callback = callback;
        updateTooltip();
    }

    public void updateTooltip() {
        if (!this.active || sideName == null || sideName.getString().isEmpty()) {
            setTooltip(null);
            setMessage(Component.empty());
            return;
        }
        Component label = Component.empty().append(sideName).append(": ").append(mode.getDisplayName());
        setMessage(label);
        setTooltip(Tooltip.create(label));
    }

    private void cycleMode() {
        this.mode = this.mode.next();
        this.pressHighlightUntilMs = Util.getMillis() + PRESS_HIGHLIGHT_MS;
        updateTooltip();
        if (this.callback != null) {
            this.callback.accept(this.mode);
        }
    }

    @Override
    public void onPress(InputWithModifiers input) {
        if (!this.active || !this.visible) {
            return;
        }
        cycleMode();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (!this.active || !this.visible) {
            return false;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isMouseOver(event.x(), event.y())) {
            this.isPressing = true;
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.isPressing && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.isPressing = false;
            if (this.active && this.visible && this.isMouseOver(event.x(), event.y())) {
                cycleMode();
            }
        }
        return false;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        boolean highlightActive = this.isPressing || Util.getMillis() < this.pressHighlightUntilMs;
        Identifier background;
        if (!this.active) {
            background = BUTTON;
        } else if (highlightActive) {
            background = SELECTED;
        } else if (isMouseOver(mouseX, mouseY) || isFocused()) {
            background = HIGHLIGHTED;
        } else {
            background = BUTTON;
        }

        graphics.blitSprite(GuiPipeline.TEXTURED, background, getX(), getY(), getWidth(), getHeight());

        Identifier icon = switch (mode) {
            case DISABLED -> DISABLED_ICON;
            case INPUT -> INPUT_ICON;
            case OUTPUT -> OUTPUT_ICON;
        };

        int iconX = getX() + (getWidth() - 16) / 2;
        int iconY = getY() + (getHeight() - 16) / 2;
        int iconColor = this.active ? -1 : 0xB28C8C8C;
        graphics.blitSprite(GuiPipeline.TEXTURED, icon, iconX, iconY, 16, 16, iconColor);
    }
}
