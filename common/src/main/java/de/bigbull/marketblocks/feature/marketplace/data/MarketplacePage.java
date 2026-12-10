package de.bigbull.marketblocks.feature.marketplace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Represents a single page of offers in the marketplace.
 */
public final class MarketplacePage {
    public static final Codec<MarketplacePage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(MarketplacePage::name),
            MarketplaceOffer.CODEC.listOf().fieldOf("offers").orElse(Collections.emptyList()).forGetter(MarketplacePage::offers)
    ).apply(instance, MarketplacePage::new));

    private String name;
    private final List<MarketplaceOffer> offers;

    public MarketplacePage(String name, List<MarketplaceOffer> offers) {
        this.name = name == null ? "" : name;
        List<MarketplaceOffer> offerList = offers == null ? Collections.emptyList() : offers;
        this.offers = offerList.stream()
                .filter(Objects::nonNull)
                .map(MarketplaceOffer::copy)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public String name() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName == null ? "" : newName;
    }

    public List<MarketplaceOffer> offers() {
        return offers.stream().map(MarketplaceOffer::copy).toList();
    }

    List<MarketplaceOffer> internalOffers() {
        return offers;
    }

    public int findOfferIndex(UUID offerId) {
        for (int i = 0; i < offers.size(); i++) {
            if (offers.get(i).id().equals(offerId)) {
                return i;
            }
        }
        return -1;
    }

    public int size() {
        return offers.size();
    }

    public MarketplacePage copy() {
        return new MarketplacePage(name, offers);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MarketplacePage other)) {
            return false;
        }
        return Objects.equals(name, other.name)
                && Objects.equals(offers, other.offers);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, offers);
    }
}
