package de.bigbull.marketblocks.feature.marketplace.data;

import net.minecraft.core.GlobalPos;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side cache for synced marketplace data and offer states.
 */
public final class MarketplaceClientState {
    private static MarketplaceData data = MarketplaceData.empty();
    private static Map<UUID, MarketplaceOfferViewState> offerViewStates = Collections.emptyMap();
    private static Set<GlobalPos> linkedBlocks = Collections.emptySet();
    private static long lastSyncTimeMillis;
    private static boolean lastEditMode = false;

    private MarketplaceClientState() {
    }

    public static void apply(MarketplaceData newData, Map<UUID, MarketplaceOfferViewState> newOfferViewStates) {
        data = newData == null ? MarketplaceData.empty() : newData;
        offerViewStates = newOfferViewStates == null ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(newOfferViewStates));
        lastSyncTimeMillis = System.currentTimeMillis();
    }

    public static void setLinkedBlocks(Collection<GlobalPos> blocks) {
        linkedBlocks = blocks == null || blocks.isEmpty() ? Collections.emptySet() : Set.copyOf(blocks);
    }

    public static boolean isLinked(GlobalPos pos) {
        return pos != null && linkedBlocks.contains(pos);
    }

    public static void reset() {
        data = MarketplaceData.empty();
        offerViewStates = Collections.emptyMap();
        linkedBlocks = Collections.emptySet();
        lastSyncTimeMillis = 0L;
        lastEditMode = false;
    }

    public static MarketplaceData data() {
        return data;
    }

    public static MarketplaceOfferViewState offerViewState(UUID offerId) {
        if (offerId == null) {
            return MarketplaceOfferViewState.empty();
        }
        return offerViewStates.getOrDefault(offerId, MarketplaceOfferViewState.empty());
    }

    public static boolean getLastEditMode() {
        return lastEditMode;
    }

    public static void setLastEditMode(boolean mode) {
        lastEditMode = mode;
    }

    public static long lastSyncTimeMillis() {
        return lastSyncTimeMillis;
    }
}
