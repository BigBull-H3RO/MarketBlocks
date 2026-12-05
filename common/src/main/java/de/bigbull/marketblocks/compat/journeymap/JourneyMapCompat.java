package de.bigbull.marketblocks.compat.journeymap;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Client-safe bridge for optional JourneyMap integration.
 */
public class JourneyMapCompat {
    private static final String PLUGIN_CLASS = "de.bigbull.marketblocks.compat.journeymap.MarketBlocksJourneyMapPlugin";

    private record PluginHandle(Class<?> pluginClass, Object instance) {
    }

    private static PluginHandle resolvePlugin() {
        if (!Services.PLATFORM.isPhysicalClient()
                || !Config.ENABLE_JOURNEYMAP_COMPAT.get()
                || !Services.PLATFORM.isModLoaded("journeymap")) {
            return null;
        }
        try {
            Class<?> pluginClass = Class.forName(PLUGIN_CLASS);
            Object instance = pluginClass.getMethod("getInstance").invoke(null);
            return instance != null ? new PluginHandle(pluginClass, instance) : null;
        } catch (ReflectiveOperationException e) {
            Constants.LOG.debug("Failed to resolve JourneyMap plugin instance", e);
            return null;
        }
    }

    public static boolean createWaypoint(String name, BlockPos pos, String dimensionStr) {
        PluginHandle handle = resolvePlugin();
        if (handle == null) {
            return false;
        }
        try {
            ResourceLocation dimLoc = ResourceLocation.parse(dimensionStr);
            Object result = handle.pluginClass()
                    .getMethod("createWaypoint", String.class, BlockPos.class, ResourceLocation.class)
                    .invoke(handle.instance(), name, pos, dimLoc);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            Constants.LOG.warn("Failed to create JourneyMap waypoint at {}", pos, e);
            return false;
        }
    }

    public static void addShopMarker(SingleOfferShopBlockEntity shop) {
        PluginHandle handle = resolvePlugin();
        if (handle == null) {
            return;
        }
        try {
            handle.pluginClass()
                    .getMethod("addShopMarker", SingleOfferShopBlockEntity.class)
                    .invoke(handle.instance(), shop);
        } catch (Exception e) {
            Constants.LOG.debug("Failed to add JourneyMap shop marker", e);
        }
    }

    public static void removeShopMarker(GlobalPos pos) {
        PluginHandle handle = resolvePlugin();
        if (handle == null) {
            return;
        }
        try {
            handle.pluginClass()
                    .getMethod("removeShopMarker", GlobalPos.class)
                    .invoke(handle.instance(), pos);
        } catch (Exception e) {
            Constants.LOG.debug("Failed to remove JourneyMap shop marker", e);
        }
    }

    public static void updateMarketplaceMarkers(List<GlobalPos> linkedBlocks) {
        PluginHandle handle = resolvePlugin();
        if (handle == null) {
            return;
        }
        try {
            handle.pluginClass()
                    .getMethod("updateMarketplaceMarkers", List.class)
                    .invoke(handle.instance(), linkedBlocks);
        } catch (Exception e) {
            Constants.LOG.debug("Failed to update JourneyMap marketplace markers", e);
        }
    }

    public static void clearMarkers() {
        if (!Services.PLATFORM.isPhysicalClient() || !Services.PLATFORM.isModLoaded("journeymap")) {
            return;
        }
        try {
            Class<?> pluginClass = Class.forName(PLUGIN_CLASS);
            Object instance = pluginClass.getMethod("getInstance").invoke(null);
            if (instance != null) {
                pluginClass.getMethod("clearMarkers").invoke(instance);
            }
        } catch (Exception e) {
            Constants.LOG.debug("Failed to clear JourneyMap markers", e);
        }
    }
}
