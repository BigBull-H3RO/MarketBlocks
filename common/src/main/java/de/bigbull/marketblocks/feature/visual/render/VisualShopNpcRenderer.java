package de.bigbull.marketblocks.feature.visual.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.singleoffer.settings.VillagerSettings;
import de.bigbull.marketblocks.feature.visual.npc.IVisualShopNPC;
import de.bigbull.marketblocks.feature.visual.npc.ShopNpcAnimationState;
import de.bigbull.marketblocks.feature.visual.npc.ShopVisualPlacementValidator;
import de.bigbull.marketblocks.feature.visual.npc.VisualNpcAnimationEvent;
import de.bigbull.marketblocks.feature.visual.npc.VisualNpcPlacement;
import net.minecraft.client.Minecraft;
import de.bigbull.marketblocks.feature.singleoffer.client.render.SingleOfferShopRenderState;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Client-side renderer for visual shop clerk NPCs.
 */
public final class VisualShopNpcRenderer {
    private static final float SPAWN_DROP_START_Y = 80.0F;
    private static final float SPAWN_DROP_DURATION = 71.0F;
    private static final float SPAWN_BOUNCE_DURATION = 8.0F;
    private static final float DESPAWN_DURATION = 10.0F;
    private static final float HEAD_YAW_LIMIT = 60.0F;
    private static final float PLAYER_TRACK_RANGE = 5.0F;
    private static final float SPAWN_FALL_SOUND_VOLUME = 0.40F;
    private static final float SPAWN_FALL_SOUND_PITCH = 1.5F;
    private static final float SPAWN_BOUNCE_SOUND_VOLUME = 0.72F;
    private static final float SPAWN_BOUNCE_SOUND_PITCH = 1.18F;

    private static final Map<IVisualShopNPC, ShopNpcAnimationState> ANIMATION_STATES = new WeakHashMap<>();
    private static Level lastRenderLevel;

    private VisualShopNpcRenderer() {
    }

    public static void clearAnimationStates() {
        ANIMATION_STATES.clear();
        lastRenderLevel = null;
    }

    public static ShopNpcAnimationState getAnimationState(IVisualShopNPC host) {
        return ANIMATION_STATES.computeIfAbsent(host, h -> new ShopNpcAnimationState());
    }

    public static void extract(IVisualShopNPC host, SingleOfferShopRenderState renderState, float partialTick) {
        Level level = host.getVisualLevel();
        if (level == null) {
            return;
        }
        if (lastRenderLevel != level) {
            ANIMATION_STATES.clear();
            lastRenderLevel = level;
        }

        VillagerSettings settings = host.getVillagerSettings();
        ShopNpcAnimationState state = getAnimationState(host);
        long now = level.getGameTime();

        VisualNpcPlacement[] cachedPlacement = new VisualNpcPlacement[1];
        Supplier<VisualNpcPlacement> placementSupplier = () -> {
            if (cachedPlacement[0] == null) {
                cachedPlacement[0] = ShopVisualPlacementValidator.validate(level, host.getVisualShopPos(), host.getVisualFacing());
            }
            return cachedPlacement[0];
        };

        processAnimationEvents(host, settings, state, placementSupplier, level, now);
        processPurchaseEffects(host, settings, state, placementSupplier, level, now);
        processPaymentFeedbackEffects(host, settings, state, placementSupplier, level, now);

        boolean spawnActive = state.getSpawnAnimationStartTick() >= 0 && now - state.getSpawnAnimationStartTick() <= (long) (SPAWN_DROP_DURATION + SPAWN_BOUNCE_DURATION);
        boolean despawnActive = state.getDespawnAnimationStartTick() >= 0 && now - state.getDespawnAnimationStartTick() <= (long) DESPAWN_DURATION;
        if (!settings.npcEnabled() && !spawnActive && !despawnActive) {
            return;
        }

        VisualNpcPlacement placement = placementSupplier.get();
        if (!placement.canSpawn()) {
            return;
        }

        float animationYOffset = calculateAnimationYOffset(state, now, partialTick, spawnActive, despawnActive);
        Vec3 spawnPos = placement.spawnPos();
        if (spawnActive) {
            float age = (now - state.getSpawnAnimationStartTick()) + partialTick;
            if (age < SPAWN_DROP_DURATION && state.getLastSpawnWhooshTick() < 0) {
                level.playLocalSound(spawnPos.x, spawnPos.y + Math.max(animationYOffset, 2.0F), spawnPos.z,
                        RegistriesInit.VISUAL_NPC_FALL_SOUND.get(), SoundSource.BLOCKS, SPAWN_FALL_SOUND_VOLUME, SPAWN_FALL_SOUND_PITCH, false);
                state.setLastSpawnWhooshTick(now);
            }
        }
        if (spawnActive && !state.isSpawnLandSoundPlayed() && now - state.getSpawnAnimationStartTick() >= (long) SPAWN_DROP_DURATION) {
            SoundEvents.SLIME_BLOCK.fallSound().ifPresent(sound ->
                    level.playLocalSound(spawnPos.x, spawnPos.y, spawnPos.z,
                            sound.value(), SoundSource.BLOCKS, SPAWN_BOUNCE_SOUND_VOLUME, SPAWN_BOUNCE_SOUND_PITCH, false));
            state.setSpawnLandSoundPlayed(true);
        }

        float bodyYaw = host.getVisualFacing().toYRot();
        LookTarget lookTarget = calculateLookTarget(level, spawnPos, now, partialTick, bodyYaw);
        float headYaw = state.smoothRenderYaw(lookTarget.yaw());
        float headPitch = state.smoothRenderPitch(lookTarget.pitch());

        BlockPos shopPos = host.getVisualShopPos();
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        BlockPos npcBlockPos = BlockPos.containing(spawnPos.x, spawnPos.y + animationYOffset, spawnPos.z);
        int packedLight = LightCoordsUtil.getLightCoords(level, npcBlockPos);

        if (settings.usePlayerSkin()) {
            RemotePlayer player = state.getOrCreateRenderPlayer(level, settings.playerSkinName());
            if (player == null) {
                return;
            }
            extractEntityState(level, player, dispatcher, settings, spawnPos, shopPos, renderState,
                    animationYOffset, bodyYaw, headYaw, headPitch, now, partialTick, packedLight);
        } else {
            Villager villager = state.getOrCreateRenderVillager(level);
            VillagerData data = villager.getVillagerData()
                    .withProfession(BuiltInRegistries.VILLAGER_PROFESSION.wrapAsHolder(settings.profession().toVillagerProfession()));
            villager.setVillagerData(data);
            extractEntityState(level, villager, dispatcher, settings, spawnPos, shopPos, renderState,
                    animationYOffset, bodyYaw, headYaw, headPitch, now, partialTick, packedLight);
        }
    }

