package de.bigbull.marketblocks.mixin.client;

import de.bigbull.marketblocks.feature.singleoffer.block.TradeStandBlock;
import de.bigbull.marketblocks.feature.singleoffer.block.TradeStandTopBlock;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirrors mining crack overlays between the two halves of a Trade Stand.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Shadow
    private ClientLevel level;

    @Shadow
    public abstract void destroyBlockProgress(int breakerId, BlockPos pos, int progress);

    @Unique
    private boolean marketblocks$isMirroring;

    @Unique
    private final Int2ObjectMap<BlockPos> marketblocks$mirroredByBreaker = new Int2ObjectOpenHashMap<>();

    @Inject(method = "destroyBlockProgress", at = @At("HEAD"))
    private void marketblocks$mirrorDestroyProgress(int breakerId, BlockPos pos, int progress, CallbackInfo ci) {
        if (marketblocks$isMirroring || this.level == null) {
            return;
        }

        marketblocks$isMirroring = true;
        try {
            int mirrorBreakerId = breakerId + TradeStandBlock.MIRROR_BREAKER_ID_OFFSET;

            if (progress < 0) {
                BlockPos mirroredPos = marketblocks$mirroredByBreaker.remove(breakerId);
                if (mirroredPos != null) {
                    this.destroyBlockProgress(mirrorBreakerId, mirroredPos, -1);
                }
                return;
            }

            BlockState state = this.level.getBlockState(pos);
            BlockPos targetPos = null;
            if (state.getBlock() instanceof TradeStandBlock) {
                targetPos = pos.above();
            } else if (state.getBlock() instanceof TradeStandTopBlock) {
                targetPos = pos.below();
            }

            BlockPos previous = marketblocks$mirroredByBreaker.get(breakerId);
            if (previous != null && !previous.equals(targetPos)) {
                this.destroyBlockProgress(mirrorBreakerId, previous, -1);
                marketblocks$mirroredByBreaker.remove(breakerId);
            }

            if (targetPos != null) {
                marketblocks$mirroredByBreaker.put(breakerId, targetPos);
                this.destroyBlockProgress(mirrorBreakerId, targetPos, progress);
            }
        } finally {
            marketblocks$isMirroring = false;
        }
    }
}
