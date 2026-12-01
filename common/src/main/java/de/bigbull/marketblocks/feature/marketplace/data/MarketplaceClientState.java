package de.bigbull.marketblocks.feature.marketplace.data;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client-side cache for synced marketplace data and offer states.
 */
public final class MarketplaceClientState {
    private static MarketplaceData data = MarketplaceData.empty();
    private static Map<UUID, MarketplaceOfferViewState> offerViewStates = Collections.emptyMap();
    private static long lastSyncTimeMillis;
    private static boolean lastEditMode = false;

    private MarketplaceClientState() {
    }

    public static void apply(MarketplaceData newData, Map<UUID, MarketplaceOfferViewState> newOfferViewStates) {
        data = newData == null ? MarketplaceData.empty() : newData;
        offerViewStates = newOfferViewStates == null ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(newOfferViewStates));
        lastSyncTimeMillis = System.currentTimeMillis();
    }

    public static void reset() {
        data = MarketplaceData.empty();
        offerViewStates = Collections.emptyMap();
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