    public static void submit(SingleOfferShopRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.npcRenderState != null) {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            dispatcher.submit(state.npcRenderState, cameraState, state.npcX, state.npcY, state.npcZ, poseStack, collector);
        }
    }

    private static void extractEntityState(Level level, LivingEntity entity, EntityRenderDispatcher dispatcher, VillagerSettings settings,
            Vec3 spawnPos, BlockPos shopPos, SingleOfferShopRenderState renderState, float animationYOffset, float bodyYaw, float headYaw,
            float headPitch, long now, float partialTick, int packedLight) {
        entity.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        entity.xo = spawnPos.x;
        entity.yo = spawnPos.y;
        entity.zo = spawnPos.z;
        entity.setYRot(bodyYaw);
        entity.yBodyRot = bodyYaw;
        entity.yBodyRotO = bodyYaw;
        entity.setYHeadRot(headYaw);
        entity.yHeadRot = headYaw;
        entity.yHeadRotO = headYaw;
        entity.setXRot(headPitch);
        entity.xRotO = headPitch;
        entity.tickCount = (int) now;
        if (!settings.npcName().isBlank()) {
            entity.setCustomName(Component.literal(settings.npcName()));
            entity.setCustomNameVisible(isLocalPlayerLookingAt(level, entity, partialTick, animationYOffset));
        } else {
            entity.setCustomNameVisible(false);
            entity.setCustomName(null);
        }

        EntityRenderState entityRenderState = dispatcher.extractEntity(entity, partialTick);
        entityRenderState.shadowRadius = 0.0F;
        entityRenderState.lightCoords = packedLight;
        renderState.npcRenderState = entityRenderState;
        renderState.npcX = spawnPos.x - shopPos.getX();
        renderState.npcY = spawnPos.y - shopPos.getY() + animationYOffset;
        renderState.npcZ = spawnPos.z - shopPos.getZ();
    }

    private static void processAnimationEvents(IVisualShopNPC host, VillagerSettings settings, ShopNpcAnimationState state,
            Supplier<VisualNpcPlacement> placementSupplier, Level level, long now) {
        int currentNonce = host.getVisualAnimationNonce();
        if (!state.isAnimationNonceInitialized()) {
            state.setLastAnimationNonce(currentNonce);
            return;
        }

        if (state.getLastAnimationNonce() == currentNonce) {
            return;
        }

        byte event = host.getVisualAnimationEvent();
        if (event == VisualNpcAnimationEvent.NONE) {
            state.setLastAnimationNonce(currentNonce);
            return;
        }

        VisualNpcPlacement placement = placementSupplier.get();
        if (!placement.canSpawn()) {
            return;
        }

        state.setLastAnimationNonce(currentNonce);

        if (event == VisualNpcAnimationEvent.SPAWN && settings.npcEnabled()) {
            state.startSpawn(now);
            return;
        }

        if (event == VisualNpcAnimationEvent.DESPAWN) {
            state.startDespawn(now);
            spawnPuff(level, placement.spawnPos());
            level.playLocalSound(placement.spawnPos().x, placement.spawnPos().y + 0.6D, placement.spawnPos().z,
                    SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.BLOCKS, 0.8F, 1.15F, false);
        }
    }

    private static void processPurchaseEffects(IVisualShopNPC host, VillagerSettings settings, ShopNpcAnimationState state,
            Supplier<VisualNpcPlacement> placementSupplier, Level level, long now) {
        int currentCounter = host.getVisualPurchaseCounter();
        if (!state.isPurchaseCounterInitialized()) {
            state.setLastPurchaseCounter(currentCounter);
            return;
        }

        if (currentCounter <= state.getLastPurchaseCounter()) {
            return;
        }

        VisualNpcPlacement placement = placementSupplier.get();
        if (placement.canSpawn() && settings.npcEnabled()) {
            if (settings.purchaseParticlesEnabled()) {
                for (int i = 0; i < 10; i++) {
                    double angle = (Math.PI * 2.0D * i / 10.0D) + level.getRandom().nextDouble() * 0.45D;
                    double radius = 0.62D + level.getRandom().nextDouble() * 0.24D;
                    double px = placement.spawnPos().x + Math.cos(angle) * radius;
                    double pz = placement.spawnPos().z + Math.sin(angle) * radius;
                    double py = placement.spawnPos().y + 0.25D + level.getRandom().nextDouble() * 1.4D;
                    level.addParticle(
                            ParticleTypes.HAPPY_VILLAGER,
                            px,
                            py,
                            pz,
                            (px - placement.spawnPos().x) * 0.02D,
                            0.03D,
                            (pz - placement.spawnPos().z) * 0.02D
                    );
                }
            }
            if (settings.purchaseSoundsEnabled()) {
                long elapsed = now - state.getLastPurchaseFeedbackTick();
                long cooldown = state.getNextPurchaseSoundCooldownTicks();
                if (elapsed > 35L || (cooldown > 0L && elapsed >= cooldown)) {
                    float pitch = 0.95F + level.getRandom().nextFloat() * 0.20F;
                    level.playLocalSound(placement.spawnPos().x, placement.spawnPos().y + 1.0D, placement.spawnPos().z,
                            SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 0.6F, pitch, false);
                    state.setLastPurchaseFeedbackTick(now);
                    state.setNextPurchaseSoundCooldownTicks(18L + level.getRandom().nextInt(21));
                }
            }
        }

        state.setLastPurchaseCounter(currentCounter);
    }

    private static void processPaymentFeedbackEffects(IVisualShopNPC host, VillagerSettings settings, ShopNpcAnimationState state,
            Supplier<VisualNpcPlacement> placementSupplier, Level level, long now) {
        int currentSuccessCounter = host.getVisualPaymentSuccessCounter();
        int currentFailCounter = host.getVisualPaymentFailCounter();

        if (!state.isPaymentFeedbackCountersInitialized()) {
            state.setPaymentFeedbackCounters(currentSuccessCounter, currentFailCounter);
            return;
        }

        boolean successTriggered = currentSuccessCounter > state.getLastPaymentSuccessCounter();
        boolean failTriggered = currentFailCounter > state.getLastPaymentFailCounter();

        if (!successTriggered && !failTriggered) {
            return;
        }

        VisualNpcPlacement placement = placementSupplier.get();
        if (placement.canSpawn() && settings.npcEnabled() && settings.paymentSlotSoundsEnabled()) {
            if (now - state.getLastPaymentFeedbackTick() > 4L) {
                level.playLocalSound(placement.spawnPos().x, placement.spawnPos().y + 1.0D, placement.spawnPos().z,
                        successTriggered ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_NO,
                        SoundSource.BLOCKS, 0.4F, 1.0F, false);
                state.setLastPaymentFeedbackTick(now);
            }
        }

        state.setPaymentFeedbackCounters(currentSuccessCounter, currentFailCounter);
    }

    private static boolean isLocalPlayerLookingAt(Level level, LivingEntity entity, float partialTick, float animationYOffset) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !entity.isAlive()) {
            return false;
        }

        Entity cameraEntity = mc.getCameraEntity() != null ? mc.getCameraEntity() : player;
        Vec3 eye = cameraEntity.getEyePosition(partialTick);
        Vec3 look = cameraEntity.getViewVector(partialTick);
        double reach = player.entityInteractionRange();
        AABB box = entity.getBoundingBox().move(0.0D, animationYOffset, 0.0D);
        Optional<Vec3> npcHit = box.clip(eye, eye.add(look.x * reach, look.y * reach, look.z * reach));
        if (npcHit.isEmpty()) {
            return false;
        }

        Vec3 hitPoint = npcHit.get();
        BlockHitResult blockHit = level.clip(new ClipContext(eye, hitPoint, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, cameraEntity));
        return blockHit.getType() == HitResult.Type.MISS || blockHit.getLocation().distanceToSqr(eye) >= hitPoint.distanceToSqr(eye);
    }

    private static float calculateAnimationYOffset(ShopNpcAnimationState state, long now, float partialTick, boolean spawnActive, boolean despawnActive) {
        if (spawnActive) {
            float age = (now - state.getSpawnAnimationStartTick()) + partialTick;
            if (age <= SPAWN_DROP_DURATION) {
                float progress = Math.clamp(age / SPAWN_DROP_DURATION, 0.0F, 1.0F);
                float eased = 1.0F - progress * progress * progress;
                return SPAWN_DROP_START_Y * eased;
            }
            float bounceProgress = Math.clamp((age - SPAWN_DROP_DURATION) / SPAWN_BOUNCE_DURATION, 0.0F, 1.0F);
            return Mth.sin((1.0F - bounceProgress) * (float) Math.PI) * 0.16F;
        }

        if (despawnActive) {
            float age = (now - state.getDespawnAnimationStartTick()) + partialTick;
            float progress = Math.clamp(age / DESPAWN_DURATION, 0.0F, 1.0F);
            return progress * 0.5F;
        }

        return 0.0F;
    }

    private static LookTarget calculateLookTarget(Level level, Vec3 spawnPos, long now, float partialTick, float bodyYaw) {
        Player bestPlayer = null;
        double bestDistSq = PLAYER_TRACK_RANGE * PLAYER_TRACK_RANGE;
        float bestYaw = bodyYaw;
        float bestPitch = 0.0F;

        for (Player player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }

            double dx = player.getX() - spawnPos.x;
            double dz = player.getZ() - spawnPos.z;
            double dy = player.getEyeY() - (spawnPos.y + 1.42D);
            double distSq = dx * dx + dz * dz + dy * dy;

            if (distSq > bestDistSq) {
                continue;
            }

            float rawYaw = (float) (Mth.atan2(dz, dx) * (180F / Math.PI)) - 90.0F;
            float delta = Mth.wrapDegrees(rawYaw - bodyYaw);

            // Ignore players behind the counter so they do not pull focus away from customers.
            if (Math.abs(delta) > HEAD_YAW_LIMIT + 5.0F) {
                continue;
            }

            bestDistSq = distSq;
            bestPlayer = player;
            bestYaw = bodyYaw + Math.clamp(delta, -HEAD_YAW_LIMIT, HEAD_YAW_LIMIT);

            double horizontal = Math.sqrt(dx * dx + dz * dz);
            bestPitch = Math.clamp(
                    (float) (-(Mth.atan2(dy, horizontal) * (180F / Math.PI))),
                    -24.0F, 20.0F
            );
        }

        if (bestPlayer == null) {
            return new LookTarget(bodyYaw, calculateIdleNodPitch(now, partialTick));
        }

        return new LookTarget(bestYaw, bestPitch);
    }

    private static float calculateIdleNodPitch(long now, float partialTick) {
        float time = now + partialTick;
        float primary = Mth.sin(time * 0.11F) * 2.35F;
        float secondary = Mth.sin(time * 0.037F + 1.3F) * 0.85F;
        return primary + secondary;
    }

    private record LookTarget(float yaw, float pitch) {
    }

    private static void spawnPuff(Level level, Vec3 spawnPos) {
        for (int i = 0; i < 16; i++) {
            level.addParticle(
                    ParticleTypes.CLOUD,
                    spawnPos.x + (level.getRandom().nextDouble() - 0.5D) * 0.8D,
                    spawnPos.y + 0.9D + level.getRandom().nextDouble() * 0.5D,
                    spawnPos.z + (level.getRandom().nextDouble() - 0.5D) * 0.8D,
                    (level.getRandom().nextDouble() - 0.5D) * 0.04D,
                    0.05D,
                    (level.getRandom().nextDouble() - 0.5D) * 0.04D
            );
        }
    }
}
