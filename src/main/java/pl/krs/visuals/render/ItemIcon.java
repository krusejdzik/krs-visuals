package pl.krs.visuals.render;

import net.minecraft.client.render.item.KeyedItemRenderState;

/** An icon that waits to be painted together with the others, and its place in the picture of icons; stale when an older one stands there. See mixin/ItemIconsMixin. */
public record ItemIcon(KeyedItemRenderState state, int x, int y, int size, boolean stale) {}
