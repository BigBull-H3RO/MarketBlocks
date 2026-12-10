package de.bigbull.marketblocks.feature.visual.npc;

import com.mojang.authlib.GameProfile;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client-only runtime state for BER-based visual NPC animations.
 */
public class ShopNpcAnimationState {
    private static final AtomicInteger NEXT_DUMMY_ID = new AtomicInteger(-1000);

    private static int getNextDummyId() {
        int id = NEXT_DUMMY_ID.decrementAndGet();
        if (id == 0) {
            id = NEXT_DUMMY_ID.decrementAndGet();
        }
        return id;
    }

    private static final float YAW_SMOOTH_SPEED = 3.7F;
    private static final float PITCH_SMOOTH_SPEED = 3.1F;

    private int lastAnimationNonce = -1;
    private boolean animationNonceInitialized = false;
    private long spawnAnimationStartTick = -1L;
    private long despawnAnimationStartTick = -1L;
    private int lastPurchaseCounter = 0;
    private boolean purchaseCounterInitialized = false;
    private int lastPaymentSuccessCounter = 0;
    private int lastPaymentFailCounter = 0;
    private boolean paymentFeedbackCountersInitialized = false;
    private boolean spawnLandSoundPlayed = false;
    private long lastSpawnWhooshTick = -1L;
    private long lastPurchaseFeedbackTick = -1L;
    private long nextPurchaseSoundCooldownTicks = 0L;
    private long lastPaymentFeedbackTick = -1L;
    private float smoothedYaw = 180.0F;
    private boolean yawInitialized = false;
    private long lastYawSmoothMs = 0L;
    private float smoothedPitch = 0.0F;
    private boolean pitchInitialized = false;
    private long lastPitchSmoothMs = 0L;
    private Villager cachedRenderVillager;
    private RemotePlayer cachedRenderPlayer;
    private String lastPlayerSkinInput;

    public int getLastAnimationNonce() {
        return lastAnimationNonce;
    }

    public void setLastAnimationNonce(int lastAnimationNonce) {
        this.lastAnimationNonce = lastAnimationNonce;
        this.animationNonceInitialized = true;
    }

    public boolean isAnimationNonceInitialized() {
        return animationNonceInitialized;
    }

    public long getSpawnAnimationStartTick() {
        return spawnAnimationStartTick;
    }

    public void startSpawn(long tick) {
        this.spawnAnimationStartTick = tick;
        this.spawnLandSoundPlayed = false;
        this.lastSpawnWhooshTick = -1L;
    }

    public long getDespawnAnimationStartTick() {
        return despawnAnimationStartTick;
    }

    public void startDespawn(long tick) {
        this.despawnAnimationStartTick = tick;
    }

    public int getLastPurchaseCounter() {
        return lastPurchaseCounter;
    }

    public void setLastPurchaseCounter(int lastPurchaseCounter) {
        this.lastPurchaseCounter = lastPurchaseCounter;
        this.purchaseCounterInitialized = true;
    }

    public boolean isPurchaseCounterInitialized() {
        return purchaseCounterInitialized;
    }

    public int getLastPaymentSuccessCounter() {
        return lastPaymentSuccessCounter;
    }

    public int getLastPaymentFailCounter() {
        return lastPaymentFailCounter;
    }

    public void setPaymentFeedbackCounters(int successCounter, int failCounter) {
        this.lastPaymentSuccessCounter = successCounter;
        this.lastPaymentFailCounter = failCounter;
        this.paymentFeedbackCountersInitialized = true;
    }

    public boolean isPaymentFeedbackCountersInitialized() {
        return paymentFeedbackCountersInitialized;
    }

    public long getLastPurchaseFeedbackTick() {
        return lastPurchaseFeedbackTick;
    }

    public void setLastPurchaseFeedbackTick(long lastPurchaseFeedbackTick) {
        this.lastPurchaseFeedbackTick = lastPurchaseFeedbackTick;
    }

    public long getNextPurchaseSoundCooldownTicks() {
        return nextPurchaseSoundCooldownTicks;
    }

    public void setNextPurchaseSoundCooldownTicks(long nextPurchaseSoundCooldownTicks) {
        this.nextPurchaseSoundCooldownTicks = nextPurchaseSoundCooldownTicks;
    }

    public long getLastPaymentFeedbackTick() {
        return lastPaymentFeedbackTick;
    }

    public void setLastPaymentFeedbackTick(long lastPaymentFeedbackTick) {
        this.lastPaymentFeedbackTick = lastPaymentFeedbackTick;
    }

    public boolean isSpawnLandSoundPlayed() {
        return spawnLandSoundPlayed;
    }

    public void setSpawnLandSoundPlayed(boolean spawnLandSoundPlayed) {
        this.spawnLandSoundPlayed = spawnLandSoundPlayed;
    }

    public long getLastSpawnWhooshTick() {
        return lastSpawnWhooshTick;
    }

    public void setLastSpawnWhooshTick(long lastSpawnWhooshTick) {
        this.lastSpawnWhooshTick = lastSpawnWhooshTick;
    }

    public float smoothRenderYaw(float targetYaw) {
        long nowMs = Util.getMillis();
        if (!yawInitialized) {
            smoothedYaw = targetYaw;
            yawInitialized = true;
            lastYawSmoothMs = nowMs;
            return smoothedYaw;
        }

        float dtSeconds = Math.min(0.1F, Math.max(0.0F, (nowMs - lastYawSmoothMs) / 1000.0F));
        lastYawSmoothMs = nowMs;
        float alpha = 1.0F - (float) Math.exp(-YAW_SMOOTH_SPEED * dtSeconds);
        smoothedYaw = Mth.rotLerp(alpha, smoothedYaw, targetYaw);
        return smoothedYaw;
    }

