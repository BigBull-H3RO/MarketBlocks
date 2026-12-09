package de.bigbull.marketblocks.client.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.render.ShopBlockOutlineRenderer;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

/**
 * Registers custom Trade Stand and Market Crate block outlines on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class BlockOutlineHandler {

    @SubscribeEvent
    public static void onExtractBlockOutline(ExtractBlockOutlineRenderStateEvent event) {
        if (event.isInTranslucentPass()) {
            return;
        }

        Level level = event.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = event.getBlockPos();
        BlockState state = event.getBlockState();
        if (state.is(RegistriesInit.MARKETCRATE_BLOCK.get())
                || state.is(RegistriesInit.TRADE_STAND_BLOCK.get())
                || state.is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get())) {
            event.addCustomRenderer((renderState, bufferSource, poseStack, translucent, levelRenderState) -> {
                if (translucent) {
                    return true;
                }
                return ShopBlockOutlineRenderer.tryRenderOutline(
                        level,
                        pos,
                        state,
                        Minecraft.getInstance().gameRenderer.getMainCamera(),
                        poseStack,
                        bufferSource);
            });
        }
    }
}
