package de.bigbull.marketblocks.client;

import de.bigbull.marketblocks.client.render.ShopBlockOutlineRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.world.level.Level;

/**
 * Registers custom Trade Stand and Market Crate block outlines on Fabric.
 */
public final class FabricBlockOutlineHandler {

    private FabricBlockOutlineHandler() {
    }

    public static void init() {
        WorldRenderEvents.BLOCK_OUTLINE.register((worldRenderContext, outlineContext) -> {
            Level level = worldRenderContext.world();
            if (level == null) {
                return true;
            }
            return !ShopBlockOutlineRenderer.tryRenderOutline(
                    level,
                    outlineContext.blockPos(),
                    outlineContext.blockState(),
                    worldRenderContext.camera(),
                    worldRenderContext.matrixStack(),
                    worldRenderContext.consumers());
        });
    }
}
