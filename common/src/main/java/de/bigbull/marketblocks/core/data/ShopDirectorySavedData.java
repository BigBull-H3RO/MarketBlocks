package de.bigbull.marketblocks.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
import de.bigbull.marketblocks.feature.singleoffer.settings.ShopCategory;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
    public static final Identifier DATA_NAME = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "shop_directory");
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

    private record AdminSaleFields(ItemStack basePayment1, ItemStack basePayment2, Optional<Double> salePercent, long saleEndGameTick) {
        static final com.mojang.serialization.MapCodec<AdminSaleFields> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("BasePayment1", ItemStack.EMPTY).forGetter(AdminSaleFields::basePayment1),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("BasePayment2", ItemStack.EMPTY).forGetter(AdminSaleFields::basePayment2),
                Codec.DOUBLE.optionalFieldOf("SalePercent").forGetter(AdminSaleFields::salePercent),
                Codec.LONG.optionalFieldOf("SaleEndGameTick", 0L).forGetter(AdminSaleFields::saleEndGameTick)
        ).apply(instance, AdminSaleFields::new));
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
            Codec.BOOL.optionalFieldOf("IsOutputFull", false).forGetter(ShopEntry::isOutputFull),
            AdminSaleFields.MAP_CODEC.forGetter(e -> new AdminSaleFields(
                    e.isAdminShop() ? e.basePayment1() : ItemStack.EMPTY,
                    e.isAdminShop() ? e.basePayment2() : ItemStack.EMPTY,
                    e.isAdminShop() ? Optional.ofNullable(e.salePercent()) : Optional.empty(),
                    e.isAdminShop() ? e.saleEndGameTick() : 0L))
    ).apply(instance, (pos, ownerUuid, ownerName, shopName, shopId, isClosed, category, p1, p2, res, sales, admin, outOfStock, outputFull, adminSale) -> {
        Double clampedSale = admin
                ? adminSale.salePercent().filter(Double::isFinite).map(MarketplaceRuntimeMath::clampSalePercent).orElse(null)
                : null;
        return new ShopEntry(pos, ownerUuid.orElse(null), ownerName, shopName, shopId, isClosed, category,
                p1, p2, admin ? adminSale.basePayment1() : ItemStack.EMPTY, admin ? adminSale.basePayment2() : ItemStack.EMPTY,
                res, sales, admin, outOfStock, outputFull, clampedSale, clampedSale != null ? adminSale.saleEndGameTick() : 0L);
    }));

    public record PlayerResetEntry(UUID playerId, long seq) {
    }

    public record ShopResetEntry(GlobalPos pos, long seq) {
    }

    private static final Codec<PlayerResetEntry> PLAYER_RESET_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("PlayerId").forGetter(PlayerResetEntry::playerId),
            Codec.LONG.fieldOf("Seq").forGetter(PlayerResetEntry::seq)
    ).apply(instance, PlayerResetEntry::new));

    private static final Codec<ShopResetEntry> SHOP_RESET_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("Pos").forGetter(ShopResetEntry::pos),
            Codec.LONG.fieldOf("Seq").forGetter(ShopResetEntry::seq)
    ).apply(instance, ShopResetEntry::new));

    public static final Codec<ShopDirectorySavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SHOP_ENTRY_CODEC.listOf().optionalFieldOf("Shops", List.of())
                    .forGetter(data -> new ArrayList<>(data.shopsByPos.values())),
            Codec.LONG.optionalFieldOf("ResetSequence", 0L).forGetter(data -> data.resetSequence),
            Codec.LONG.optionalFieldOf("GlobalDailyResetSeq", 0L).forGetter(data -> data.globalDailyResetSeq),
            Codec.LONG.optionalFieldOf("StockResetSeq", 0L).forGetter(data -> data.stockResetSeq),
            PLAYER_RESET_CODEC.listOf().optionalFieldOf("PlayerDailyResetSeq", List.of())
                    .forGetter(data -> data.playerDailyResetSeq.entrySet().stream()
                            .map(e -> new PlayerResetEntry(e.getKey(), e.getValue()))
                            .toList()),
            SHOP_RESET_CODEC.listOf().optionalFieldOf("ShopDailyResetSeq", List.of())
                    .forGetter(data -> data.shopDailyResetSeq.entrySet().stream()
                            .map(e -> new ShopResetEntry(e.getKey(), e.getValue()))
                            .toList()),
            SHOP_RESET_CODEC.listOf().optionalFieldOf("ShopStockResetSeq", List.of())
                    .forGetter(data -> data.shopStockResetSeq.entrySet().stream()
                            .map(e -> new ShopResetEntry(e.getKey(), e.getValue()))
                            .toList())
    ).apply(instance, (list, resetSeq, globalDailySeq, stockSeq, playerResets, shopDailyResets, shopStockResets) -> {
        ShopDirectorySavedData data = new ShopDirectorySavedData();
        for (ShopEntry entry : list) {
            data.shopsByPos.put(entry.pos(), entry);
        }
        data.resetSequence = Math.max(0L, resetSeq);
        data.globalDailyResetSeq = Math.max(0L, globalDailySeq);
        data.stockResetSeq = Math.max(0L, stockSeq);
        for (PlayerResetEntry entry : playerResets) {
            if (entry.playerId() != null && entry.seq() > 0L) {
                data.playerDailyResetSeq.put(entry.playerId(), entry.seq());
            }
        }
        for (ShopResetEntry entry : shopDailyResets) {
            if (entry.pos() != null && entry.seq() > 0L) {
                data.shopDailyResetSeq.put(entry.pos(), entry.seq());
            }
        }
        for (ShopResetEntry entry : shopStockResets) {
            if (entry.pos() != null && entry.seq() > 0L) {
                data.shopStockResetSeq.put(entry.pos(), entry.seq());
            }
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

}
