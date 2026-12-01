package de.bigbull.marketblocks.feature.singleoffer.block;

import de.bigbull.marketblocks.platform.Services;

import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.log.ShopTransactionLogSavedData;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.feature.singleoffer.network.TransactionLogSyncPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for all shop blocks.
 * Contains shared logic for ownership, redstone signals and interactions.
 * Shape and render configuration are separated so that display offsets per
 * variant
 * can be maintained independently from collision/interaction shapes.
 */
public abstract class BaseShopBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public BaseShopBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false));
    }

    /**
     * Returns the configuration for this shop design.
     * Must be implemented by subclasses.
     */
    public abstract ShopBlockConfig getShopConfig();

    /**
     * Render configuration for offer/payment item and quantity text.
     */
    public ShopRenderConfig getRenderConfig(BlockState state) {
        return ShopRenderConfig.TRADE_STAND_DEFAULT;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShopConfig().getShape();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return getShopConfig().getShape();
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return getShopConfig().getShape();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(POWERED, false);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof SingleOfferShopBlockEntity shop && shop.isEmitRedstone()) {
            Direction side = direction.getOpposite();
            if (hasComparatorReadPath(level, pos, side)) {
                return shop.getAnalogSignal(side);
            }
        }

        if (state.getValue(POWERED)) {
            return 15;
        }
        return 0;
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return false;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return 0;
    }

    private static boolean hasComparatorReadPath(BlockGetter level, BlockPos sourcePos, Direction sourceToComparator) {
        if (sourceToComparator.getAxis().isVertical())
            return false;

        BlockPos neighborPos = sourcePos.relative(sourceToComparator);
        BlockState neighborState = level.getBlockState(neighborPos);

        if (isComparatorReadingFromBlock(neighborState, sourceToComparator))
            return true;
        if (!neighborState.isRedstoneConductor(level, neighborPos))
            return false;

        BlockPos comparatorPos = neighborPos.relative(sourceToComparator);
        return isComparatorReadingFromBlock(level.getBlockState(comparatorPos), sourceToComparator);
    }

    private static boolean isComparatorReadingFromBlock(BlockState state, Direction sourceToComparator) {
        return state.getBlock() instanceof ComparatorBlock &&
                state.getValue(ComparatorBlock.FACING) == sourceToComparator.getOpposite();
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SingleOfferShopBlockEntity shopEntity) {
            shopEntity.updateNeighborCache();
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, false), 3);
            level.updateNeighborsAt(pos, this);
        }
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide)
            return InteractionResult.SUCCESS;

        if (!(level.getBlockEntity(pos) instanceof SingleOfferShopBlockEntity shopEntity)) {
            return InteractionResult.FAIL;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            if ((!shopEntity.isAdminShopEnabled() && shopEntity.getOwnerId() == null) || shopEntity.hasOffer() || shopEntity.isOwner(player)) {
                shopEntity.updateShopDirectory();
                int initialFlags = shopEntity.createMenuFlags(serverPlayer).get(0);
                Services.PLATFORM.openMenu(serverPlayer,
                        new SimpleMenuProvider(
                                (id, inv, p) -> new SingleOfferShopMenu(id, inv, shopEntity),
                                shopEntity.getDisplayName()),
                        buf -> {
                            buf.writeBlockPos(pos);
                            buf.writeUtf(shopEntity.getShopId());
                            buf.writeVarInt(initialFlags);
                        });
                if (shopEntity.isOwner(serverPlayer) && serverPlayer.level() instanceof ServerLevel serverLevel) {
                    ShopTransactionLogSavedData logStorage = ShopTransactionLogSavedData.get(serverLevel);
                    NetworkHandler.sendToPlayer(serverPlayer, TransactionLogSyncPacket.fromEntries(
                            pos,
                            logStorage.getEntries(
                                    ShopTransactionLogSavedData.SINGLE_OFFER_SHOP_TYPE,
                                    serverLevel.dimension(),
                                    pos,
                                    ShopTransactionLogSavedData.DEFAULT_MAX_ENTRIES_PER_SHOP),
                            serverLevel.registryAccess()));
                }
            } else {
                serverPlayer.displayClientMessage(Component.translatable("message.marketblocks.trade_stand.no_offer"),
                        true);
                return InteractionResult.FAIL;
            }
        }

        return InteractionResult.CONSUME;
    }

    @Override
    protected @Nullable MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return null;
    }

    public static boolean canPlayerDestroy(Level level, BlockPos pos, Player player, boolean notifyPlayer) {
        BlockPos shopPos = pos;
        if (level.getBlockState(pos).is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get())) {
            shopPos = pos.below();
        }

        if (!(level.getBlockEntity(shopPos) instanceof SingleOfferShopBlockEntity shop)) {
            return true;
        }
        boolean isAdminShop = shop.isAdminShopEnabled();
        boolean hasAdminBypass = player.hasPermissions(2) && player.isCreative();

        // Admin Shop: require OP + Creative + Sneaking so admins don't accidentally
        // delete server shops
        if (isAdminShop) {
            if (!hasAdminBypass) {
                if (notifyPlayer && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.marketblocks.shop.admin_shop_protected"),
                            true);
                }
                return false;
            }
            if (!player.isShiftKeyDown()) {
                if (notifyPlayer && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.marketblocks.shop.admin_shop_break_hint"),
                            true);
                }
                return false;
            }
            if (notifyPlayer && player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.marketblocks.shop.admin_bypassed"), true);
            }
            return true;
        }

        if (shop.getOwnerId() == null) {
            return true;
        }

        boolean isOwner = shop.isPrimaryOwner(player);

        // Creative Mode Protection:
        // In Creative mode, blocks break instantly on left click. Require Sneak (Shift)
        // so owners don't accidentally one-shot their own shop, and admins don't accidentally delete foreign shops.
        if (player.isCreative()) {
            if (isOwner) {
                if (!player.isShiftKeyDown()) {
                    if (notifyPlayer && player instanceof ServerPlayer sp) {
                        sp.displayClientMessage(Component.translatable("message.marketblocks.shop.owner_creative_break_hint"), true);
                    }
                    return false;
                }
                return true;
            }

            // Foreign creative player: must have OP + Sneak
            if (!hasAdminBypass) {
                if (notifyPlayer && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.marketblocks.trade_stand.not_owner"), true);
                }
                return false;
            }

            if (!player.isShiftKeyDown()) {
                if (notifyPlayer && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.marketblocks.shop.admin_break_hint"), true);
                }
                return false;
            }

            if (notifyPlayer && player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.marketblocks.shop.admin_bypassed"), true);
            }
            return true;
        }

        // Survival / Adventure mode:
        // Owner can always break (mines normally)
        if (isOwner) {
            return true;
        }

        // Foreign survival player: cannot break
        if (notifyPlayer && player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("message.marketblocks.trade_stand.not_owner"), true);
        }
        return false;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !canPlayerDestroy(level, pos, player, false)) {
            return state;
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof SingleOfferShopBlockEntity shopEntity) {
                shopEntity.dropContents(level, pos);
                shopEntity.unlockAdjacentChests();
                if (level instanceof ServerLevel serverLevel) {
                    ShopDirectorySavedData data = ShopDirectorySavedData.get(serverLevel);
                    GlobalPos globalPos = GlobalPos.of(serverLevel.dimension(), pos);
                    data.unregisterShop(globalPos);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SingleOfferShopBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return createTickerHelper(type, RegistriesInit.SINGLE_OFFER_SHOP_BLOCK_ENTITY.get(),
                (lvl, pos, st, be) -> SingleOfferShopBlockEntity.tick(lvl, pos, st, be));
    }
}
