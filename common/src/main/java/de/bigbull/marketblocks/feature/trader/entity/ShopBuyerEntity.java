package de.bigbull.marketblocks.feature.trader.entity;

import de.bigbull.marketblocks.core.config.TraderConfig;
import de.bigbull.marketblocks.feature.singleoffer.settings.ShopCategory;
import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import de.bigbull.marketblocks.feature.trader.entity.ai.FindShopGoal;
import de.bigbull.marketblocks.feature.trader.entity.ai.LeaveAndDespawnGoal;
import de.bigbull.marketblocks.feature.trader.entity.ai.MoveToShopGoal;
import de.bigbull.marketblocks.feature.trader.entity.ai.TradeWithShopGoal;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.UseItemGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ShopBuyerEntity extends PathfinderMob {

    public enum TraderRank {
        CITIZEN,
        WEALTHY,
        NOBLE
    }

    public enum InterestCategory {
        FARMER,
        ALCHEMIST,
        BLACKSMITH,
        VALUABLES,
        GENERAL
    }

    public record OfferEvaluation(
            boolean goodDeal,
            boolean affordable,
            boolean categoryInterested,
            double allowedBudget,
            int budgetCost) {
        public static final OfferEvaluation INVALID = new OfferEvaluation(false, false, false, 0.0, 0);
    }

    private static final EntityDataAccessor<Integer> DATA_TRADER_RANK = SynchedEntityData
            .defineId(ShopBuyerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INTEREST_CATEGORY = SynchedEntityData
            .defineId(ShopBuyerEntity.class, EntityDataSerializers.INT);

    private static final int REVENGE_MEMORY_TICKS = 6000;

    private static final int IDLE_TIMEOUT_TICKS = 6000;
    private static final int STUCK_WATCHDOG_TICKS = 40;
    private static final int FLEE_COOLDOWN_TICKS = 120;
    private static final int RAGE_WINDUP_TICKS = 15;
    private static final int RAGE_IDLE_TIMEOUT_TICKS = 100;
    private static final double RAGE_ESCAPE_DISTANCE_SQ = 24.0D * 24.0D;
    private static final double REVENGE_DETECTION_RADIUS_SQ = 16.0D * 16.0D;

    private static final int ANNOYANCE_CLICK_THRESHOLD = 5;
    private static final int ANNOYANCE_CLICK_WINDOW_TICKS = 80;
    // Client sends interact packets every 4 ticks when holding right-click
    private static final int HELD_CLICK_INTERVAL_TICKS = 5;
    private static final int DIALOG_COOLDOWN_TICKS = 30;
    private static final int ANNOYED_COOLDOWN_TICKS = 160;

    private static final int GENERAL_MSG_START = 1;
    private static final int GENERAL_MSG_END = 3;
    private static final int PURCHASE_MSG_START = 4;
    private static final int PURCHASE_MSG_END = 6;
    private static final int SEARCHING_MSG_START = 7;
    private static final int SEARCHING_MSG_END = 8;
    private static final int BROWSING_MSG_START = 9;
    private static final int BROWSING_MSG_END = 10;

    private int budget = 0;
    private BlockPos targetShop = null;
    private int despawnDelay;
    private final Set<BlockPos> visitedShops = new HashSet<>();
    private long nextShopSearchTime = 0;
    private long nextDrinkGameTick = 0L;
    private int shopsToVisit;
    private int successfulPurchases = 0;

    private final List<ItemStack> purchasedItems = new ArrayList<>();
    // Admin shop goods count as carried goods for behavior, but must never drop on death
    private boolean carriesNonDroppableGoods = false;

    private final Map<UUID, Long> lastDialogTimes = new HashMap<>();
    private final Map<UUID, Long> lastRawInteractionTimes = new HashMap<>();
    private final Map<UUID, List<Long>> clickTimestamps = new HashMap<>();
    private long annoyedUntilGameTime = 0L;

    private boolean isRaging = false;
    private int rageWindupTicks = 0;
    @Nullable
    private UUID angryTargetUUID = null;
    private int angryTargetCooldownTicks = 0;
    private int rageIdleTicks = 0;

    private int fleeCooldownTicks = 0;
    private boolean interactingWithShop = false;
    private int targetShopStuckTicks = 0;
    private int idleWithoutTargetTicks = 0;

    public ShopBuyerEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.despawnDelay = TraderConfig.DESPAWN_TICKS.get();
        int maxShops = Math.max(1, TraderConfig.MAX_SHOPS_PER_VISIT.get());
        this.shopsToVisit = maxShops >= 2 ? 2 + this.random.nextInt(maxShops - 1) : 1;
        if (this.getNavigation() instanceof GroundPathNavigation groundNavigation) {
            groundNavigation.setCanFloat(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADER_RANK, TraderRank.CITIZEN.ordinal());
        builder.define(DATA_INTEREST_CATEGORY, InterestCategory.GENERAL.ordinal());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new DrinkPotionGoal(
                PotionContents.createItemStack(Items.POTION, Potions.INVISIBILITY),
                SoundEvents.WANDERING_TRADER_DISAPPEARED,
                true));
        this.goalSelector.addGoal(0, new DrinkPotionGoal(
                new ItemStack(Items.MILK_BUCKET),
                SoundEvents.WANDERING_TRADER_REAPPEARED,
                false));

        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25D, true) {
            @Override
            public boolean canUse() {
                return ShopBuyerEntity.this.isRaging() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return ShopBuyerEntity.this.isRaging() && super.canContinueToUse();
            }

            @Override
            public void tick() {
                if (ShopBuyerEntity.this.rageWindupTicks > 0) {
                    ShopBuyerEntity.this.getNavigation().stop();
                    LivingEntity target = ShopBuyerEntity.this.getTarget();
                    if (target != null) {
                        ShopBuyerEntity.this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                    }
                    return;
                }
                super.tick();
            }

            @Override
            protected void checkAndPerformAttack(LivingEntity enemy) {
                if (ShopBuyerEntity.this.rageWindupTicks > 0) {
                    return;
                }
                super.checkAndPerformAttack(enemy);
            }
        });

        this.goalSelector.addGoal(1, new PanicGoal(this, 1.2D) {
            @Override
            public boolean canUse() {
                return !ShopBuyerEntity.this.isRaging() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !ShopBuyerEntity.this.isRaging() && super.canContinueToUse();
            }
        });

        this.goalSelector.addGoal(1, new TraderAvoidGoal<>(Zombie.class, 14.0F, 1.2D, 1.2D));
        this.goalSelector.addGoal(1, new TraderAvoidGoal<>(Raider.class, 16.0F, 1.2D, 1.2D));
        this.goalSelector.addGoal(1, new TraderAvoidGoal<>(Vex.class, 12.0F, 1.2D, 1.2D));
        this.goalSelector.addGoal(1, new TraderAvoidGoal<>(Zoglin.class, 12.0F, 1.2D, 1.2D));

        this.goalSelector.addGoal(2, new LeaveAndDespawnGoal(this, 0.65D));
        this.goalSelector.addGoal(3, new TradeWithShopGoal(this, 3.5f));
        this.goalSelector.addGoal(4, new MoveToShopGoal(this, 0.65D, 0.35f));
        this.goalSelector.addGoal(5, new FindShopGoal(this, 64));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.5D));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Mob.class, 6.0F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("Budget", this.budget);
        compound.putInt("DespawnDelay", this.despawnDelay);
        compound.putLong("NextShopSearchTime", this.nextShopSearchTime);
        compound.putInt("ShopsToVisit", this.shopsToVisit);
        compound.putInt("SuccessfulPurchases", this.successfulPurchases);
        compound.putString("TraderRank", this.getTraderRank().name());
        compound.putString("InterestCategory", this.getInterestCategory().name());
        compound.putBoolean("IsRaging", this.isRaging);
        compound.putBoolean("CarriesNonDroppableGoods", this.carriesNonDroppableGoods);
        compound.putInt("RageWindupTicks", this.rageWindupTicks);
        if (this.angryTargetUUID != null) {
            compound.putUUID("AngryTargetUUID", this.angryTargetUUID);
        }
        compound.putInt("AngryTargetCooldownTicks", this.angryTargetCooldownTicks);
        if (this.targetShop != null) {
            compound.put("TargetShop", NbtUtils.writeBlockPos(this.targetShop));
        }

        if (!this.visitedShops.isEmpty()) {
            ListTag visitedList = new ListTag();
            for (BlockPos pos : this.visitedShops) {
                CompoundTag posTag = new CompoundTag();
                posTag.putInt("X", pos.getX());
                posTag.putInt("Y", pos.getY());
                posTag.putInt("Z", pos.getZ());
                visitedList.add(posTag);
            }
            compound.put("VisitedShops", visitedList);
        }

        if (!this.purchasedItems.isEmpty()) {
            ListTag purchasedList = new ListTag();
            var registries = this.registryAccess();
            for (ItemStack stack : this.purchasedItems) {
                if (!stack.isEmpty()) {
                    purchasedList.add(stack.save(registries));
                }
            }
            compound.put("PurchasedItems", purchasedList);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("Budget")) {
            this.budget = compound.getInt("Budget");
        }
        if (compound.contains("TraderRank")) {
            try {
                this.setTraderRank(TraderRank.valueOf(compound.getString("TraderRank")));
            } catch (IllegalArgumentException e) {
                this.setTraderRank(TraderRank.CITIZEN);
            }
        }
        if (compound.contains("InterestCategory")) {
            try {
                this.setInterestCategory(InterestCategory.valueOf(compound.getString("InterestCategory")));
            } catch (IllegalArgumentException e) {
                this.setInterestCategory(InterestCategory.GENERAL);
            }
        }
        if (compound.contains("DespawnDelay")) {
            this.despawnDelay = compound.getInt("DespawnDelay");
        }
        if (compound.contains("NextShopSearchTime")) {
            this.nextShopSearchTime = compound.getLong("NextShopSearchTime");
        }
        if (compound.contains("ShopsToVisit")) {
            this.shopsToVisit = compound.getInt("ShopsToVisit");
        }
        if (compound.contains("SuccessfulPurchases")) {
            this.successfulPurchases = compound.getInt("SuccessfulPurchases");
        }
        this.carriesNonDroppableGoods = compound.getBoolean("CarriesNonDroppableGoods");
        this.isRaging = compound.getBoolean("IsRaging");
        if (this.isRaging && this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
            equipRageWeapon();
        }
        this.rageWindupTicks = compound.contains("RageWindupTicks") ? compound.getInt("RageWindupTicks") : 0;
        this.angryTargetUUID = compound.hasUUID("AngryTargetUUID") ? compound.getUUID("AngryTargetUUID") : null;
        this.angryTargetCooldownTicks = compound.contains("AngryTargetCooldownTicks")
                ? compound.getInt("AngryTargetCooldownTicks")
                : 0;
        this.targetShop = NbtUtils.readBlockPos(compound, "TargetShop").orElse(null);

        this.visitedShops.clear();
        if (compound.contains("VisitedShops", Tag.TAG_LIST)) {
            ListTag visitedList = compound.getList("VisitedShops", Tag.TAG_COMPOUND);
            for (int i = 0; i < visitedList.size(); i++) {
                CompoundTag posTag = visitedList.getCompound(i);
                if (posTag.contains("X") && posTag.contains("Y") && posTag.contains("Z")) {
                    this.visitedShops.add(new BlockPos(posTag.getInt("X"), posTag.getInt("Y"), posTag.getInt("Z")));
                }
            }
        }

        this.purchasedItems.clear();
        if (compound.contains("PurchasedItems", Tag.TAG_LIST)) {
            ListTag purchasedList = compound.getList("PurchasedItems", Tag.TAG_COMPOUND);
            var registries = this.registryAccess();
            for (int i = 0; i < purchasedList.size(); i++) {
                ItemStack stack = ItemStack.parseOptional(registries, purchasedList.getCompound(i));
                if (!stack.isEmpty()) {
                    this.purchasedItems.add(stack);
                }
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        int baseExp = switch (this.getTraderRank()) {
            case CITIZEN -> 5;
            case WEALTHY -> 10;
            case NOBLE -> 20;
        };
        return this.isRaging ? baseExp * 2 : baseExp;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        boolean result = super.hurtServer(level, damageSource, amount);
        if (result && this.isAlive()
                && TraderConfig.RAGE_MODE_ENABLED.get() && !this.isRaging
                && hasPurchasedGoods() && this.getHealth() <= (this.getMaxHealth() * 0.5F)) {
            LivingEntity attacker = null;
            if (damageSource.getEntity() instanceof LivingEntity living) {
                attacker = living;
            } else if (damageSource.getDirectEntity() instanceof LivingEntity direct) {
                attacker = direct;
            }
            if (attacker != null && attacker != this && attacker.isAlive()
                    && !(attacker instanceof Player p && (p.isCreative() || p.isSpectator()))) {
                triggerRageMode(attacker);
            }
        }
        return result;
    }

    @Override
    public void die(DamageSource damageSource) {
        // Ensure equipped rage weapon or celebrated item never drops
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        super.die(damageSource);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean hitByPlayer) {
        super.dropCustomDeathLoot(level, damageSource, hitByPlayer);

        int dropChance = TraderConfig.PURCHASED_GOODS_DROP_CHANCE_PERCENT.get();
        int maxPercent = TraderConfig.PURCHASED_GOODS_MAX_DROP_QUANTITY_PERCENT.get();
        if (this.isRaging && dropChance > 0) {
            dropChance = Math.max(dropChance, 15);
            maxPercent = Math.max(maxPercent, 35);
        }

        if (dropChance > 0) {
            for (ItemStack purchased : this.purchasedItems) {
                if (!purchased.isEmpty() && this.random.nextInt(100) < dropChance) {
                    int dropCount = Math.max(1, (int) Math.ceil(purchased.getCount() * (maxPercent / 100.0)));
                    dropCount = Math.min(dropCount, purchased.getCount());
                    this.spawnAtLocation(level, purchased.copyWithCount(dropCount));
                }
            }
        }
        this.purchasedItems.clear();

        if (TraderConfig.DROP_RANK_LOOT.get()) {
            dropRankLoot(level);
        }

        if (this.isRaging && this.random.nextInt(100) < 20) {
            Holder<Potion> combatPotion = this.random.nextBoolean() ? Potions.HEALING : Potions.STRENGTH;
            this.spawnAtLocation(level, PotionContents.createItemStack(Items.POTION, combatPotion));
        }
    }

    private void dropRankLoot(ServerLevel level) {
        switch (this.getTraderRank()) {
            case CITIZEN -> {
                if (this.random.nextInt(100) < 60) {
                    this.spawnAtLocation(level, new ItemStack(Items.EMERALD, 1));
                }
                if (this.random.nextInt(100) < 50) {
                    Item food = this.random.nextBoolean() ? Items.BREAD : Items.APPLE;
                    this.spawnAtLocation(level, new ItemStack(food, 1 + this.random.nextInt(2)));
                }
                if (this.random.nextInt(100) < 50) {
                    this.spawnAtLocation(level, new ItemStack(Items.IRON_NUGGET, 2 + this.random.nextInt(3)));
                }
            }
            case WEALTHY -> {
                if (this.random.nextInt(100) < 65) {
                    this.spawnAtLocation(level, new ItemStack(Items.EMERALD, 1 + this.random.nextInt(4)));
                }
                if (this.random.nextInt(100) < 60) {
                    if (this.random.nextInt(100) < 40) {
                        this.spawnAtLocation(level, new ItemStack(Items.GOLD_INGOT, 1));
                    } else {
                        this.spawnAtLocation(level, new ItemStack(Items.GOLD_NUGGET, 2 + this.random.nextInt(4)));
                    }
                }
                if (this.random.nextInt(100) < 35) {
                    dropUtilityPotion(level);
                }
                if (this.random.nextInt(100) < 45) {
                    this.spawnAtLocation(level, new ItemStack(Items.BAKED_POTATO, 1 + this.random.nextInt(2)));
                }
            }
            case NOBLE -> {
                if (this.random.nextInt(100) < 75) {
                    this.spawnAtLocation(level, new ItemStack(Items.EMERALD, 2 + this.random.nextInt(7)));
                }
                if (this.random.nextInt(100) < 60) {
                    this.spawnAtLocation(level, new ItemStack(Items.GOLD_INGOT, 1 + this.random.nextInt(3)));
                }
                if (this.random.nextInt(100) < 35) {
                    dropUtilityPotion(level);
                }
                if (this.random.nextInt(100) < 20) {
                    this.spawnAtLocation(level, new ItemStack(Items.DIAMOND, 1));
                }
                if (this.random.nextInt(100) < 25) {
                    this.spawnAtLocation(level, new ItemStack(Items.ENDER_PEARL, 1));
                }
            }
        }
    }

    private void dropUtilityPotion(ServerLevel level) {
        int roll = this.random.nextInt(3);
        Holder<Potion> potion = roll == 0 ? Potions.SWIFTNESS : (roll == 1 ? Potions.HEALING : Potions.INVISIBILITY);
        this.spawnAtLocation(level, PotionContents.createItemStack(Items.POTION, potion));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.despawnDelay > 0) {
            this.despawnDelay--;
            if (this.despawnDelay <= 0) {
                this.shopsToVisit = 0;
            }
        }

        if (this.shopsToVisit > 0 && !this.isRaging) {
            boolean paused = this.isInvisible() || this.isScared();
            if (paused) {
                this.idleWithoutTargetTicks = 0;
            } else {
                if (this.targetShop == null) {
                    this.idleWithoutTargetTicks++;
                } else {
                    this.idleWithoutTargetTicks = 0;
                }
                if (this.idleWithoutTargetTicks >= IDLE_TIMEOUT_TICKS
                        || (this.visitedShops.isEmpty() && this.tickCount >= IDLE_TIMEOUT_TICKS)) {
                    this.shopsToVisit = 0;
                }
            }
        }

        if (this.fleeCooldownTicks > 0) {
            this.fleeCooldownTicks--;
        }
        if (this.rageWindupTicks > 0) {
            this.rageWindupTicks--;
        }

        tickRageAndRevenge();
        tickStuckWatchdog();
    }

    private void tickRageAndRevenge() {
        if (!TraderConfig.RAGE_MODE_ENABLED.get()) {
            if (this.isRaging) {
                calmDown(true);
            }
            return;
        }

        if (this.isRaging) {
            if (this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
                equipRageWeapon();
            }

            LivingEntity currentTarget = this.getTarget();
            if (currentTarget == null || !currentTarget.isAlive()
                    || currentTarget.isDeadOrDying() || currentTarget.isRemoved()) {
                if (this.angryTargetUUID != null) {
                    Player player = this.level().getPlayerByUUID(this.angryTargetUUID);
                    if (player != null) {
                        if (player.isAlive() && !player.isCreative() && !player.isSpectator()
                                && this.distanceToSqr(player) <= RAGE_ESCAPE_DISTANCE_SQ) {
                            this.setTarget(player);
                            this.rageIdleTicks = 0;
                        } else {
                            calmDown(player.isCreative() || player.isSpectator());
                        }
                        return;
                    }
                }

                LivingEntity nextThreat = findNearbyThreat();
                if (nextThreat != null) {
                    this.setTarget(nextThreat);
                    this.angryTargetUUID = nextThreat.getUUID();
                    this.rageIdleTicks = 0;
                } else if (++this.rageIdleTicks >= RAGE_IDLE_TIMEOUT_TICKS) {
                    this.rageIdleTicks = 0;
                    calmDown(true);
                }
            } else if (currentTarget instanceof Player player
                    && (player.isCreative() || player.isSpectator()
                            || this.distanceToSqr(player) > RAGE_ESCAPE_DISTANCE_SQ)) {
                calmDown(player.isCreative() || player.isSpectator());
            } else if (this.distanceToSqr(currentTarget) > RAGE_ESCAPE_DISTANCE_SQ) {
                calmDown(true);
            } else {
                this.rageIdleTicks = 0;
            }
        } else {
            if (this.angryTargetCooldownTicks > 0 && --this.angryTargetCooldownTicks <= 0) {
                this.angryTargetUUID = null;
            }

            if (this.angryTargetUUID != null) {
                Player player = this.level().getPlayerByUUID(this.angryTargetUUID);
                if (player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                        && this.distanceToSqr(player) < REVENGE_DETECTION_RADIUS_SQ) {
                    triggerRevenge(player);
                }
            }
        }
    }

    private void tickStuckWatchdog() {
        // Watchdog breaks navigation deadlocks if targetShop is set but trader stays idle
        if (this.targetShop == null || this.isScared() || this.isInvisible() || this.isRaging) {
            this.targetShopStuckTicks = 0;
            return;
        }
        if (!this.interactingWithShop && this.getNavigation().isDone()) {
            if (++this.targetShopStuckTicks >= STUCK_WATCHDOG_TICKS) {
                this.addVisitedShop(this.targetShop);
                this.setTargetShop(null);
                this.targetShopStuckTicks = 0;
                Vec3 escapePos = DefaultRandomPos.getPos(this, 10, 4);
                if (escapePos != null) {
                    this.getNavigation().moveTo(escapePos.x, escapePos.y, escapePos.z, 0.55D);
                }
            }
        } else {
            this.targetShopStuckTicks = 0;
        }
    }

    public void setInteractingWithShop(boolean interacting) {
        this.interactingWithShop = interacting;
    }

    public void onFlee() {
        this.fleeCooldownTicks = FLEE_COOLDOWN_TICKS;
    }

    public boolean isScared() {
        if (this.isRaging) {
            return false;
        }
        if (this.fleeCooldownTicks > 0 || this.isPanicking()) {
            return true;
        }
        return this.getLastHurtByMob() != null && (this.tickCount - this.getLastHurtByMobTimestamp() < 100);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WANDERING_TRADER_AMBIENT;
    }

    @Override
    public void playAmbientSound() {
        if (this.isInvisible() || this.isScared()) {
            return;
        }
        super.playAmbientSound();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 900;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.WANDERING_TRADER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WANDERING_TRADER_DEATH;
    }

    public int getBudget() {
        return budget;
    }

    public void setBudget(int budget) {
        this.budget = budget;
    }

    public void reduceBudget(int amount) {
        if (amount <= 0) {
            return;
        }
        this.budget = Math.max(0, this.budget - amount);
    }

    public BlockPos getTargetShop() {
        return targetShop;
    }

    public void setTargetShop(BlockPos targetShop) {
        this.targetShop = targetShop;
    }

    public void addVisitedShop(BlockPos pos) {
        this.visitedShops.add(pos);
    }

    public boolean hasVisited(BlockPos pos) {
        return this.visitedShops.contains(pos);
    }

    public int getVisitedShopCount() {
        return this.visitedShops.size();
    }

    public int getShopsToVisit() {
        return shopsToVisit;
    }

    public int getDespawnDelay() {
        return this.despawnDelay;
    }

    public void onShopVisitComplete() {
        this.shopsToVisit--;
    }

    public void onShoppingTourExhausted() {
        this.shopsToVisit = 0;
    }

    public void incrementSuccessfulPurchases() {
        this.successfulPurchases++;
    }

    public void addPurchasedItem(ItemStack toAdd) {
        if (toAdd.isEmpty()) {
            return;
        }
        ItemStack remaining = toAdd.copy();
        for (ItemStack existing : this.purchasedItems) {
            if (ItemStack.isSameItemSameComponents(existing, remaining)) {
                int space = existing.getMaxStackSize() - existing.getCount();
                if (space > 0) {
                    int addAmount = Math.min(space, remaining.getCount());
                    existing.grow(addAmount);
                    remaining.shrink(addAmount);
                    if (remaining.isEmpty()) {
                        return;
                    }
                }
            }
        }
        while (!remaining.isEmpty()) {
            int countToAdd = Math.min(remaining.getMaxStackSize(), remaining.getCount());
            this.purchasedItems.add(remaining.copyWithCount(countToAdd));
            remaining.shrink(countToAdd);
        }
    }

    public void markCarryingNonDroppableGoods() {
        this.carriesNonDroppableGoods = true;
    }

    public boolean hasPurchasedGoods() {
        return this.carriesNonDroppableGoods || !this.purchasedItems.isEmpty();
    }

    public void delayNextShopSearch(long currentTime, int delayTicks) {
        this.nextShopSearchTime = currentTime + delayTicks;
    }

    public boolean canSearchForShop(long currentTime) {
        return currentTime >= this.nextShopSearchTime;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (!this.level().isClientSide) {
            long gameTime = this.level().getGameTime();
            UUID playerUuid = player.getUUID();

            if (this.isRaging) {
                return InteractionResult.SUCCESS_SERVER;
            }

            // Filter continuous held right-clicks from deliberate rapid clicks
            if (lastRawInteractionTimes.size() > 64) {
                lastRawInteractionTimes.entrySet().removeIf(e -> (gameTime - e.getValue()) > 1200L);
            }
            Long lastRaw = lastRawInteractionTimes.put(playerUuid, gameTime);
            if (lastRaw != null && (gameTime - lastRaw) <= HELD_CLICK_INTERVAL_TICKS) {
                return InteractionResult.SUCCESS_SERVER;
            }

            if (gameTime < this.annoyedUntilGameTime) {
                this.playSound(SoundEvents.WANDERING_TRADER_NO, this.getSoundVolume(), this.getVoicePitch());
                this.getLookControl().setLookAt(player, 30.0F, 30.0F);
                return InteractionResult.SUCCESS_SERVER;
            }

            if (clickTimestamps.size() > 64) {
                clickTimestamps.entrySet().removeIf(e -> e.getValue().isEmpty()
                        || (gameTime - e.getValue().get(e.getValue().size() - 1)) > ANNOYANCE_CLICK_WINDOW_TICKS);
            }
            List<Long> clicks = clickTimestamps.computeIfAbsent(playerUuid, k -> new ArrayList<>());
            clicks.add(gameTime);
            clicks.removeIf(t -> (gameTime - t) > ANNOYANCE_CLICK_WINDOW_TICKS);

            if (clicks.size() >= ANNOYANCE_CLICK_THRESHOLD) {
                clicks.clear();
                this.annoyedUntilGameTime = gameTime + ANNOYED_COOLDOWN_TICKS;
                this.playSound(SoundEvents.WANDERING_TRADER_NO, 1.0F, 0.9F);
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getEyeY(), this.getZ(),
                            6, 0.2, 0.2, 0.2, 0.02);
                }

                if (hasPurchasedGoods()) {
                    this.shopsToVisit = 0;
                    this.setTargetShop(null);
                    player.displayClientMessage(Component.translatable(
                            "message.marketblocks.shop_buyer.annoyed.leave", this.getName()), false);
                } else {
                    this.setTargetShop(null);
                    this.delayNextShopSearch(gameTime, 200);
                    player.displayClientMessage(Component.translatable(
                            "message.marketblocks.shop_buyer.annoyed.pause", this.getName()), false);
                }
                return InteractionResult.SUCCESS_SERVER;
            }

            if (lastDialogTimes.size() > 64) {
                lastDialogTimes.entrySet().removeIf(e -> (gameTime - e.getValue()) > 1200L);
            }
            Long lastTime = lastDialogTimes.get(playerUuid);
            if (lastTime != null && (gameTime - lastTime) < DIALOG_COOLDOWN_TICKS) {
                this.getLookControl().setLookAt(player, 30.0F, 30.0F);
                return InteractionResult.SUCCESS_SERVER;
            }
            lastDialogTimes.put(playerUuid, gameTime);

            Component rankInfo = Component.translatable(
                    "message.marketblocks.shop_buyer.info",
                    Component.translatable(
                            "entity.marketblocks.shop_buyer.rank." + getTraderRank().name().toLowerCase(Locale.ROOT)),
                    Component.translatable(
                            "entity.marketblocks.shop_buyer.category." + getInterestCategory().name().toLowerCase(Locale.ROOT)))
                    .withStyle(ChatFormatting.GRAY);
            player.displayClientMessage(rankInfo, false);

            player.displayClientMessage(Component.translatable(
                    "message.marketblocks.shop_buyer.interact." + selectInteractMessage()), false);
            this.getLookControl().setLookAt(player, 30.0F, 30.0F);
            this.playSound(SoundEvents.WANDERING_TRADER_YES, this.getSoundVolume(), this.getVoicePitch());
        }
        return this.level().isClientSide ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double reach = this.getBbWidth() * 2.0F + 1.2F + target.getBbWidth() * 0.5D;
        return this.distanceToSqr(target.getX(), target.getY(), target.getZ()) <= reach * reach;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        boolean success = super.doHurtTarget(level, target);
        if (success) {
            this.swing(InteractionHand.MAIN_HAND);
            this.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        }
        return success;
    }

    public boolean isRaging() {
        return isRaging;
    }

    private void triggerRageMode(@Nullable LivingEntity target) {
        enterRageState(target);
        if (target instanceof Player playerTarget) {
            int msgIndex = 1 + this.random.nextInt(3);
            playerTarget.displayClientMessage(Component.translatable(
                    "message.marketblocks.shop_buyer.rage." + msgIndex, this.getName()), false);
        }
    }

    private void triggerRevenge(Player player) {
        enterRageState(player);
        player.displayClientMessage(Component.translatable(
                "message.marketblocks.shop_buyer.revenge", this.getName()), false);
    }

    private void enterRageState(@Nullable LivingEntity target) {
        this.isRaging = true;
        this.targetShop = null;
        this.interactingWithShop = false;
        this.rageIdleTicks = 0;
        this.rageWindupTicks = RAGE_WINDUP_TICKS;
        this.angryTargetCooldownTicks = 0;
        this.getNavigation().stop();
        this.swing(InteractionHand.MAIN_HAND);
        this.playSound(SoundEvents.VINDICATOR_CELEBRATE, 1.0F, 1.1F);
        this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.0F, 1.0F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getEyeY() + 0.3, this.getZ(),
                    5, 0.25, 0.25, 0.25, 0.0);
            sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 1.0, this.getZ(),
                    8, 0.3, 0.5, 0.3, 0.02);
        }
        equipRageWeapon();

        if (target != null) {
            this.angryTargetUUID = target.getUUID();
            this.setTarget(target);
            this.getLookControl().setLookAt(target, 100.0F, 100.0F);
        } else {
            this.angryTargetUUID = null;
            this.setTarget(null);
        }
    }

    @Nullable
    private LivingEntity findNearbyThreat() {
        if (this.level().isClientSide) {
            return null;
        }
        List<LivingEntity> nearby = this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(16.0D),
                e -> e != this && e.isAlive() && !e.isDeadOrDying() && !e.isRemoved() && !e.isAlliedTo(this));

        for (LivingEntity e : nearby) {
            if (e instanceof Mob mob && mob.getTarget() == this) {
                return e;
            }
        }
        for (LivingEntity e : nearby) {
            if (e instanceof Enemy) {
                return e;
            }
        }
        return null;
    }

    private void calmDown(boolean clearGrudge) {
        this.isRaging = false;
        this.setTarget(null);
        this.rageWindupTicks = 0;
        this.rageIdleTicks = 0;
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (clearGrudge) {
            this.angryTargetUUID = null;
            this.angryTargetCooldownTicks = 0;
        } else if (this.angryTargetUUID != null) {
            this.angryTargetCooldownTicks = REVENGE_MEMORY_TICKS;
        }
        this.playSound(SoundEvents.WANDERING_TRADER_DISAPPEARED, 1.0F, 1.0F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(),
                    10, 0.3, 0.4, 0.3, 0.02);
        }
        this.delayNextShopSearch(this.level().getGameTime(), 40);
    }

    private void equipRageWeapon() {
        ItemStack weapon = switch (this.getTraderRank()) {
            case NOBLE -> new ItemStack(Items.NETHERITE_SWORD);
            case WEALTHY -> new ItemStack(Items.DIAMOND_SWORD);
            case CITIZEN -> new ItemStack(Items.IRON_SWORD);
        };

        int enchantChance = switch (this.getTraderRank()) {
            case NOBLE -> 90;
            case WEALTHY -> 60;
            case CITIZEN -> 30;
        };

        try {
            if (this.random.nextInt(100) < enchantChance) {
                var registry = this.level().registryAccess().lookup(Registries.ENCHANTMENT);
                if (registry.isPresent()) {
                    var sharpnessHolder = registry.get().get(Enchantments.SHARPNESS);
                    if (sharpnessHolder.isPresent()) {
                        int level;
                        if (this.random.nextInt(100) == 0) {
                            level = 10;
                        } else {
                            int maxLvl = switch (this.getTraderRank()) {
                                case NOBLE -> 5;
                                case WEALTHY -> 4;
                                case CITIZEN -> 3;
                            };
                            level = 1 + this.random.nextInt(maxLvl);
                        }
                        weapon.enchant(sharpnessHolder.get(), level);
                    }
                }
            }
        } catch (Exception ignored) {
            // Non-fatal: keep unenchanted weapon
        }

        this.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    private int selectInteractMessage() {
        if (successfulPurchases > 0 && this.getRandom().nextInt(100) < 60) {
            return PURCHASE_MSG_START + this.getRandom().nextInt(PURCHASE_MSG_END - PURCHASE_MSG_START + 1);
        }
        if (targetShop != null && this.getRandom().nextInt(100) < 70) {
            return SEARCHING_MSG_START + this.getRandom().nextInt(SEARCHING_MSG_END - SEARCHING_MSG_START + 1);
        }
        if (successfulPurchases == 0 && this.getRandom().nextInt(100) < 30) {
            return BROWSING_MSG_START + this.getRandom().nextInt(BROWSING_MSG_END - BROWSING_MSG_START + 1);
        }
        return GENERAL_MSG_START + this.getRandom().nextInt(GENERAL_MSG_END - GENERAL_MSG_START + 1);
    }

    public TraderRank getTraderRank() {
        int ordinal = this.entityData.get(DATA_TRADER_RANK);
        TraderRank[] values = TraderRank.values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : TraderRank.CITIZEN;
    }

    public void setTraderRank(TraderRank rank) {
        this.entityData.set(DATA_TRADER_RANK, rank.ordinal());
    }

    public InterestCategory getInterestCategory() {
        int ordinal = this.entityData.get(DATA_INTEREST_CATEGORY);
        InterestCategory[] values = InterestCategory.values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : InterestCategory.GENERAL;
    }

    public void setInterestCategory(InterestCategory category) {
        this.entityData.set(DATA_INTEREST_CATEGORY, category.ordinal());
    }

    private boolean isInterestedIn(ShopCategory category) {
        if (category == null || category == ShopCategory.GENERAL) {
            return this.getInterestCategory() == InterestCategory.GENERAL;
        }
        return switch (this.getInterestCategory()) {
            case FARMER -> category == ShopCategory.FOOD_POTIONS
                    || category == ShopCategory.BLOCKS
                    || category == ShopCategory.MISC;
            case ALCHEMIST -> category == ShopCategory.FOOD_POTIONS
                    || category == ShopCategory.VALUABLES;
            case BLACKSMITH -> category == ShopCategory.WEAPONS_ARMOR
                    || category == ShopCategory.TOOLS
                    || category == ShopCategory.BLOCKS;
            case VALUABLES -> category == ShopCategory.VALUABLES;
            case GENERAL -> true;
        };
    }

    private double getBudgetFactor(ShopCategory category) {
        if (isInterestedIn(category)) {
            return 1.0;
        }
        if (category == null || category == ShopCategory.GENERAL) {
            return 0.50;
        }
        return 0.20;
    }

    private boolean isRankInterested(ShopCategory category, double totalResultValue) {
        if (this.getTraderRank() == TraderRank.NOBLE) {
            if (totalResultValue < 5.0) {
                return false;
            }
            return category == null || category == ShopCategory.GENERAL
                    || category == ShopCategory.VALUABLES || category == ShopCategory.WEAPONS_ARMOR
                    || category == ShopCategory.FOOD_POTIONS || category == ShopCategory.MISC;
        }
        return true;
    }

    private double getPriceTolerance() {
        return switch (this.getTraderRank()) {
            case CITIZEN -> 0.85;
            case WEALTHY -> 0.95;
            case NOBLE -> 1.0;
        };
    }

    public OfferEvaluation evaluateOffer(ServerLevel level, ShopCategory category,
            ItemStack result, ItemStack payment1, ItemStack payment2) {
        if (result.isEmpty() || (payment1.isEmpty() && payment2.isEmpty())) {
            return OfferEvaluation.INVALID;
        }

        TraderEconomyManager eco = TraderEconomyManager.get();
        var recipes = level.recipeAccess();

        Double resultVal = eco.evaluateItem(result.getItem(), recipes, level);
        if (resultVal == null || !Double.isFinite(resultVal) || resultVal <= 0.0) {
            return OfferEvaluation.INVALID;
        }
        double effectiveResultVal = resultVal;
        if (result.isDamageableItem() && result.isDamaged() && result.getMaxDamage() > 0) {
            double durabilityRatio = (double) (result.getMaxDamage() - result.getDamageValue()) / result.getMaxDamage();
            if (durabilityRatio <= 0.0) {
                return OfferEvaluation.INVALID;
            }
            effectiveResultVal *= durabilityRatio;
        }
        double totalResultValue = effectiveResultVal * result.getCount();

        double totalPaymentValue = 0.0;
        if (!payment1.isEmpty()) {
            Double p1Val = eco.evaluateItem(payment1.getItem(), recipes, level);
            if (p1Val == null || !Double.isFinite(p1Val) || p1Val <= 0.0) {
                return OfferEvaluation.INVALID;
            }
            totalPaymentValue += p1Val * payment1.getCount();
        }
        if (!payment2.isEmpty()) {
            Double p2Val = eco.evaluateItem(payment2.getItem(), recipes, level);
            if (p2Val == null || !Double.isFinite(p2Val) || p2Val <= 0.0) {
                return OfferEvaluation.INVALID;
            }
            totalPaymentValue += p2Val * payment2.getCount();
        }
        if (!Double.isFinite(totalPaymentValue) || totalPaymentValue <= 0.0) {
            return OfferEvaluation.INVALID;
        }

        boolean categoryInterested = isInterestedIn(category);
        boolean rankInterested = isRankInterested(category, totalResultValue);
        boolean goodDeal = totalResultValue >= totalPaymentValue * getPriceTolerance() && rankInterested;
        double allowedBudget = this.budget * getBudgetFactor(category);
        int budgetCost = (int) Math.ceil(totalPaymentValue);
        boolean affordable = goodDeal && allowedBudget >= budgetCost;

        return new OfferEvaluation(goodDeal, affordable, categoryInterested, allowedBudget, budgetCost);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData spawnData) {
        RandomSource random = level.getRandom();

        int roll = random.nextInt(100);
        TraderRank rank;
        int minB;
        int maxB;
        if (roll < 5) {
            rank = TraderRank.NOBLE;
            minB = TraderConfig.NOBLE_MIN_BUDGET.get();
            maxB = Math.max(minB, TraderConfig.NOBLE_MAX_BUDGET.get());
        } else if (roll < 30) {
            rank = TraderRank.WEALTHY;
            minB = TraderConfig.WEALTHY_MIN_BUDGET.get();
            maxB = Math.max(minB, TraderConfig.WEALTHY_MAX_BUDGET.get());
        } else {
            rank = TraderRank.CITIZEN;
            minB = TraderConfig.CITIZEN_MIN_BUDGET.get();
            maxB = Math.max(minB, TraderConfig.CITIZEN_MAX_BUDGET.get());
        }
        int range = maxB - minB + 1;
        int rolledBudget = range > 1 ? minB + random.nextInt(range) : minB;

        InterestCategory category = InterestCategory.values()[random.nextInt(InterestCategory.values().length)];

        this.setTraderRank(rank);
        this.setInterestCategory(category);
        this.setBudget(rolledBudget);

        if (TraderConfig.NAMES_ENABLED.get()) {
            String name = TraderEconomyManager.get().getRandomName(random);
            if (name != null) {
                this.setCustomName(Component.literal(name));
                this.setCustomNameVisible(false);
            }
        }

        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    private class TraderAvoidGoal<T extends LivingEntity> extends AvoidEntityGoal<T> {
        TraderAvoidGoal(Class<T> entityClass, float maxDist, double walkSpeed, double sprintSpeed) {
            super(ShopBuyerEntity.this, entityClass, maxDist, walkSpeed, sprintSpeed);
        }

        @Override
        public boolean canUse() {
            return !ShopBuyerEntity.this.isRaging() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !ShopBuyerEntity.this.isRaging() && super.canContinueToUse();
        }

        @Override
        public void start() {
            super.start();
            ShopBuyerEntity.this.onFlee();
        }

        @Override
        public void tick() {
            super.tick();
            ShopBuyerEntity.this.onFlee();
        }
    }

    /**
     * Prevents double-drinking caused by delayed invisibility flag updates between ticks.
     */
    private class DrinkPotionGoal extends UseItemGoal<ShopBuyerEntity> {
        DrinkPotionGoal(ItemStack stack, SoundEvent sound, boolean isNightPotion) {
            super(ShopBuyerEntity.this, stack, sound, mob -> {
                if (ShopBuyerEntity.this.isRaging() || ShopBuyerEntity.this.interactingWithShop) {
                    return false;
                }
                if (ShopBuyerEntity.this.level() instanceof ServerLevel sl
                        && sl.getGameTime() < ShopBuyerEntity.this.nextDrinkGameTick) {
                    return false;
                }
                if (isNightPotion) {
                    return ShopBuyerEntity.this.level().isNight()
                            && !ShopBuyerEntity.this.hasEffect(MobEffects.INVISIBILITY);
                }
                return ShopBuyerEntity.this.level().isDay()
                        && ShopBuyerEntity.this.hasEffect(MobEffects.INVISIBILITY);
            });
        }

        @Override
        public boolean canContinueToUse() {
            return !ShopBuyerEntity.this.isRaging() && super.canContinueToUse();
        }

        @Override
        public void stop() {
            super.stop();
            if (ShopBuyerEntity.this.level() instanceof ServerLevel sl) {
                ShopBuyerEntity.this.nextDrinkGameTick = sl.getGameTime() + 100L;
            }
            ShopBuyerEntity.this.updateInvisibilityStatus();
        }
    }
}
