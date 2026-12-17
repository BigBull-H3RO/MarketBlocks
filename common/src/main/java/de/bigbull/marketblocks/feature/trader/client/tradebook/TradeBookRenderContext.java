package de.bigbull.marketblocks.feature.trader.client.tradebook;

import de.bigbull.marketblocks.feature.trader.network.TradeBookOpenPacket.ShopOfferData;
import net.minecraft.client.gui.Font;

import java.util.List;
import java.util.Map;

/**
 * Per-frame rendering context shared across Trade Book page elements.
 */
public class TradeBookRenderContext {
    private final Font font;
    private final Map<String, ShopOfferData> offers;
    private final List<Runnable> tooltipRenderers;
    private final List<InteractiveZone> activeZones;
    private final long elapsedSeconds;
    private Object nextHoveredObject;

    public TradeBookRenderContext(Font font, Map<String, ShopOfferData> offers, List<Runnable> tooltipRenderers,
            List<InteractiveZone> activeZones, long elapsedSeconds) {
        this.font = font;
        this.offers = offers;
        this.tooltipRenderers = tooltipRenderers;
        this.activeZones = activeZones;
        this.elapsedSeconds = Math.max(0L, elapsedSeconds);
    }

    public Font getFont() {
        return font;
    }

    public Map<String, ShopOfferData> getOffers() {
        return offers;
    }

    public long getElapsedSeconds() {
        return elapsedSeconds;
    }

    public void addTooltip(Runnable tooltipRenderer) {
        this.tooltipRenderers.add(tooltipRenderer);
    }

    public void addActiveZone(InteractiveZone zone) {
        this.activeZones.add(zone);
    }

    public Object getNextHoveredObject() {
        return nextHoveredObject;
    }

    public void setNextHoveredObject(Object nextHoveredObject) {
        this.nextHoveredObject = nextHoveredObject;
    }
}
