package de.bigbull.marketblocks.client;

import de.bigbull.marketblocks.client.render.ShopBlockOutlineRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Registers custom Trade Stand and Market Crate block outlines on Fabric.
 */
public final class FabricBlockOutlineHandler {

    private FabricBlockOutlineHandler() {
    }

    public static void init() {
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) -> {
            Level level = Minecraft.getInstance().level;
            if (level == null) {
                return true;
            }
            BlockPos pos = outlineRenderState.pos();
            BlockState state = level.getBlockState(pos);
            return !ShopBlockOutlineRenderer.tryRenderOutline(
                    level,
                    pos,
                    state,
                    outlineRenderState.highContrast(),
                    Minecraft.getInstance().gameRenderer.mainCamera(),
                    context.poseStack(),
                    context.submitNodeCollector());
        });
    }
}
