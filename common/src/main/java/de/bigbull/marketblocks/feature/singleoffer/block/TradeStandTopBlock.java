package de.bigbull.marketblocks.feature.singleoffer.block;

import com.mojang.serialization.MapCodec;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.redstone.Orientation;
import org.jetbrains.annotations.Nullable;

/**
 * An invisible secondary block placed on top of a {@link TradeStandBlock} when
 * its showcase is enabled.
 * Used to expand the physical hit-box and delegate interactions (breaking,
 * opening the UI) back to the base block.
 */
public class TradeStandTopBlock extends Block {
    public static final MapCodec<TradeStandTopBlock> CODEC = simpleCodec(TradeStandTopBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 9, 15);

    public TradeStandTopBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public float getExplosionResistance() {
        return SingleOfferConfig.SHOP_BLAST_RESISTANCE.get().floatValue();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(RegistriesInit.TRADE_STAND_BLOCK.get());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !state.canSurvive(level, pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
            boolean isMoving) {
        super.neighborChanged(state, level, pos, block, orientation, isMoving);
        if (!level.isClientSide() && !state.canSurvive(level, pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult) {
        BlockPos basePos = pos.below();
        BlockState baseState = level.getBlockState(basePos);

        if (!baseState.is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        // Hitting the top block (the glass showcase) with an axe knocks it down (no shift needed)
        if (stack.getItem() instanceof AxeItem) {
            if (TradeStandBlock.canPlayerModifyShowcase(level, basePos, player)) {
                InteractionResult res = TradeStandBlock.tryDisableShowcase(level, basePos, baseState, player);
                if (res.consumesAction()) {
                    return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
                }
            }
            // If the player cannot modify the showcase, let them open the shop menu normally with their axe
        }

        BlockHitResult redirectedHit = new BlockHitResult(hitResult.getLocation(), hitResult.getDirection(), basePos,
                hitResult.isInside());
        return baseState.useItemOn(stack, level, player, hand, redirectedHit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        BlockPos basePos = pos.below();
        BlockState baseState = level.getBlockState(basePos);

        if (!baseState.is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
            return InteractionResult.PASS;
        }

        BlockHitResult redirectedHit = new BlockHitResult(hitResult.getLocation(), hitResult.getDirection(), basePos,
                hitResult.isInside());
        return baseState.useWithoutItem(level, player, redirectedHit);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        BlockPos basePos = pos.below();
        BlockState baseState = level.getBlockState(basePos);

        if (baseState.is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
            return TradeStandBlock.createCloneStack(baseState);
        }

        return ItemStack.EMPTY;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos basePos = pos.below();
        BlockState baseState = level.getBlockState(basePos);

        if (baseState.is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
            if (!BaseShopBlock.canPlayerDestroy(level, basePos, player, true)) {
                return state;
            }
            baseState.getBlock().playerWillDestroy(level, basePos, baseState, player);

            level.levelEvent(player, 2001, basePos, Block.getId(baseState));

            if (!level.isClientSide()) {
                if (player.isCreative()) {
                    level.setBlock(basePos, Blocks.AIR.defaultBlockState(), 35);
                } else {
                    BlockEntity blockEntity = level.getBlockEntity(basePos);
                    baseState.getBlock().playerDestroy(level, player, basePos, baseState, blockEntity,
                            player.getMainHandItem());
                    level.setBlock(basePos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

}
