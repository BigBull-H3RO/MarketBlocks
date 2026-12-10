package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.function.BooleanSupplier;

/**
 * Button widget combining custom background sprites with a centered icon overlay.
 */
public class IconButton extends Button {
    private final WidgetSprites sprites;
    private final Identifier icon;
    private final Identifier activeIcon;
    private Identifier disabledIcon;
    private final BooleanSupplier selectedSupplier;
    private Component tooltipMessage;
    private boolean mouseTooltip = false;
    private boolean flipBackgroundHorizontal = false;
    private boolean allowClickWhenSelected = false;

    private int customBgWidth = -1;
    private int customBgHeight = -1;
    private int customBgOffsetX = 0;
    private int customBgOffsetY = 0;
    private int customSelectedBgOffsetX = 0;

    private int iconOffsetX = 0;
    private int iconOffsetY = 0;
    private int selectedIconOffsetX = 0;
    private int selectedIconOffsetY = 0;

    public IconButton(int x, int y, int width, int height, WidgetSprites sprites, Identifier icon,
            Button.OnPress onPress, Component tooltip, BooleanSupplier selectedSupplier) {
        this(x, y, width, height, sprites, icon, null, onPress, tooltip, selectedSupplier);
    }

    public IconButton(int x, int y, int width, int height, WidgetSprites sprites, Identifier icon,
            Identifier activeIcon,
            Button.OnPress onPress, Component tooltip, BooleanSupplier selectedSupplier) {
        this(x, y, width, height, sprites, icon, activeIcon, null, onPress, tooltip, selectedSupplier);
    }

    public IconButton(int x, int y, int width, int height, WidgetSprites sprites, Identifier icon,
            Identifier activeIcon, Identifier disabledIcon,
            Button.OnPress onPress, Component tooltip, BooleanSupplier selectedSupplier) {
        super(x, y, width, height, Component.empty(), onPress, DEFAULT_NARRATION);
        this.sprites = sprites;
        this.icon = icon;
        this.activeIcon = activeIcon;
        this.disabledIcon = disabledIcon;
        this.selectedSupplier = selectedSupplier;
        this.tooltipMessage = tooltip;
        if (tooltip != null) {
            this.setTooltip(Tooltip.create(tooltip));
        }
    }

    public IconButton withDisabledIcon(Identifier disabledIcon) {
        this.disabledIcon = disabledIcon;
        return this;
    }

    public Component getTooltipMessage() {
        return tooltipMessage;
    }

    public IconButton withMouseTooltip() {
        this.mouseTooltip = true;
        super.setTooltip(null);
        return this;
    }

    public boolean isMouseTooltip() {
        return this.mouseTooltip;
    }

    public boolean isHovered(double mouseX, double mouseY) {
        return isHoveredBounds(mouseX, mouseY);
    }

    public boolean isHoveredBounds(double mouseX, double mouseY) {
        return this.visible && mouseX >= getX() && mouseX < getX() + getWidth()
                && mouseY >= getY() && mouseY < getY() + getHeight();
    }

    public void setTooltipMessage(@Nullable Component tooltipMessage) {
        this.tooltipMessage = tooltipMessage;
        if (!this.mouseTooltip) {
            super.setTooltip(tooltipMessage != null ? Tooltip.create(tooltipMessage) : null);
        }
    }

    @Override
    public void setTooltip(@Nullable Tooltip tooltip) {
        if (this.mouseTooltip) {
            super.setTooltip(null);
        } else {
            super.setTooltip(tooltip);
        }
    }
    public IconButton allowClickWhenSelected() {
        this.allowClickWhenSelected = true;
        return this;
    }

    public IconButton withCustomBackground(int width, int height, int unselectedOffsetX, int unselectedOffsetY,
            int selectedOffsetX) {
        this.customBgWidth = width;
        this.customBgHeight = height;
        this.customBgOffsetX = unselectedOffsetX;
        this.customBgOffsetY = unselectedOffsetY;
        this.customSelectedBgOffsetX = selectedOffsetX;
        return this;
    }

    public IconButton withSelectedIconOffset(int x, int y) {
        this.selectedIconOffsetX = x;
        this.selectedIconOffsetY = y;
        return this;
    }

    public IconButton withIconOffset(int x, int y) {
        this.iconOffsetX = x;
        this.iconOffsetY = y;
        return this;
    }

    public boolean isSelected() {
        return selectedSupplier != null && selectedSupplier.getAsBoolean();
    }

    @Override
    public void playDownSound(SoundManager handler) {
        if ((isSelected() && !allowClickWhenSelected) || !this.active) {
            return;
        }
        super.playDownSound(handler);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean isDoubleClick) {
        if ((isSelected() && !allowClickWhenSelected) || !this.active) {
            return;
        }
        super.onClick(event, isDoubleClick);
    }

    @Override
    public void onPress(InputWithModifiers input) {
        if ((isSelected() && !allowClickWhenSelected) || !this.active) {
            return;
        }
        super.onPress(input);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        boolean selected = isSelected();
        Identifier background;
        if (!this.active) {
            background = sprites.get(false, false);
        } else if (selected) {
            background = sprites.get(false, true);
        } else if (isHovered() || isFocused()) {
            background = sprites.get(true, true);
        } else {
            background = sprites.get(true, false);
        }

        int renderWidth = customBgWidth > 0 ? customBgWidth : getWidth();
        int renderHeight = customBgHeight > 0 ? customBgHeight : getHeight();
        int offX = selected ? customSelectedBgOffsetX : customBgOffsetX;
        int offY = customBgOffsetY;

        if (this.flipBackgroundHorizontal) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(getX() + getWidth() / 2.0F, 0);
            graphics.pose().scale(-1.0F, 1.0F);
            graphics.pose().translate(-(getX() + getWidth() / 2.0F), 0);

            graphics.blitSprite(GuiPipeline.TEXTURED, background, getX() + offX, getY() + offY, renderWidth, renderHeight);

            graphics.pose().popMatrix();
        } else {
            graphics.blitSprite(GuiPipeline.TEXTURED, background, getX() + offX, getY() + offY, renderWidth, renderHeight);
        }

        Identifier iconToRender;
        boolean tintIcon = false;
        if (!this.active) {
            if (this.disabledIcon != null) {
                iconToRender = this.disabledIcon;
            } else {
                iconToRender = this.icon;
                tintIcon = true;
            }
        } else if (selected && activeIcon != null) {
            iconToRender = activeIcon;
        } else {
            iconToRender = icon;
        }
        int iconSize = Math.min(18, Math.min(getWidth(), getHeight()));
        int currentIconOffsetX = selected ? selectedIconOffsetX : iconOffsetX;
        int currentIconOffsetY = selected ? selectedIconOffsetY : iconOffsetY;
        int iconX = getX() + (getWidth() - iconSize) / 2 + currentIconOffsetX;
        int iconY = getY() + (getHeight() - iconSize) / 2 + currentIconOffsetY;

        int iconColor = tintIcon ? 0xB28C8C8C : -1;
        graphics.blit(GuiPipeline.TEXTURED, iconToRender, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, iconColor);

        if (this.mouseTooltip && this.tooltipMessage != null && isHovered(mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(Minecraft.getInstance().font, this.tooltipMessage, mouseX, mouseY);
        }
    }
}