    public float smoothRenderPitch(float targetPitch) {
        long nowMs = Util.getMillis();
        if (!pitchInitialized) {
            smoothedPitch = targetPitch;
            pitchInitialized = true;
            lastPitchSmoothMs = nowMs;
            return smoothedPitch;
        }

        float dtSeconds = Math.min(0.1F, Math.max(0.0F, (nowMs - lastPitchSmoothMs) / 1000.0F));
        lastPitchSmoothMs = nowMs;
        float alpha = 1.0F - (float) Math.exp(-PITCH_SMOOTH_SPEED * dtSeconds);
        smoothedPitch = Mth.lerp(alpha, smoothedPitch, targetPitch);
        return smoothedPitch;
    }

    public Villager getOrCreateRenderVillager(Level level) {
        if (cachedRenderVillager == null || cachedRenderVillager.level() != level) {
            cachedRenderVillager = new Villager(EntityTypes.VILLAGER, level);
            cachedRenderVillager.setId(getNextDummyId());
            cachedRenderVillager.noPhysics = true;
        }
        return cachedRenderVillager;
    }

    public RemotePlayer getOrCreateRenderPlayer(Level level, String input) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return null;
        }
        String skinInput = input == null ? "" : input.trim();
        if (cachedRenderPlayer == null || cachedRenderPlayer.level() != level || !skinInput.equals(lastPlayerSkinInput)) {
            lastPlayerSkinInput = skinInput;

            if (skinInput.isEmpty()) {
                this.cachedRenderPlayer = createCustomSkinPlayer(clientLevel, new GameProfile(Util.NIL_UUID, ""));
                return cachedRenderPlayer;
            }

            GameProfile profile = null;
            UUID parsedUuid = parseUuidOrNull(skinInput);

            if (Minecraft.getInstance().getConnection() != null) {
                for (PlayerInfo info : Minecraft.getInstance().getConnection().getOnlinePlayers()) {
                    boolean hasTextures = info.getProfile().properties().containsKey("textures");
                    if (!hasTextures) {
                        continue;
                    }
                    if ((parsedUuid != null && info.getProfile().id().equals(parsedUuid))
                            || skinInput.equalsIgnoreCase(info.getProfile().name())) {
                        profile = info.getProfile();
                        break;
                    }
                }
            }

            if (profile == null) {
                if (parsedUuid != null) {
                    profile = new GameProfile(parsedUuid, "");
                    ResolvableProfile.createUnresolved(parsedUuid)
                            .resolveProfile(Minecraft.getInstance().services().profileResolver())
                            .thenAcceptAsync(filledProfile -> {
                                if (filledProfile != null && skinInput.equals(this.lastPlayerSkinInput) && this.cachedRenderPlayer != null && this.cachedRenderPlayer.level() == level) {
                                    this.cachedRenderPlayer = createCustomSkinPlayer(clientLevel, filledProfile);
                                }
                            }, Minecraft.getInstance());
                } else {
                    profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(skinInput), skinInput);
                    ResolvableProfile.createUnresolved(skinInput)
                            .resolveProfile(Minecraft.getInstance().services().profileResolver())
                            .thenAcceptAsync(filledProfile -> {
                                if (filledProfile != null && skinInput.equals(this.lastPlayerSkinInput) && this.cachedRenderPlayer != null && this.cachedRenderPlayer.level() == level) {
                                    this.cachedRenderPlayer = createCustomSkinPlayer(clientLevel, filledProfile);
                                }
                            }, Minecraft.getInstance());
                }
            }

            this.cachedRenderPlayer = createCustomSkinPlayer(clientLevel, profile);
        }
        return cachedRenderPlayer;
    }

    private static UUID parseUuidOrNull(String value) {
        try {
            if (value.length() == 36) {
                return UUID.fromString(value);
            }
            if (value.length() == 32) {
                String dashed = value.replaceFirst(
                        "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)",
                        "$1-$2-$3-$4-$5");
                return UUID.fromString(dashed);
            }
        } catch (IllegalArgumentException ignored) {
        }
        return null;
    }

    private RemotePlayer createCustomSkinPlayer(ClientLevel level, GameProfile profile) {
        RemotePlayer player = new RemotePlayer(level, profile) {
            @Override
            public PlayerSkin getSkin() {
                return Minecraft.getInstance().getSkinManager().createLookup(this.getGameProfile(), false).get();
            }

            @Override
            public boolean isModelPartShown(PlayerModelPart part) {
                return true;
            }

            @Override
            public boolean isInvisibleTo(Player player) {
                return !this.isCustomNameVisible() || !super.hasCustomName();
            }

            @Override
            public boolean shouldShowName() {
                return super.hasCustomName() && this.isCustomNameVisible();
            }

            @Override
            public boolean hasCustomName() {
                return super.hasCustomName() && this.isCustomNameVisible();
            }

            @Override
            public Component getDisplayName() {
                return super.hasCustomName() ? this.getCustomName() : Component.empty();
            }
        };
        player.setId(getNextDummyId());
        player.noPhysics = true;
        return player;
    }
}
