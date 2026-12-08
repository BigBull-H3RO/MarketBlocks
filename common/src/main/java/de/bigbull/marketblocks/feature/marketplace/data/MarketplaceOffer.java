package de.bigbull.marketblocks.feature.marketplace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Represents a single trade offer within the marketplace.
 */
public final class MarketplaceOffer {
    public static final Codec<MarketplaceOffer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("id").forGetter(offer -> Optional.of(offer.id)),
            ItemStack.CODEC.fieldOf("result").forGetter(MarketplaceOffer::result),
            ItemStack.CODEC.listOf().fieldOf("payments").forGetter(MarketplaceOffer::paymentsForSerialization),
            OfferLimit.CODEC.fieldOf("limits").orElse(OfferLimit.unlimited()).forGetter(MarketplaceOffer::limits),
            DemandPricing.CODEC.fieldOf("pricing").orElse(DemandPricing.disabled()).forGetter(MarketplaceOffer::pricing),
            MarketplaceOfferRuntimeState.CODEC.optionalFieldOf("runtime_state", MarketplaceOfferRuntimeState.empty()).forGetter(MarketplaceOffer::runtimeState)
    ).apply(instance, (idOpt, result, payments, limits, pricing, runtimeState) -> new MarketplaceOffer(
            idOpt.orElse(null),
            result,
            payments,
            limits,
            pricing,
            runtimeState
    )));

    private final UUID id;
    private final ItemStack result;
    private final List<ItemStack> payments;
    private OfferLimit limits;
    private DemandPricing pricing;
    private MarketplaceOfferRuntimeState runtimeState;

    public MarketplaceOffer(UUID id, ItemStack result, List<ItemStack> payments, OfferLimit limits, DemandPricing pricing) {
        this(id, result, payments, limits, pricing, MarketplaceOfferRuntimeState.empty());
    }

    public MarketplaceOffer(UUID id, ItemStack result, List<ItemStack> payments, OfferLimit limits, DemandPricing pricing, MarketplaceOfferRuntimeState runtimeState) {
        this.id = id == null ? UUID.randomUUID() : id;
        this.result = sanitiseStack(result);
        this.payments = new ArrayList<>(2);
        if (payments != null) {
            for (int i = 0; i < Math.min(2, payments.size()); i++) {
                this.payments.add(sanitiseStack(payments.get(i)));
            }
        }
        while (this.payments.size() < 2) {
            this.payments.add(ItemStack.EMPTY);
        }
        this.limits = limits == null ? OfferLimit.unlimited() : limits;
        this.pricing = pricing == null ? DemandPricing.disabled() : pricing;
        this.runtimeState = runtimeState == null ? MarketplaceOfferRuntimeState.empty() : runtimeState;
    }

    private static ItemStack sanitiseStack(ItemStack stack) {
        return stack == null ? ItemStack.EMPTY : stack.copy();
    }

    public UUID id() {
        return id;
    }

    public ItemStack result() {
        return result.copy();
    }

    private List<ItemStack> paymentsForSerialization() {
        return payments.stream()
                .filter(stack -> !stack.isEmpty())
                .map(ItemStack::copy)
                .toList();
    }

    public List<ItemStack> originalPayments() {
        return payments.stream().map(ItemStack::copy).toList();
    }

    public List<ItemStack> effectivePayments() {
        double multiplier = currentPriceMultiplier();
        List<ItemStack> effective = new ArrayList<>(payments.size());
        for (ItemStack payment : payments) {
            if (payment.isEmpty()) {
                effective.add(ItemStack.EMPTY);
                continue;
            }
            ItemStack adjusted = payment.copy();
            int scaled = MarketplaceRuntimeMath.scalePaymentCount(payment.getCount(), multiplier);
            adjusted.setCount(Math.min(payment.getMaxStackSize(), scaled));
            effective.add(adjusted);
        }
        return Collections.unmodifiableList(effective);
    }

    public double currentPriceMultiplier() {
        if (runtimeState.isSaleActive() && runtimeState.salePercent().isPresent()) {
            return MarketplaceRuntimeMath.computeSaleMultiplier(runtimeState.salePercent().get());
        }
        if (!pricing.enabled()) {
            return 1.0d;
        }
        if (runtimeState.lockedMultiplier().isPresent()) {
            double locked = runtimeState.lockedMultiplier().get();
            return Math.max(pricing.minMultiplier(), Math.min(pricing.maxMultiplier(), locked));
        }
        return MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(pricing, runtimeState.temperature(), null);
    }

    public OfferLimit limits() {
        return limits;
    }

    public DemandPricing pricing() {
        return pricing;
    }

    public MarketplaceOfferRuntimeState runtimeState() {
        return runtimeState;
    }

    public void setLimits(OfferLimit limits) {
        this.limits = limits == null ? OfferLimit.unlimited() : limits;
    }

    public void setPricing(DemandPricing pricing) {
        this.pricing = pricing == null ? DemandPricing.disabled() : pricing;
    }

    public void setRuntimeState(MarketplaceOfferRuntimeState runtimeState) {
        this.runtimeState = runtimeState == null ? MarketplaceOfferRuntimeState.empty() : runtimeState;
    }

    public DataResult<Void> validate() {
        if (result.isEmpty()) {
            return DataResult.error(() -> "A marketplace offer must have a result item");
        }
        if (payments.stream().allMatch(ItemStack::isEmpty)) {
            return DataResult.error(() -> "A marketplace offer must have at least one payment item");
        }
        return DataResult.success(null);
    }

    public MarketplaceOffer copy() {
        return new MarketplaceOffer(id, result, payments, limits, pricing, runtimeState);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MarketplaceOffer other)) {
            return false;
        }
        return Objects.equals(id, other.id)
                && ItemStack.matches(result, other.result)
                && comparePayments(other)
                && Objects.equals(limits, other.limits)
                && Objects.equals(pricing, other.pricing)
                && Objects.equals(runtimeState, other.runtimeState);
    }

    private boolean comparePayments(MarketplaceOffer other) {
        if (payments.size() != other.payments.size()) {
            return false;
        }
        for (int i = 0; i < payments.size(); i++) {
            if (!ItemStack.matches(payments.get(i), other.payments.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int resultHash = Objects.hash(id, limits, pricing, runtimeState);
        resultHash = 31 * resultHash + stackHashIncludingCount(result);
        for (ItemStack payment : payments) {
            resultHash = 31 * resultHash + stackHashIncludingCount(payment);
        }
        return resultHash;
    }

    private static int stackHashIncludingCount(ItemStack stack) {
        return 31 * ItemStack.hashItemAndComponents(stack) + stack.getCount();
    }
}
