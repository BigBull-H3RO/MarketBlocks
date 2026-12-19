package de.bigbull.marketblocks.feature.marketplace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.Objects;
import java.util.Optional;

/**
 * Purchase limit configuration for a marketplace offer.
 */
public final class OfferLimit {
    public static final Codec<OfferLimit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("unlimited").forGetter(limit -> Optional.empty()),
            Codec.INT.optionalFieldOf("daily_limit").forGetter(OfferLimit::dailyLimit),
            Codec.INT.optionalFieldOf("stock_limit").forGetter(OfferLimit::stockLimit),
            Codec.INT.optionalFieldOf("restock_seconds").forGetter(OfferLimit::restockSeconds),
            Codec.BOOL.optionalFieldOf("global_daily_limit").forGetter(OfferLimit::globalDailyLimit),
            Codec.INT.optionalFieldOf("restock_amount").forGetter(OfferLimit::restockAmount),
            Codec.BOOL.optionalFieldOf("restock_full").forGetter(OfferLimit::restockFull)
    ).apply(instance, (unlimitedOpt, daily, stock, restock, globalDaily, restockAmount, restockFull) -> {
        boolean hasActiveLimit = daily.filter(value -> value > 0).isPresent()
                || stock.filter(value -> value > 0).isPresent();
        boolean unlimited = unlimitedOpt.orElse(!hasActiveLimit);
        return new OfferLimit(
                unlimited,
                daily.orElse(null),
                stock.orElse(null),
                restock.orElse(null),
                globalDaily.orElse(null),
                restockAmount.orElse(null),
                restockFull.orElse(null)
        );
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, OfferLimit> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public OfferLimit decode(RegistryFriendlyByteBuf buf) {
            boolean unlimited = buf.readBoolean();
            Integer daily = buf.readBoolean() ? buf.readInt() : null;
            Integer stock = buf.readBoolean() ? buf.readInt() : null;
            Integer restock = buf.readBoolean() ? buf.readInt() : null;
            Boolean globalDaily = buf.readBoolean() ? buf.readBoolean() : null;
            Integer restockAmount = buf.readBoolean() ? buf.readInt() : null;
            Boolean restockFull = buf.readBoolean() ? buf.readBoolean() : null;
            return new OfferLimit(unlimited, daily, stock, restock, globalDaily, restockAmount, restockFull);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, OfferLimit value) {
            buf.writeBoolean(value.isUnlimited());
            buf.writeBoolean(value.dailyLimit().isPresent());
            value.dailyLimit().ifPresent(buf::writeInt);
            buf.writeBoolean(value.stockLimit().isPresent());
            value.stockLimit().ifPresent(buf::writeInt);
            buf.writeBoolean(value.restockSeconds().isPresent());
            value.restockSeconds().ifPresent(buf::writeInt);
            buf.writeBoolean(value.globalDailyLimit().isPresent());
            value.globalDailyLimit().ifPresent(buf::writeBoolean);
            buf.writeBoolean(value.restockAmount().isPresent());
            value.restockAmount().ifPresent(buf::writeInt);
            buf.writeBoolean(value.restockFull().isPresent());
            value.restockFull().ifPresent(buf::writeBoolean);
        }
    };

    private final boolean unlimited;
    private final Optional<Integer> dailyLimit;
    private final Optional<Integer> stockLimit;
    private final Optional<Integer> restockSeconds;
    private final Optional<Boolean> globalDailyLimit;
    private final Optional<Integer> restockAmount;
    private final Optional<Boolean> restockFull;

    public OfferLimit(boolean unlimited, Integer dailyLimit, Integer stockLimit, Integer restockSeconds) {
        this(unlimited, dailyLimit, stockLimit, restockSeconds, null, null, null);
    }

    public OfferLimit(boolean unlimited, Integer dailyLimit, Integer stockLimit, Integer restockSeconds,
            Boolean globalDailyLimit) {
        this(unlimited, dailyLimit, stockLimit, restockSeconds, globalDailyLimit, null, null);
    }

    public OfferLimit(boolean unlimited, Integer dailyLimit, Integer stockLimit, Integer restockSeconds,
            Boolean globalDailyLimit, Integer restockAmount, Boolean restockFull) {
        if (unlimited) {
            this.unlimited = true;
            this.dailyLimit = Optional.empty();
            this.stockLimit = Optional.empty();
            this.restockSeconds = Optional.empty();
            this.globalDailyLimit = Optional.empty();
            this.restockAmount = Optional.empty();
            this.restockFull = Optional.empty();
            return;
        }
        this.dailyLimit = Optional.ofNullable(dailyLimit).filter(value -> value > 0);
        this.stockLimit = Optional.ofNullable(stockLimit).filter(value -> value > 0);
        this.unlimited = this.dailyLimit.isEmpty() && this.stockLimit.isEmpty();
        if (this.unlimited) {
            this.restockSeconds = Optional.empty();
            this.globalDailyLimit = Optional.empty();
            this.restockAmount = Optional.empty();
            this.restockFull = Optional.empty();
            return;
        }
        this.restockSeconds = this.stockLimit.isPresent()
                ? Optional.ofNullable(restockSeconds).filter(value -> value > 0)
                : Optional.empty();
        this.globalDailyLimit = this.dailyLimit.isPresent()
                ? Optional.ofNullable(globalDailyLimit)
                : Optional.empty();
        boolean full = this.stockLimit.isPresent() && this.restockSeconds.isPresent() && Boolean.TRUE.equals(restockFull);
        this.restockFull = full ? Optional.of(true) : Optional.empty();
        this.restockAmount = (this.stockLimit.isPresent() && this.restockSeconds.isPresent() && !full)
                ? Optional.ofNullable(restockAmount).filter(value -> value > 0)
                : Optional.empty();
    }

    public static OfferLimit unlimited() {
        return new OfferLimit(true, null, null, null, null, null, null);
    }

    public boolean isUnlimited() {
        return unlimited;
    }

    public Optional<Integer> dailyLimit() {
        return dailyLimit;
    }

    public Optional<Integer> stockLimit() {
        return stockLimit;
    }

    public Optional<Integer> restockSeconds() {
        return restockSeconds;
    }

    public Optional<Boolean> globalDailyLimit() {
        return globalDailyLimit;
    }

    public boolean isGlobalDailyLimit() {
        return globalDailyLimit.orElse(false);
    }

    public Optional<Integer> restockAmount() {
        return restockAmount;
    }

    public int effectiveRestockAmount() {
        return restockAmount.orElse(1);
    }

    public Optional<Boolean> restockFull() {
        return restockFull;
    }

    public boolean isRestockFull() {
        return restockFull.orElse(false);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof OfferLimit other)) {
            return false;
        }
        return unlimited == other.unlimited
                && Objects.equals(dailyLimit, other.dailyLimit)
                && Objects.equals(stockLimit, other.stockLimit)
                && Objects.equals(restockSeconds, other.restockSeconds)
                && Objects.equals(globalDailyLimit, other.globalDailyLimit)
                && Objects.equals(restockAmount, other.restockAmount)
                && Objects.equals(restockFull, other.restockFull);
    }

    @Override
    public int hashCode() {
        return Objects.hash(unlimited, dailyLimit, stockLimit, restockSeconds, globalDailyLimit, restockAmount, restockFull);
    }

    @Override
    public String toString() {
        return "OfferLimit{" +
                "unlimited=" + unlimited +
                ", dailyLimit=" + dailyLimit.orElse(null) +
                ", stockLimit=" + stockLimit.orElse(null) +
                ", restockSeconds=" + restockSeconds.orElse(null) +
                ", globalDailyLimit=" + globalDailyLimit.orElse(null) +
                ", restockAmount=" + restockAmount.orElse(null) +
                ", restockFull=" + restockFull.orElse(null) +
                '}';
    }
}
