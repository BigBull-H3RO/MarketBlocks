package de.bigbull.marketblocks.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.singleoffer.settings.ShopCategory;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Maintains a global registry of placed single-offer shops across all dimensions.
 */
public class ShopDirectorySavedData extends SavedData {
    public static final String DATA_NAME = "marketblocks_shop_directory";
    private static final Random RANDOM = new Random();

    private final Map<GlobalPos, ShopEntry> shopsByPos = new LinkedHashMap<>();

    public record ShopEntry(
            GlobalPos pos,
            UUID ownerUUID,
            String ownerName,
            String shopName,
            String shopId,
            boolean isClosed,
            ShopCategory shopCategory,
            ItemStack payment1,
            ItemStack payment2,
            ItemStack result,
            int totalSales,
            boolean isAdminShop,
            boolean isOutOfStock,
            boolean isOutputFull) {
    }

    public static final Codec<ShopEntry> SHOP_ENTRY_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("Pos").forGetter(ShopEntry::pos),
            UUIDUtil.CODEC.optionalFieldOf("OwnerUUID").forGetter(e -> Optional.ofNullable(e.ownerUUID())),
            Codec.STRING.optionalFieldOf("OwnerName", "").forGetter(ShopEntry::ownerName),
            Codec.STRING.optionalFieldOf("ShopName", "").forGetter(ShopEntry::shopName),
            Codec.STRING.optionalFieldOf("ShopId", "").forGetter(ShopEntry::shopId),
            Codec.BOOL.optionalFieldOf("IsClosed", false).forGetter(ShopEntry::isClosed),
            ShopCategory.CODEC.optionalFieldOf("ShopCategory", ShopCategory.GENERAL).forGetter(ShopEntry::shopCategory),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("Payment1", ItemStack.EMPTY).forGetter(ShopEntry::payment1),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("Payment2", ItemStack.EMPTY).forGetter(ShopEntry::payment2),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("Result", ItemStack.EMPTY).forGetter(ShopEntry::result),
            Codec.INT.optionalFieldOf("TotalSales", 0).forGetter(ShopEntry::totalSales),
            Codec.BOOL.optionalFieldOf("IsAdminShop", false).forGetter(ShopEntry::isAdminShop),
            Codec.BOOL.optionalFieldOf("IsOutOfStock", false).forGetter(ShopEntry::isOutOfStock),
            Codec.BOOL.optionalFieldOf("IsOutputFull", false).forGetter(ShopEntry::isOutputFull)
    ).apply(instance, (pos, ownerUuid, ownerName, shopName, shopId, isClosed, category, p1, p2, res, sales, admin, outOfStock, outputFull) ->
            new ShopEntry(pos, ownerUuid.orElse(null), ownerName, shopName, shopId, isClosed, category, p1, p2, res, sales, admin, outOfStock, outputFull)
    ));

    public static final Codec<ShopDirectorySavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SHOP_ENTRY_CODEC.listOf().optionalFieldOf("Shops", List.of())
                    .forGetter(data -> new ArrayList<>(data.shopsByPos.values()))
    ).apply(instance, list -> {
        ShopDirectorySavedData data = new ShopDirectorySavedData();
        for (ShopEntry entry : list) {
            data.shopsByPos.put(entry.pos(), entry);
        }
        return data;
    }));

    public static final SavedDataType<ShopDirectorySavedData> TYPE = new SavedDataType<>(
            DATA_NAME,
            ShopDirectorySavedData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    public ShopDirectorySavedData() {
    }

    public static ShopDirectorySavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<ShopEntry> getShops() {
        return List.copyOf(shopsByPos.values());
    }

    public ShopEntry getShopById(String shopId) {
        if (shopId == null) {
            return null;
        }
        for (ShopEntry s : shopsByPos.values()) {
            if (shopId.equals(s.shopId())) {
                return s;
            }
        }
        return null;
    }

    private String generateUniqueShopId() {
        Set<String> usedIds = new HashSet<>(shopsByPos.size());
        for (ShopEntry entry : shopsByPos.values()) {
            if (entry.shopId() != null) {
                usedIds.add(entry.shopId());
            }
        }

        for (int attempt = 0; attempt < 256; attempt++) {
            String candidate = String.format("%04X", RANDOM.nextInt(0x10000));
            if (!usedIds.contains(candidate)) {
                return candidate;
            }
        }
        for (int num = 0; num < 0x10000; num++) {
            String candidate = String.format("%04X", num);
            if (!usedIds.contains(candidate)) {
                return candidate;
            }
        }
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    public String registerOrUpdateShop(
            GlobalPos pos,
            UUID ownerUUID,
            String ownerName,
            String shopName,
            boolean isClosed,
            ShopCategory shopCategory,
            ItemStack payment1,
            ItemStack payment2,
            ItemStack result,
            int totalSales,
            boolean isAdminShop,
            boolean isOutOfStock,
            boolean isOutputFull,
            String preferredShopId) {
        ShopEntry existing = shopsByPos.get(pos);
        String shopId;
        if (existing != null && existing.shopId() != null && !existing.shopId().isEmpty()) {
            shopId = existing.shopId();
        } else if (preferredShopId != null && !preferredShopId.isEmpty() && isShopIdAvailable(pos, preferredShopId)) {
            shopId = preferredShopId;
        } else {
            shopId = generateUniqueShopId();
        }

        shopsByPos.put(pos, new ShopEntry(
                pos,
                ownerUUID,
                ownerName,
                shopName,
                shopId,
                isClosed,
                shopCategory,
                copyStack(payment1),
                copyStack(payment2),
                copyStack(result),
                totalSales,
                isAdminShop,
                isOutOfStock,
                isOutputFull));
        setDirty();
        return shopId;
    }

    private static ItemStack copyStack(ItemStack stack) {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    private boolean isShopIdAvailable(GlobalPos pos, String id) {
        ShopEntry match = getShopById(id);
        return match == null || match.pos().equals(pos);
    }

    public void unregisterShop(GlobalPos pos) {
        if (shopsByPos.remove(pos) != null) {
            setDirty();
        }
    }

    public static String formatShopName(String customName, String shopId) {
        if (customName == null || customName.isBlank()) {
            return Component.translatable("gui.marketblocks.shop.default_name", shopId).getString();
        } else if (Config.SHOW_SHOP_ID_WITH_NAME.get()) {
            return Component.translatable("gui.marketblocks.shop.named_format", customName, shopId).getString();
        }
        return customName;
    }

}
