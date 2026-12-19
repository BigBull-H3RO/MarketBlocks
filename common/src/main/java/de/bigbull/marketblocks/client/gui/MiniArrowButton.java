package de.bigbull.marketblocks.client.gui;

import de.bigbull.marketblocks.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/**
 * Dual up/down arrow stepper widget using vanilla button sprites.
 */
public class MiniArrowButton extends AbstractWidget {
    private static final WidgetSprites BUTTON_SPRITES = new WidgetSprites(
            ResourceLocation.withDefaultNamespace("widget/button"),
            ResourceLocation.withDefaultNamespace("widget/button_disabled"),
            ResourceLocation.withDefaultNamespace("widget/button_highlighted"));
    private static final ResourceLocation ARROW_UP_ICON = ResourceLocation.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/mini_arrow_up.png");
    private static final ResourceLocation ARROW_DOWN_ICON = ResourceLocation.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/mini_arrow_down.png");
    private static final ResourceLocation ARROW_UP_DISABLED_ICON = ResourceLocation.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/mini_arrow_up_disabled.png");
    private static final ResourceLocation ARROW_DOWN_DISABLED_ICON = ResourceLocation.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/mini_arrow_down_disabled.png");
    private static final int ARROW_WIDTH = 6;
    private static final int ARROW_HEIGHT = 4;

    private final Runnable onUp;
    private final Runnable onDown;

    public MiniArrowButton(int x, int y, int width, int height, Runnable onUp, Runnable onDown) {
        super(x, y, width, height, Component.empty());
        this.onUp = onUp;
        this.onDown = onDown;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.active && this.visible && this.isValidClickButton(button) && this.isMouseOver(mouseX, mouseY)) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            if (mouseY < getY() + (getHeight() / 2.0)) {
                if (this.onUp != null) {
                    this.onUp.run();
                }
            } else if (this.onDown != null) {
                this.onDown.run();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.active || !this.visible) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_UP) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            if (this.onUp != null) {
                this.onUp.run();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            if (this.onDown != null) {
                this.onDown.run();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();

        boolean mouseInWidget = this.isHovered();
        double midY = y + (h / 2.0);
        boolean upHovered = this.active && (this.isFocused() || (mouseInWidget && mouseY < midY));
        boolean downHovered = this.active && (this.isFocused() || (mouseInWidget && mouseY >= midY));

        // Overlap both halves by 1px so their borders share a single seam.
        int btnH = (h + 1) / 2;
        int btn2Y = y + h - btnH;

        ResourceLocation upSprite = BUTTON_SPRITES.get(this.active, upHovered);
        ResourceLocation downSprite = BUTTON_SPRITES.get(this.active, downHovered);

        if (downHovered) {
            graphics.blitSprite(RenderType::guiTextured, upSprite, x, y, w, btnH);
            graphics.blitSprite(RenderType::guiTextured, downSprite, x, btn2Y, w, btnH);
        } else {
            graphics.blitSprite(RenderType::guiTextured, downSprite, x, btn2Y, w, btnH);
            graphics.blitSprite(RenderType::guiTextured, upSprite, x, y, w, btnH);
        }

        int cx = x + (w / 2);
        int cy1 = y + (btnH - 2) / 2;
        int cy2 = btn2Y + (btnH + 1) / 2;
        graphics.blit(RenderType::guiTextured, this.active ? ARROW_UP_ICON : ARROW_UP_DISABLED_ICON,
                cx - 3, cy1 - 1, 0.0f, 0.0f, ARROW_WIDTH, ARROW_HEIGHT, 1, 1, 1, 1);
        graphics.blit(RenderType::guiTextured, this.active ? ARROW_DOWN_ICON : ARROW_DOWN_DISABLED_ICON,
                cx - 3, cy2 - 1, 0.0f, 0.0f, ARROW_WIDTH, ARROW_HEIGHT, 1, 1, 1, 1);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, createNarrationMessage());
    }
}
