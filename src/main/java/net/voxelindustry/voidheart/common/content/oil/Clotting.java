package net.voxelindustry.voidheart.common.content.oil;

/**
 * The Clotting Draught's numbers: while it runs, a share of each blow's lost health clots and flows back over a few seconds, the Weeping notwithstanding,
 * at a little corruption a clot, and food heals nothing.
 */
public final class Clotting
{
    public static final int     DRAUGHT_TICKS       = 2 * 60 * 20;
    /** Share of a blow's lost health that clots, by the effect's level; a stronger brew raises the level. */
    public static final float[] SHARE               = { 0.4F, 0.55F, 0.7F };
    public static final int     FLOW_TICKS          = 5 * 20;
    public static final int     CORRUPTION_PER_CLOT = 1;

    private Clotting()
    {
    }

    public static float share(int amplifier)
    {
        return SHARE[Math.clamp(amplifier, 0, SHARE.length - 1)];
    }
}
