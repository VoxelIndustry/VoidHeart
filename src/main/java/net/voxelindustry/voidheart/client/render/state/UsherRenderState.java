package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class UsherRenderState extends LivingEntityRenderState
{
    /** The most seated players whose columns one usher draws. */
    public static final int MAX_COLUMNS = 8;

    /** Ticks since it offered the seat it offers now, or below 0 with none. */
    public float offerAge = -1;
    /** Ticks since its rod last struck, or below 0. */
    public float strikeAge = -1;
    /** Ticks since it last seated someone, or below 0. */
    public float seatAge = -1;
    /** Ticks since an offer was last refused, or below 0. */
    public float refusedAge = -1;
    /** Ticks since it last freed those it seated, or below 0. */
    public float freeAge = -1;
    /** What keeps one usher's sway apart from another's. */
    public int seed;

    /** Where its rod points while it offers: its arm's turn, and the rod's lean from upright, in its stooping frame. */
    public float pointYaw;
    public float pointPitch;

    /** Whether a ring is closing, where on the floor from its own feet, how wide, and how far closed from 0 to 1. */
    public boolean offering;
    public float ringX;
    public float ringY;
    public float ringZ;
    public float ringRadius;
    public float ringClosed;

    /** Each seated player's column from its own feet, x, y, z and how tall it stands now, {@link #columnCount} of them. */
    public final float[] columns = new float[MAX_COLUMNS * 4];
    public int columnCount;
}
