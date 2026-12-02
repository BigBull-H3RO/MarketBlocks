package de.bigbull.marketblocks.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.SideMode;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/**
 * Button cycling a block face between Disabled, Input, and Output I/O modes.
 */
public class SideModeButton extends Button {
    private static final ResourceLocation BUTTON = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/button");
    private static final ResourceLocation HIGHLIGHTED = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/button_highlighted");
    private static final ResourceLocation SELECTED = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/button_selected");
    public static final ResourceLocation INPUT_ICON = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/input_icon");
    public static final ResourceLocation OUTPUT_ICON = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
            "sidemode/output_icon");
    public static final ResourceLocation DISABLED_ICON = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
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
    public void onPress() {
        if (!this.active || !this.visible) {
            return;
        }
        cycleMode();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.active || !this.visible) {
            return false;
        }
        if (button == 0 && this.isMouseOver(mouseX, mouseY)) {
            this.isPressing = true;
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.isPressing && button == 0) {
            this.isPressing = false;
            if (this.active && this.visible && this.isMouseOver(mouseX, mouseY)) {
                cycleMode();
            }
            return true;
        }
        return false;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean highlightActive = this.isPressing || Util.getMillis() < this.pressHighlightUntilMs;
        ResourceLocation background;
        if (!this.active) {
            background = BUTTON;
        } else if (highlightActive) {
            background = SELECTED;
        } else if (isMouseOver(mouseX, mouseY) || isFocused()) {
            background = HIGHLIGHTED;
        } else {
            background = BUTTON;
        }

        graphics.blitSprite(background, getX(), getY(), getWidth(), getHeight());

        ResourceLocation icon = switch (mode) {
            case DISABLED -> DISABLED_ICON;
            case INPUT -> INPUT_ICON;
            case OUTPUT -> OUTPUT_ICON;
        };

        int iconX = getX() + (getWidth() - 16) / 2;
        int iconY = getY() + (getHeight() - 16) / 2;

        if (!this.active) {
            RenderSystem.enableBlend();
            graphics.setColor(0.55F, 0.55F, 0.55F, 0.7F);
        }

        graphics.blitSprite(icon, iconX, iconY, 16, 16);

        if (!this.active) {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
