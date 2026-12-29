package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * The ten seconds in which a bud opens, by its age in ticks: it goes still, its three sepals tear back one after another, the filaments crushed under them
 * spring out ring by ring as its stem draws up, and its eye, shut a beat longer, opens. Pure.
 */
public final class MonstranceOpening
{
    /** When its husk first tears, when its eye opens and when all of it is done. */
    public static final int TEARS = 30, LOOKS = 150, ENDS = 200;

    private static final int SEPAL_AFTER = 9, SEPAL_TAKES = 24;
    private static final int RINGS_FROM = 64, RING_AFTER = 14, RING_TAKES = 18;
    private static final int DRAWS_FROM = 26, DRAWS = 90, LIDS_TAKE = 9;
    /** How far past where it comes to rest what springs goes. */
    private static final float SPRINGS = 1.7F;

    private MonstranceOpening()
    {
    }

    /** When a sepal starts to tear. */
    public static int tearsAt(int sepal)
    {
        return TEARS + sepal * SEPAL_AFTER;
    }

    /** When a ring of filaments springs out. Rings that come with a later stage do as it grows. */
    public static int springsAt(int ring)
    {
        return RINGS_FROM + ring * RING_AFTER;
    }

    /** How far back a sepal is torn, from 0, a little over 1 on its way, to 1. */
    public static float sepal(int sepal, float age)
    {
        return sprung((age - tearsAt(sepal)) / SEPAL_TAKES);
    }

    /** How far out a ring has sprung, likewise. */
    public static float ring(int ring, float age)
    {
        return sprung((age - springsAt(ring)) / RING_TAKES);
    }

    /** How far its stem has drawn up from a bud's. */
    static float drawn(float age)
    {
        return Mth.smoothstep(Math.clamp((age - DRAWS_FROM) / DRAWS, 0, 1));
    }

    /** How far open its lids are. */
    public static float lids(float age)
    {
        return Mth.smoothstep(Math.clamp((age - LOOKS) / LIDS_TAKE, 0, 1));
    }

    /** Quickly most of the way, past it, and back. */
    public static float sprung(float share)
    {
        float left = Math.clamp(share, 0, 1) - 1;
        return 1 + left * left * ((SPRINGS + 1) * left + SPRINGS);
    }
}
