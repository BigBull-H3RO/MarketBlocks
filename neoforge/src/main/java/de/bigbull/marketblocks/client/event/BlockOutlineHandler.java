package de.bigbull.marketblocks.client.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.render.ShopBlockOutlineRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/**
 * Registers custom Trade Stand and Market Crate block outlines on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class BlockOutlineHandler {

    @SubscribeEvent
    public static void onBlockHighlight(RenderHighlightEvent.Block event) {
        if (event.isForTranslucentBlocks()) {
            return;
        }

        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        BlockPos pos = event.getTarget().getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (ShopBlockOutlineRenderer.tryRenderOutline(
                level, pos, state, event.getCamera(), event.getPoseStack(), event.getMultiBufferSource())) {
            event.setCanceled(true);
        }
    }
}
