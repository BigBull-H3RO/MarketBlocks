package de.bigbull.marketblocks.compat.journeymap;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.JourneyMapPlugin;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@JourneyMapPlugin(apiVersion = "2.0.0")
public class MarketBlocksJourneyMapPlugin implements IClientPlugin {
    private static final ResourceLocation SHOP_ICON =
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/journeymap/singleoffershop.png");
    private static final ResourceLocation MARKETPLACE_ICON =
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/journeymap/marketplace.png");

    private static MarketBlocksJourneyMapPlugin instance;
    private IClientAPI jmApi;
    private final Map<GlobalPos, MarkerOverlay> activeMarkers = new HashMap<>();
    private final List<MarkerOverlay> marketplaceMarkers = new ArrayList<>();

    public MarketBlocksJourneyMapPlugin() {
        instance = this;
    }

    public static MarketBlocksJourneyMapPlugin getInstance() {
        return instance;
    }

    @Override
    public void initialize(IClientAPI jmClientApi) {
        this.jmApi = jmClientApi;
        Constants.LOG.info("MarketBlocks: JourneyMap API initialized.");
    }

    @Override
    public String getModId() {
        return Constants.MOD_ID;
    }

    public boolean createWaypoint(String name, BlockPos pos, ResourceLocation dimension) {
        if (jmApi == null) {
            Constants.LOG.warn("Cannot create waypoint '{}' at {}: JourneyMap API not initialized.", name, pos);
            return false;
        }

        String safeName = (name == null || name.isBlank()) ? "Waypoint" : name;
        try {
            ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, dimension);
            Waypoint waypoint = WaypointFactory.createClientWaypoint(
                    Constants.MOD_ID,
                    pos,
                    safeName,
                    dimKey,
                    true
            );
            waypoint.setColor(0x00D4FF);
            waypoint.setEnabled(true);

            try {
                ResourceLocation icon = safeName.toLowerCase(Locale.ROOT).contains("marketplace")
                        ? MARKETPLACE_ICON
                        : SHOP_ICON;
                waypoint.setIconResourceLoctaion(icon);
                waypoint.setIconTextureSize(16, 16);
            } catch (Exception | LinkageError ignored) {
            }

            jmApi.addWaypoint(Constants.MOD_ID, waypoint);
            Constants.LOG.info("MarketBlocks: Created JourneyMap waypoint '{}' at {} in {}", safeName, pos, dimension);
            return true;
        } catch (Exception e) {
            Constants.LOG.error("Failed to create JourneyMap waypoint '{}' at {}", safeName, pos, e);
            return false;
        }
    }

    public void addShopMarker(SingleOfferShopBlockEntity shop) {
        if (jmApi == null || shop == null || shop.getLevel() == null) {
            return;
        }

        GlobalPos key = GlobalPos.of(shop.getLevel().dimension(), shop.getBlockPos());
        String shopName = shop.getSettingsManager().getGeneralSettings().shopName();
        if (shopName == null || shopName.isEmpty()) {
            shopName = "Shop";
        }

        MarkerOverlay existing = activeMarkers.get(key);
        if (existing != null) {
            if (Objects.equals(existing.getTitle(), shopName)) {
                return;
            }
            jmApi.remove(existing);
            activeMarkers.remove(key);
        }

        try {
            MarkerOverlay marker = createMarker(SHOP_ICON, key, shopName);
            jmApi.show(marker);
            activeMarkers.put(key, marker);
        } catch (Exception e) {
            Constants.LOG.error("Failed to add JourneyMap marker for shop at {}", key, e);
        }
    }

    public void removeShopMarker(GlobalPos pos) {
        if (jmApi == null || pos == null) {
            return;
        }

        MarkerOverlay marker = activeMarkers.remove(pos);
        if (marker != null) {
            jmApi.remove(marker);
        }
    }

    public void updateMarketplaceMarkers(List<GlobalPos> linkedBlocks) {
        if (jmApi == null || linkedBlocks == null) {
            return;
        }

        for (MarkerOverlay marker : marketplaceMarkers) {
            jmApi.remove(marker);
        }
        marketplaceMarkers.clear();

        for (GlobalPos globalPos : linkedBlocks) {
            if (globalPos == null) {
                continue;
            }
            try {
                MarkerOverlay marker = createMarker(MARKETPLACE_ICON, globalPos, "Marketplace");
                jmApi.show(marker);
                marketplaceMarkers.add(marker);
            } catch (Exception e) {
                Constants.LOG.error("Failed to add JourneyMap marker for marketplace at {}", globalPos, e);
            }
        }
    }

    public void clearMarkers() {
        if (jmApi != null) {
            for (MarkerOverlay marker : activeMarkers.values()) {
                jmApi.remove(marker);
            }
            for (MarkerOverlay marker : marketplaceMarkers) {
                jmApi.remove(marker);
            }
        }
        activeMarkers.clear();
        marketplaceMarkers.clear();
    }

    private static MarkerOverlay createMarker(ResourceLocation iconLoc, GlobalPos globalPos, String title) {
        MapImage icon = new MapImage(iconLoc, 16, 16).setDisplayWidth(16).setDisplayHeight(16).centerAnchors();
        MarkerOverlay marker = new MarkerOverlay(Constants.MOD_ID, globalPos.pos(), icon);
        marker.setDimension(globalPos.dimension());
        marker.setTitle(title);
        return marker;
    }
}
