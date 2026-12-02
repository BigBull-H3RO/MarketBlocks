package de.bigbull.marketblocks.client.mixin;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import de.bigbull.marketblocks.feature.singleoffer.block.TradeStandBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Normalizes client-side breaking against Trade Stand multiblocks and guards shop protection.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Shadow @Final private Minecraft minecraft;

    @Unique
    private long marketblocks$lastDesyncLogTick = Long.MIN_VALUE;

    @Unique
    private BlockPos marketblocks$pendingDestroyPos;

    @Unique
    private boolean marketblocks$pendingDestroyIsBase;

    @Unique
    private boolean marketblocks$pendingDestroyIsTop;

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void marketblocks$interceptDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        marketblocks$pendingDestroyPos = null;
        marketblocks$pendingDestroyIsBase = false;
        marketblocks$pendingDestroyIsTop = false;

        if (minecraft.level == null || minecraft.player == null) {
            return;
        }

        BlockState state = minecraft.level.getBlockState(pos);
        boolean isBase = state.is(RegistriesInit.TRADE_STAND_BLOCK.get()) || state.is(RegistriesInit.MARKETCRATE_BLOCK.get());
        boolean isTop = state.is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get());

        if (!isBase && !isTop) {
            return;
        }

        if (!BaseShopBlock.canPlayerDestroy(minecraft.level, pos, minecraft.player, false)) {
            cir.setReturnValue(false);
            return;
        }

        marketblocks$pendingDestroyPos = pos;
        marketblocks$pendingDestroyIsBase = state.is(RegistriesInit.TRADE_STAND_BLOCK.get());
        marketblocks$pendingDestroyIsTop = isTop;
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void marketblocks$completeDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockPos trackedPos = marketblocks$pendingDestroyPos;
        boolean isTradeStandBase = marketblocks$pendingDestroyIsBase;
        boolean isTop = marketblocks$pendingDestroyIsTop;
        marketblocks$pendingDestroyPos = null;
        marketblocks$pendingDestroyIsBase = false;
        marketblocks$pendingDestroyIsTop = false;

        if (!cir.getReturnValue() || trackedPos == null || minecraft.level == null || minecraft.player == null) {
            return;
        }

        // Remove the companion block only after vanilla confirms the block was actually broken.
        int playerId = minecraft.player.getId();
        int mirrorId = playerId + TradeStandBlock.MIRROR_BREAKER_ID_OFFSET;
        if (isTradeStandBase) {
            BlockPos topPos = trackedPos.above();
            if (minecraft.level.getBlockState(topPos).is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get())) {
                minecraft.level.setBlock(topPos, Blocks.AIR.defaultBlockState(), 11);
            }
            if (minecraft.levelRenderer != null) {
                minecraft.levelRenderer.destroyBlockProgress(playerId, trackedPos, -1);
                minecraft.levelRenderer.destroyBlockProgress(mirrorId, topPos, -1);
            }
        } else if (isTop) {
            BlockPos basePos = trackedPos.below();
            if (minecraft.level.getBlockState(basePos).is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
                minecraft.level.setBlock(basePos, Blocks.AIR.defaultBlockState(), 11);
            }
            if (minecraft.levelRenderer != null) {
                minecraft.levelRenderer.destroyBlockProgress(playerId, basePos, -1);
                minecraft.levelRenderer.destroyBlockProgress(mirrorId, trackedPos, -1);
            }
        }
    }

    @ModifyVariable(method = "startDestroyBlock", at = @At("HEAD"), argsOnly = true)
    private BlockPos marketblocks$normalizeStartTarget(BlockPos pos) {
        return marketblocks$toCanonicalDestroyPos(pos);
    }

    @ModifyVariable(method = "continueDestroyBlock", at = @At("HEAD"), argsOnly = true)
    private BlockPos marketblocks$normalizeContinueTarget(BlockPos pos) {
        return marketblocks$toCanonicalDestroyPos(pos);
    }

    @Unique
    private BlockPos marketblocks$toCanonicalDestroyPos(BlockPos pos) {
        if (minecraft.level == null || pos == null) {
            return pos;
        }

        BlockState state = minecraft.level.getBlockState(pos);
        if (!state.is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get())) {
            return pos;
        }

        BlockPos basePos = pos.below();
        if (minecraft.level.getBlockState(basePos).is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
            return basePos;
        }

        long gameTime = minecraft.level.getGameTime();
        if (gameTime - marketblocks$lastDesyncLogTick >= 20L) {
            marketblocks$lastDesyncLogTick = gameTime;
            Constants.LOG.debug("Mining target fallback: top block at {} has no valid base block at {}", pos, basePos);
        }

        return pos;
    }
}
