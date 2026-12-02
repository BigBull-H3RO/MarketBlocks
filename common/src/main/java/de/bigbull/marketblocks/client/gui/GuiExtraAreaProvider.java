package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.renderer.Rect2i;

import java.util.List;

/**
 * Implemented by container screens that occupy extra screen areas outside their main bounds.
 */
public interface GuiExtraAreaProvider {
    List<Rect2i> getExtraAreas();
}
