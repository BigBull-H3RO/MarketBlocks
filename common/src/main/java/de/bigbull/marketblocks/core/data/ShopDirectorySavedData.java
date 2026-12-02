package de.bigbull.marketblocks.core.data;

import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.singleoffer.settings.ShopCategory;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Maintains a global registry of placed single-offer shops across all dimensions.
 */
public class ShopDirectorySavedData extends SavedData {
    private static final String DATA_NAME = "marketblocks_shop_directory";
    private static final SavedData.Factory<ShopDirectorySavedData> FACTORY =
            new SavedData.Factory<>(ShopDirectorySavedData::new, ShopDirectorySavedData::load, null);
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

    public static ShopDirectorySavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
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

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ShopEntry entry : shopsByPos.values()) {
            CompoundTag shopTag = new CompoundTag();
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, entry.pos()).result().ifPresent(nbt -> shopTag.put("Pos", nbt));
            if (entry.ownerUUID() != null) {
                shopTag.putUUID("OwnerUUID", entry.ownerUUID());
            }
            if (entry.ownerName() != null) {
                shopTag.putString("OwnerName", entry.ownerName());
            }
            shopTag.putString("ShopName", entry.shopName() == null ? "" : entry.shopName());
            shopTag.putString("ShopId", entry.shopId() == null ? "" : entry.shopId());
            shopTag.putBoolean("IsClosed", entry.isClosed());
            shopTag.putString("ShopCategory", entry.shopCategory() != null ? entry.shopCategory().getId() : ShopCategory.GENERAL.getId());
            shopTag.putInt("TotalSales", entry.totalSales());
            shopTag.putBoolean("IsAdminShop", entry.isAdminShop());
            shopTag.putBoolean("IsOutOfStock", entry.isOutOfStock());
            shopTag.putBoolean("IsOutputFull", entry.isOutputFull());

            if (!entry.payment1().isEmpty()) {
                shopTag.put("Payment1", entry.payment1().save(registries));
            }
            if (!entry.payment2().isEmpty()) {
                shopTag.put("Payment2", entry.payment2().save(registries));
            }
            if (!entry.result().isEmpty()) {
                shopTag.put("Result", entry.result().save(registries));
            }

            list.add(shopTag);
        }
        tag.put("Shops", list);
        return tag;
    }

    public static ShopDirectorySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        ShopDirectorySavedData data = new ShopDirectorySavedData();
        ListTag list = tag.getList("Shops", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag shopTag = list.getCompound(i);
            if (shopTag.contains("Pos")) {
                GlobalPos.CODEC.parse(NbtOps.INSTANCE, shopTag.get("Pos")).result().ifPresent(pos -> {
                    UUID ownerUUID = shopTag.contains("OwnerUUID") ? shopTag.getUUID("OwnerUUID") : null;
                    String ownerName = shopTag.getString("OwnerName");
                    String shopName = shopTag.getString("ShopName");
                    String rawShopId = shopTag.getString("ShopId");
                    String shopId;
                    if (!rawShopId.isEmpty()) {
                        shopId = rawShopId;
                    } else {
                        shopId = data.generateUniqueShopId();
                        data.setDirty();
                    }
                    boolean isClosed = shopTag.getBoolean("IsClosed");
                    ShopCategory shopCategory = shopTag.contains("ShopCategory") ? ShopCategory.fromId(shopTag.getString("ShopCategory")) : ShopCategory.GENERAL;
                    boolean isAdminShop = shopTag.getBoolean("IsAdminShop");
                    boolean isOutOfStock = shopTag.getBoolean("IsOutOfStock");
                    boolean isOutputFull = shopTag.getBoolean("IsOutputFull");

                    ItemStack payment1 = shopTag.contains("Payment1") ? ItemStack.parseOptional(registries, shopTag.getCompound("Payment1")) : ItemStack.EMPTY;
                    ItemStack payment2 = shopTag.contains("Payment2") ? ItemStack.parseOptional(registries, shopTag.getCompound("Payment2")) : ItemStack.EMPTY;
                    ItemStack result = shopTag.contains("Result") ? ItemStack.parseOptional(registries, shopTag.getCompound("Result")) : ItemStack.EMPTY;
                    int totalSales = shopTag.getInt("TotalSales");

                    data.shopsByPos.put(pos, new ShopEntry(
                            pos,
                            ownerUUID,
                            ownerName,
                            shopName,
                            shopId,
                            isClosed,
                            shopCategory,
                            payment1,
                            payment2,
                            result,
                            totalSales,
                            isAdminShop,
                            isOutOfStock,
                            isOutputFull));
                });
            }
        }
        return data;
    }
}
