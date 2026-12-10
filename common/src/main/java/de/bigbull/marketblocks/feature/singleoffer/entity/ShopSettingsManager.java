package de.bigbull.marketblocks.feature.singleoffer.entity;

import net.minecraft.core.Direction;

import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.config.MarketCrateConfig;
import de.bigbull.marketblocks.core.config.TradeStandConfig;
import de.bigbull.marketblocks.feature.singleoffer.block.CrateLayoutMode;
import de.bigbull.marketblocks.feature.singleoffer.block.ShopVisualType;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.GeneralSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.NotificationSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.OfferItemSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.VillagerSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.ShopCategory;
import de.bigbull.marketblocks.feature.visual.npc.VisualNpcAnimationEvent;
import net.minecraft.nbt.CompoundTag;

/**
 * Manages all configuration settings for a single-offer shop block entity.
 * Handles general, villager, offer item, IO, access, and notification settings,
 * as well as NBT serialization.
 */
public class ShopSettingsManager {
    private static final String KEY_GENERAL = "General";
    private static final String KEY_VILLAGER = "Villager";
    private static final String KEY_OFFER_ITEM = "OfferItem";
    private static final String KEY_IO = "IO";
    private static final String KEY_ACCESS = "Access";

    private final SingleOfferShopBlockEntity blockEntity;
    private final boolean isMarketCrate;
    private GeneralSettings generalSettings;
    private VillagerSettings villagerSettings;
    private OfferItemSettings offerItemSettings;
    private IoSettings ioSettings;
    private AccessSettings accessSettings;
    private NotificationSettings notificationSettings;

    private boolean outputAlmostFull = false;
    private boolean outputFull = false;
    private int settingsVersion = 0;

    public int getSettingsVersion() {
        return settingsVersion;
    }

    public ShopSettingsManager(SingleOfferShopBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
        this.isMarketCrate = ShopVisualType.from(blockEntity.getBlockState().getBlock()) == ShopVisualType.MARKET_CRATE;
        this.generalSettings = createDefaultGeneralSettings(isMarketCrate);
        this.villagerSettings = createDefaultVillagerSettings(isMarketCrate);
        this.offerItemSettings = createDefaultOfferItemSettings(isMarketCrate);
        this.ioSettings = createDefaultIoSettings(isMarketCrate);
        this.accessSettings = AccessSettings.DEFAULT;
        this.notificationSettings = createDefaultNotificationSettings(isMarketCrate);
    }

    public static IoSettings createDefaultIoSettings(boolean isMarketCrate) {
        return new IoSettings(
                IoSettings.DEFAULT.left(),
                IoSettings.DEFAULT.right(),
                IoSettings.DEFAULT.bottom(),
                IoSettings.DEFAULT.back(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_REDSTONE_CONTROL.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_REDSTONE_CONTROL.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ALLOW_IO.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_ALLOW_IO.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_AUTO_IO.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_AUTO_IO.get());
    }

    public static GeneralSettings createDefaultGeneralSettings(boolean isMarketCrate) {
        return new GeneralSettings(
                "",
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_EMIT_REDSTONE.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_EMIT_REDSTONE.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_PURCHASE_SOUND.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_PURCHASE_SOUND.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_IS_CLOSED.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_IS_CLOSED.get(),
                ShopCategory.GENERAL);
    }

    public static VillagerSettings createDefaultVillagerSettings(boolean isMarketCrate) {
        return new VillagerSettings(
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_VILLAGER_NPC_ENABLED.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_VILLAGER_NPC_ENABLED.get(),
                "",
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_VILLAGER_PROFESSION.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_VILLAGER_PROFESSION.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_PURCHASE_PARTICLES.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_PURCHASE_PARTICLES.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_PURCHASE_SOUNDS.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_PURCHASE_SOUNDS.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_PAYMENT_SLOT_SOUNDS.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_PAYMENT_SLOT_SOUNDS.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_USE_PLAYER_SKIN.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_USE_PLAYER_SKIN.get(),
                "");
    }

    public static OfferItemSettings createDefaultOfferItemSettings(boolean isMarketCrate) {
        return new OfferItemSettings(
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_VISIBLE.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_ITEM_VISIBLE.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_FULLBRIGHT.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_ITEM_FULLBRIGHT.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_SCALE.get().floatValue()
                        : TradeStandConfig.TRADESTAND_DEFAULT_ITEM_SCALE.get().floatValue(),
                isMarketCrate ? 0.0f : TradeStandConfig.TRADESTAND_DEFAULT_ITEM_SPEED.get().floatValue(),
                isMarketCrate ? 0.0f : TradeStandConfig.TRADESTAND_DEFAULT_ITEM_HEIGHT_OFFSET.get().floatValue(),
                isMarketCrate ? false : TradeStandConfig.TRADESTAND_DEFAULT_ITEM_BOBBING.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_COUNT.get() : 1,
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_ROTATION.get().floatValue() : 0.0f,
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_LAYOUT_MODE.get() : CrateLayoutMode.STACKED,
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_SPACING_XZ.get().floatValue() : 0.0f,
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_SPACING_Y.get().floatValue() : 0.0f,
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_CHAOS_ROTATION.get().floatValue() : 0.1f,
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_ITEM_DYNAMIC_FILL.get() : false);
    }

    public static NotificationSettings createDefaultNotificationSettings(boolean isMarketCrate) {
        return new NotificationSettings(
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_NOTIFY_PURCHASE.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_NOTIFY_PURCHASE.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_NOTIFY_OUT_OF_STOCK.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_NOTIFY_OUT_OF_STOCK.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_NOTIFY_OUTPUT_FULL.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_NOTIFY_OUTPUT_FULL.get(),
                isMarketCrate ? MarketCrateConfig.MARKETCRATE_DEFAULT_NOTIFY_CO_OWNERS.get()
                        : TradeStandConfig.TRADESTAND_DEFAULT_NOTIFY_CO_OWNERS.get());
    }

    public GeneralSettings createDefaultGeneralSettings() {
        return createDefaultGeneralSettings(isMarketCrate);
    }

    public VillagerSettings createDefaultVillagerSettings() {
        return createDefaultVillagerSettings(isMarketCrate);
    }

    public OfferItemSettings createDefaultOfferItemSettings() {
        return createDefaultOfferItemSettings(isMarketCrate);
    }

    public IoSettings createDefaultIoSettings() {
        return createDefaultIoSettings(isMarketCrate);
    }

    public NotificationSettings createDefaultNotificationSettings() {
        return createDefaultNotificationSettings(isMarketCrate);
    }

    public boolean isMarketCrate() {
        return isMarketCrate;
    }

    public GeneralSettings getGeneralSettings() {
        return generalSettings;
    }

    public void setGeneralSettings(GeneralSettings settings, boolean sync) {
        this.generalSettings = settings == null ? GeneralSettings.DEFAULT : settings;
        this.settingsVersion++;
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide())
            return;
        blockEntity.setChanged();
        if (sync)
            blockEntity.sync();
    }

