package de.bigbull.marketblocks.feature.singleoffer.menu;

import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Base container menu for single-offer shops with shared player inventory slot layout.
 */
public abstract class AbstractSingleOfferShopMenu extends AbstractContainerMenu {
    public static final int PLAYER_INV_Y_START = 84;
    protected static final int PLAYER_INV_SLOTS = 27;
    protected static final int HOTBAR_SLOTS = 9;

    protected AbstractSingleOfferShopMenu(@Nullable MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    protected static @Nullable SingleOfferShopBlockEntity readBlockEntity(Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        BlockEntity be = playerInventory.player.level().getBlockEntity(pos);

        if (be instanceof SingleOfferShopBlockEntity shopEntity) {
            return shopEntity;
        }

        return null;
    }

    protected abstract void addPlayerInventory(Inventory playerInventory, int startY);

    protected final void initSlots(Inventory playerInventory) {
        addCustomSlots(playerInventory);
        if (showPlayerInventory()) {
            addPlayerInventory(playerInventory, PLAYER_INV_Y_START);
        }
    }

    protected boolean showPlayerInventory() {
        return true;
    }

    protected abstract void addCustomSlots(Inventory playerInventory);
}
