package de.bigbull.marketblocks.compat.jade;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.singleoffer.block.TradeStandTopBlock;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec2;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

public enum ShopBlockComponentProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final ResourceLocation SHOP_INFO = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID,
            "shop_info");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!Config.ENABLE_JADE_COMPAT.get()) {
            return;
        }
        SingleOfferShopBlockEntity shop = resolveShop(accessor);
        if (shop == null) {
            return;
        }

        if (shop.getGeneralSettings().isClosed()) {
            tooltip.add(Component.translatable("marketblocks.jade.status.closed").withStyle(ChatFormatting.RED));
        } else if (shop.isAdminShopEnabled()) {
            tooltip.add(Component.translatable("marketblocks.jade.status.admin_shop")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            String shopName = shop.getShopName();
            String ownerName = shop.getOwnerName();
            if (shopName != null && !shopName.isEmpty()) {
                tooltip.add(Component.translatable("marketblocks.jade.shop", shopName)
                        .withStyle(ChatFormatting.GREEN));
            }
            if (ownerName != null && !ownerName.isEmpty()) {
                tooltip.add(Component.translatable("marketblocks.jade.owner", ownerName)
                        .withStyle(ChatFormatting.GREEN));
            }
        }

        if (shop.hasOffer()) {
            ItemStack result = shop.getOfferResult();
            ItemStack p1 = shop.getOfferPayment1();
            ItemStack p2 = shop.getOfferPayment2();

            if (!result.isEmpty() && (!p1.isEmpty() || !p2.isEmpty())) {
                IElementHelper elements = IElementHelper.get();

                tooltip.add(Component.translatable("marketblocks.jade.selling").withStyle(ChatFormatting.YELLOW));
                tooltip.append(elements.item(result, 1f).translate(new Vec2(0, -4)));
                tooltip.append(Component.literal(" "));
                tooltip.append(result.getHoverName());

                tooltip.add(Component.translatable("marketblocks.jade.for").withStyle(ChatFormatting.YELLOW));

                boolean hasFirst = !p1.isEmpty();
                if (hasFirst) {
                    tooltip.append(elements.item(p1, 1f).translate(new Vec2(0, -4)));
                    tooltip.append(Component.literal(" "));
                }

                if (!p2.isEmpty()) {
                    if (hasFirst) {
                        tooltip.append(elements.text(Component.literal("+ ").withStyle(ChatFormatting.GRAY))
                                .translate(new Vec2(0, 1)));
                    }
                    tooltip.append(elements.item(p2, 1f).translate(new Vec2(0, -4)));
                    tooltip.append(Component.literal(" "));
                }
            }

            if (accessor.getServerData().contains("HasStock") && !accessor.getServerData().getBoolean("HasStock")) {
                tooltip.add(Component.translatable("marketblocks.jade.out_of_stock")
                        .withStyle(ChatFormatting.RED));
            }
            if (!shop.isAdminShopEnabled()
                    && accessor.getServerData().contains("OutputFull")
                    && accessor.getServerData().getBoolean("OutputFull")) {
                tooltip.add(Component.translatable("marketblocks.jade.output_full")
                        .withStyle(ChatFormatting.RED));
            }
        }
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!Config.ENABLE_JADE_COMPAT.get()) {
            return;
        }
        SingleOfferShopBlockEntity shop = resolveShop(accessor);
        if (shop == null || !shop.hasOffer()) {
            return;
        }
        if (shop.isAdminShopEnabled()) {
            shop.runEconomyUpkeepIfServer();
        }
        boolean hasStock = shop.isAdminShopEnabled()
                ? shop.hasAdminVirtualStock()
                : shop.getOfferManager().hasResultItemInInput(true);
        boolean outputFull = !shop.isAdminShopEnabled()
                && !shop.getInventoryManager().hasOutputSpace(shop.getOfferPayment1(), shop.getOfferPayment2());
        data.putBoolean("HasStock", hasStock);
        data.putBoolean("OutputFull", outputFull);
    }

    private static SingleOfferShopBlockEntity resolveShop(BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        if (be == null && accessor.getBlock() instanceof TradeStandTopBlock) {
            Level level = accessor.getLevel();
            if (level != null) {
                be = level.getBlockEntity(accessor.getPosition().below());
            }
        }
        return be instanceof SingleOfferShopBlockEntity shop ? shop : null;
    }

    @Override
    public ResourceLocation getUid() {
        return SHOP_INFO;
    }
}
