package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.voxelindustry.voidheart.common.content.trawler.AnchorDefence;

public class TrawlAnchorRenderState extends EntityRenderState
{
    public final ItemStackRenderState anchor = new ItemStackRenderState();
    public float turn;
    /** How much of the charge is in, 0 to 1, which sets how far up the filament has climbed. */
    public float charge;
    public float roof;
    /** How far each rib stands, 1 whole and less while it grows back from the floor. */
    public final float[] ribs = new float[AnchorDefence.RIBS];
    public boolean anyRib;
    /** Ticks since the trawler's grapple started down, negative before it does. */
    public float grapple;
    /** Blocks from the anchor's feet up to where the grapple's braid comes from. */
    public float lineTop;
}
