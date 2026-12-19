package de.bigbull.marketblocks.core.data;

import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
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
    private long resetSequence = 0L;
    private long globalDailyResetSeq = 0L;
    private long stockResetSeq = 0L;
    private final Map<UUID, Long> playerDailyResetSeq = new LinkedHashMap<>();
    private final Map<GlobalPos, Long> shopDailyResetSeq = new LinkedHashMap<>();
    private final Map<GlobalPos, Long> shopStockResetSeq = new LinkedHashMap<>();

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
            ItemStack basePayment1,
            ItemStack basePayment2,
            ItemStack result,
            int totalSales,
            boolean isAdminShop,
            boolean isOutOfStock,
            boolean isOutputFull,
            Double salePercent,
            long saleEndGameTick) {

        public boolean isSaleActive(long currentGameTime) {
            if (!Config.ENABLE_SALES.get() || !isAdminShop || salePercent == null) {
                return false;
            }
            return saleEndGameTick <= 0L || currentGameTime < saleEndGameTick;
        }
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
            ItemStack basePayment1,
            ItemStack basePayment2,
            ItemStack result,
            int totalSales,
            boolean isAdminShop,
            boolean isOutOfStock,
            boolean isOutputFull,
            String preferredShopId,
            Double salePercent,
            long saleEndGameTick) {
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
                isAdminShop ? copyStack(basePayment1) : ItemStack.EMPTY,
                isAdminShop ? copyStack(basePayment2) : ItemStack.EMPTY,
                copyStack(result),
                totalSales,
                isAdminShop,
                isOutOfStock,
                isOutputFull,
                isAdminShop && salePercent != null && Double.isFinite(salePercent)
                        ? MarketplaceRuntimeMath.clampSalePercent(salePercent)
                        : null,
                isAdminShop && salePercent != null && Double.isFinite(salePercent) ? saleEndGameTick : 0L));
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
        boolean removed = shopsByPos.remove(pos) != null;
        removed |= shopDailyResetSeq.remove(pos) != null;
        removed |= shopStockResetSeq.remove(pos) != null;
        if (removed) {
            setDirty();
        }
    }

    public ShopEntry getAdminShopById(String shopId) {
        if (shopId == null || shopId.isBlank()) {
            return null;
        }
        String normalized = shopId.startsWith("#") ? shopId.substring(1).trim() : shopId.trim();
        for (ShopEntry entry : shopsByPos.values()) {
            if (entry.isAdminShop() && entry.shopId() != null && entry.shopId().equalsIgnoreCase(normalized)) {
                return entry;
            }
        }
        return null;
    }

    public long getEffectiveDailyResetSeq(GlobalPos pos) {
        long shopSeq = pos != null ? shopDailyResetSeq.getOrDefault(pos, 0L) : 0L;
        return Math.max(globalDailyResetSeq, shopSeq);
    }

    public long getEffectiveStockResetSeq(GlobalPos pos) {
        long shopSeq = pos != null ? shopStockResetSeq.getOrDefault(pos, 0L) : 0L;
        return Math.max(stockResetSeq, shopSeq);
    }

    public long getResetSequence() {
        return resetSequence;
    }

    public long getGlobalDailyResetSeq() {
        return globalDailyResetSeq;
    }

    public long getStockResetSeq() {
        return stockResetSeq;
    }

    public Map<UUID, Long> getPlayerDailyResetSeq() {
        return Map.copyOf(playerDailyResetSeq);
    }

    public long recordGlobalDailyReset() {
        globalDailyResetSeq = ++resetSequence;
        playerDailyResetSeq.clear();
        shopDailyResetSeq.clear();
        setDirty();
        return globalDailyResetSeq;
    }

    public long recordStockReset() {
        stockResetSeq = ++resetSequence;
        shopStockResetSeq.clear();
        setDirty();
        return stockResetSeq;
    }

    public long recordPlayerDailyReset(UUID playerId) {
        long seq = ++resetSequence;
        if (playerId != null) {
            playerDailyResetSeq.put(playerId, seq);
        }
        setDirty();
        return seq;
    }

    public long recordShopDailyReset(GlobalPos pos) {
        long seq = ++resetSequence;
        if (pos != null) {
            shopDailyResetSeq.put(pos, seq);
        }
        setDirty();
        return seq;
    }

    public long recordShopStockReset(GlobalPos pos) {
        long seq = ++resetSequence;
        if (pos != null) {
            shopStockResetSeq.put(pos, seq);
        }
        setDirty();
        return seq;
    }

    public long recordShopAllLimitsReset(GlobalPos pos) {
        long seq = ++resetSequence;
        if (pos != null) {
            shopDailyResetSeq.put(pos, seq);
            shopStockResetSeq.put(pos, seq);
        }
        setDirty();
        return seq;
    }

    public long recordAllLimitsReset() {
        long seq = ++resetSequence;
        globalDailyResetSeq = seq;
        stockResetSeq = seq;
        playerDailyResetSeq.clear();
        shopDailyResetSeq.clear();
        shopStockResetSeq.clear();
        setDirty();
        return seq;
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
            if (entry.isAdminShop() && entry.salePercent() != null) {
                shopTag.putDouble("SalePercent", entry.salePercent());
                if (entry.saleEndGameTick() > 0L) {
                    shopTag.putLong("SaleEndGameTick", entry.saleEndGameTick());
                }
            }

            if (!entry.payment1().isEmpty()) {
                shopTag.put("Payment1", entry.payment1().save(registries));
            }
            if (!entry.payment2().isEmpty()) {
                shopTag.put("Payment2", entry.payment2().save(registries));
            }
            if (!entry.basePayment1().isEmpty()) {
                shopTag.put("BasePayment1", entry.basePayment1().save(registries));
            }
            if (!entry.basePayment2().isEmpty()) {
                shopTag.put("BasePayment2", entry.basePayment2().save(registries));
            }
            if (!entry.result().isEmpty()) {
                shopTag.put("Result", entry.result().save(registries));
            }

            list.add(shopTag);
        }
        tag.put("Shops", list);
        if (resetSequence > 0L) {
            tag.putLong("ResetSequence", resetSequence);
            tag.putLong("GlobalDailyResetSeq", globalDailyResetSeq);
            tag.putLong("StockResetSeq", stockResetSeq);
            if (!playerDailyResetSeq.isEmpty()) {
                CompoundTag playerResetsTag = new CompoundTag();
                playerDailyResetSeq.forEach((uuid, seq) -> {
                    if (uuid != null && seq != null && seq > 0L) {
                        playerResetsTag.putLong(uuid.toString(), seq);
                    }
                });
                tag.put("PlayerDailyResetSeq", playerResetsTag);
            }
            saveShopResetList(tag, "ShopDailyResetSeq", shopDailyResetSeq);
            saveShopResetList(tag, "ShopStockResetSeq", shopStockResetSeq);
        }
        return tag;
    }

    private static void saveShopResetList(CompoundTag tag, String key, Map<GlobalPos, Long> map) {
        if (map.isEmpty()) {
            return;
        }
        ListTag list = new ListTag();
        map.forEach((pos, seq) -> {
            if (pos != null && seq != null && seq > 0L) {
                GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).result().ifPresent(posTag -> {
                    CompoundTag entry = new CompoundTag();
                    entry.put("Pos", posTag);
                    entry.putLong("Seq", seq);
                    list.add(entry);
                });
            }
        });
        if (!list.isEmpty()) {
            tag.put(key, list);
        }
    }

    private static void loadShopResetList(CompoundTag tag, String key, Map<GlobalPos, Long> target) {
        if (!tag.contains(key, Tag.TAG_LIST)) {
            return;
        }
        ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            long seq = entry.getLong("Seq");
            if (seq > 0L && entry.contains("Pos")) {
                GlobalPos.CODEC.parse(NbtOps.INSTANCE, entry.get("Pos")).result()
                        .ifPresent(pos -> target.put(pos, seq));
            }
        }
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
                    ItemStack basePayment1 = shopTag.contains("BasePayment1") ? ItemStack.parseOptional(registries, shopTag.getCompound("BasePayment1")) : ItemStack.EMPTY;
                    ItemStack basePayment2 = shopTag.contains("BasePayment2") ? ItemStack.parseOptional(registries, shopTag.getCompound("BasePayment2")) : ItemStack.EMPTY;
                    ItemStack result = shopTag.contains("Result") ? ItemStack.parseOptional(registries, shopTag.getCompound("Result")) : ItemStack.EMPTY;
                    int totalSales = shopTag.getInt("TotalSales");
                    Double salePercent = shopTag.contains("SalePercent", Tag.TAG_DOUBLE)
                            ? shopTag.getDouble("SalePercent")
                            : null;
                    if (salePercent != null) {
                        salePercent = Double.isFinite(salePercent)
                                ? MarketplaceRuntimeMath.clampSalePercent(salePercent)
                                : null;
                    }
                    long saleEndGameTick = shopTag.contains("SaleEndGameTick", Tag.TAG_LONG) ? shopTag.getLong("SaleEndGameTick") : 0L;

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
                            basePayment1,
                            basePayment2,
                            result,
                            totalSales,
                            isAdminShop,
                            isOutOfStock,
                            isOutputFull,
                            salePercent,
                            saleEndGameTick));
                });
            }
        }
        if (tag.contains("ResetSequence", Tag.TAG_LONG)) {
            data.resetSequence = Math.max(0L, tag.getLong("ResetSequence"));
            data.globalDailyResetSeq = Math.max(0L, tag.getLong("GlobalDailyResetSeq"));
            data.stockResetSeq = Math.max(0L, tag.getLong("StockResetSeq"));
            if (tag.contains("PlayerDailyResetSeq", Tag.TAG_COMPOUND)) {
                CompoundTag playerResetsTag = tag.getCompound("PlayerDailyResetSeq");
                for (String key : playerResetsTag.getAllKeys()) {
                    try {
                        UUID playerId = UUID.fromString(key);
                        long seq = playerResetsTag.getLong(key);
                        if (seq > 0L) {
                            data.playerDailyResetSeq.put(playerId, seq);
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            loadShopResetList(tag, "ShopDailyResetSeq", data.shopDailyResetSeq);
            loadShopResetList(tag, "ShopStockResetSeq", data.shopStockResetSeq);
        }
        return data;
    }
}