    public String getShopName() {
        return generalSettings.shopName();
    }

    public ShopCategory getShopCategory() {
        return generalSettings.shopCategory();
    }

    public boolean isEmitRedstone() {
        return generalSettings.emitRedstone();
    }

    public boolean isPurchaseXpFeedbackSound() {
        return generalSettings.purchaseXpFeedbackSound();
    }

    public VillagerSettings getVillagerSettings() {
        return villagerSettings;
    }

    public void setVillagerSettings(VillagerSettings settings, boolean sync) {
        VillagerSettings previous = this.villagerSettings;
        this.villagerSettings = settings == null ? VillagerSettings.DEFAULT : settings;
        this.settingsVersion++;
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide())
            return;
        if (previous.npcEnabled() != this.villagerSettings.npcEnabled()) {
            blockEntity.triggerNpcAnimationEvent(this.villagerSettings.npcEnabled() ? VisualNpcAnimationEvent.SPAWN
                    : VisualNpcAnimationEvent.DESPAWN);
        }
        blockEntity.setChanged();
        if (sync)
            blockEntity.sync();
    }

    public OfferItemSettings getOfferItemSettings() {
        return offerItemSettings;
    }

    public void setOfferItemSettings(OfferItemSettings settings, boolean sync) {
        this.offerItemSettings = settings == null ? OfferItemSettings.DEFAULT : settings;
        this.settingsVersion++;
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide())
            return;
        blockEntity.setChanged();
        if (sync)
            blockEntity.sync();
    }

    public IoSettings getIoSettings() {
        return ioSettings;
    }

    public void setIoSettings(IoSettings settings, boolean sync) {
        this.ioSettings = settings == null ? createDefaultIoSettings(isMarketCrate) : settings;
        this.settingsVersion++;
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide())
            return;

        blockEntity.setChanged();

        for (Direction dir : Direction.values()) {
            blockEntity.invalidateCapabilitiesAndNeighbor(dir);
        }

        if (sync) {
            blockEntity.sync();
            blockEntity.updateNeighborCache();
        }
    }

    public AccessSettings getAccessSettings() {
        return accessSettings;
    }

    public void setAccessSettings(AccessSettings settings, boolean sync) {
        this.accessSettings = settings == null ? AccessSettings.DEFAULT : settings;
        this.settingsVersion++;
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide())
            return;
        blockEntity.setChanged();
        if (sync)
            blockEntity.sync();
    }

    public boolean isAdminShopEnabled() {
        return accessSettings.adminShopEnabled();
    }

    public NotificationSettings getNotificationSettings() {
        return notificationSettings;
    }

    public void setNotificationSettings(NotificationSettings settings, boolean sync) {
        this.notificationSettings = settings == null ? NotificationSettings.DEFAULT : settings;
        this.settingsVersion++;
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide())
            return;
        blockEntity.setChanged();
        if (sync)
            blockEntity.sync();
    }

    public boolean isOutputFull() {
        return outputFull;
    }

    public boolean isOutputAlmostFull() {
        return outputAlmostFull;
    }

    public void setOutputFullness(boolean full, boolean almostFull) {
        this.outputFull = full;
        this.outputAlmostFull = almostFull;
    }

    public void save(CompoundTag tag) {
        tag.put(KEY_GENERAL, generalSettings.save());
        tag.put(KEY_VILLAGER, villagerSettings.save());
        tag.put(KEY_OFFER_ITEM, offerItemSettings.save());
        tag.put(KEY_IO, ioSettings.save());
        tag.put(KEY_ACCESS, accessSettings.save());
        tag.put("Notification", notificationSettings.save());

        if (SingleOfferConfig.ENABLE_OUTPUT_WARNING.get()) {
            tag.putBoolean("OutputWarning", outputAlmostFull);
        }
        tag.putBoolean("OutputFull", outputFull);
    }

    public void save(net.minecraft.world.level.storage.ValueOutput output) {
        output.store(KEY_GENERAL, CompoundTag.CODEC, generalSettings.save());
        output.store(KEY_VILLAGER, CompoundTag.CODEC, villagerSettings.save());
        output.store(KEY_OFFER_ITEM, CompoundTag.CODEC, offerItemSettings.save());
        output.store(KEY_IO, CompoundTag.CODEC, ioSettings.save());
        output.store(KEY_ACCESS, CompoundTag.CODEC, accessSettings.save());
        output.store("Notification", CompoundTag.CODEC, notificationSettings.save());

        if (SingleOfferConfig.ENABLE_OUTPUT_WARNING.get()) {
            output.putBoolean("OutputWarning", outputAlmostFull);
        }
        output.putBoolean("OutputFull", outputFull);
    }

    public void load(net.minecraft.world.level.storage.ValueInput input) {
        generalSettings = input.read(KEY_GENERAL, CompoundTag.CODEC)
                .map(GeneralSettings::load)
                .orElseGet(() -> createDefaultGeneralSettings(isMarketCrate));
        villagerSettings = input.read(KEY_VILLAGER, CompoundTag.CODEC)
                .map(VillagerSettings::load)
                .orElseGet(() -> createDefaultVillagerSettings(isMarketCrate));
        offerItemSettings = input.read(KEY_OFFER_ITEM, CompoundTag.CODEC)
                .map(OfferItemSettings::load)
                .orElseGet(() -> createDefaultOfferItemSettings(isMarketCrate));
        ioSettings = input.read(KEY_IO, CompoundTag.CODEC)
                .map(IoSettings::load)
                .orElseGet(() -> createDefaultIoSettings(isMarketCrate));
        accessSettings = input.read(KEY_ACCESS, CompoundTag.CODEC)
                .map(AccessSettings::load)
                .orElse(AccessSettings.DEFAULT);
        if (accessSettings.adminShopEnabled() && accessSettings.ownerId() != null) {
            accessSettings = accessSettings.withAdminShopEnabled(true);
        }
        notificationSettings = input.read("Notification", CompoundTag.CODEC)
                .map(NotificationSettings::load)
                .orElseGet(() -> createDefaultNotificationSettings(isMarketCrate));

        outputAlmostFull = input.getBooleanOr("OutputWarning", false);
        outputFull = input.getBooleanOr("OutputFull", false);
        this.settingsVersion++;
    }

    public void load(CompoundTag tag) {
        tag.getCompound(KEY_GENERAL).ifPresentOrElse(
                c -> generalSettings = GeneralSettings.load(c),
                () -> generalSettings = createDefaultGeneralSettings(isMarketCrate)
        );
        tag.getCompound(KEY_VILLAGER).ifPresentOrElse(
                c -> villagerSettings = VillagerSettings.load(c),
                () -> villagerSettings = createDefaultVillagerSettings(isMarketCrate)
        );
        tag.getCompound(KEY_OFFER_ITEM).ifPresentOrElse(
                c -> offerItemSettings = OfferItemSettings.load(c),
                () -> offerItemSettings = createDefaultOfferItemSettings(isMarketCrate)
        );
        tag.getCompound(KEY_IO).ifPresentOrElse(
                c -> ioSettings = IoSettings.load(c),
                () -> ioSettings = createDefaultIoSettings(isMarketCrate)
        );
        tag.getCompound(KEY_ACCESS).ifPresentOrElse(
                c -> {
                    accessSettings = AccessSettings.load(c);
                    if (accessSettings.adminShopEnabled() && accessSettings.ownerId() != null) {
                        accessSettings = accessSettings.withAdminShopEnabled(true);
                    }
                },
                () -> accessSettings = AccessSettings.DEFAULT
        );
        tag.getCompound("Notification").ifPresentOrElse(
                c -> notificationSettings = NotificationSettings.load(c),
                () -> notificationSettings = createDefaultNotificationSettings(isMarketCrate)
        );

        outputAlmostFull = tag.getBooleanOr("OutputWarning", false);
        outputFull = tag.getBooleanOr("OutputFull", false);
        this.settingsVersion++;
    }
}
