package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/** How a Monstrance goes once its wound is shut, by how long ago that was in ticks: its petals drop one by one, then its stem dries, bows and crumbles from the top down. Pure. */
public final class MonstranceWithering
{
    /** When its first petal lets go, how long after it the next does and how long one falls. */
    private static final int FIRST = 20, APART = 14, FALLS = 34;
    /** How long its stem dries, and how long that then takes to crumble. */
    static final int         DRIES = 60, CRUMBLES = 50;
    /** How long its head takes to drop as that begins. */
    static final int         DROPS = 13;
    /** How much further over its neck bows as it dries, in degrees. */
    private static final float BOWS = 46;

    private MonstranceWithering()
    {
    }

    /** Which petal of so many falls as the how manieth: never the next one round. */
    private static int order(int petal, int petals)
    {
        int before = 0;
        for (int other = 0; other < petals; other++)
            if (other * 5 % KindTally.PETALS < petal * 5 % KindTally.PETALS)
                before++;
        return before;
    }

    /** When a petal lets go. */
    static int letsGo(int petal, int petals)
    {
        return FIRST + order(petal, petals) * APART;
    }

    /** How far a petal has fallen, from 0 to 1. */
    public static float fallen(int petal, int petals, float withers)
    {
        return Math.clamp((withers - letsGo(petal, petals)) / FALLS, 0, 1);
    }

    /** When its last petal lies. */
    static int bare(int petals)
    {
        return petals == 0 ? FIRST : FIRST + (petals - 1) * APART + FALLS;
    }

    /** How far its stem has dried, from 0 to 1. */
    public static float dried(int petals, float withers)
    {
        return Math.clamp((withers - bare(petals)) / DRIES, 0, 1);
    }

    /** How much of it has crumbled, from the top. */
    public static float crumbled(int petals, float withers)
    {
        return Math.clamp((withers - bare(petals) - DRIES) / CRUMBLES, 0, 1);
    }

    /** How long ago its neck gave way, for how long its head falls, from 0 to 1. */
    public static float dropped(int petals, float withers)
    {
        return Math.clamp((withers - bare(petals) - DRIES) / DROPS, 0, 1);
    }

    static int ends(int petals)
    {
        return bare(petals) + DRIES + CRUMBLES;
    }

    /** How it stands so far dried. */
    static MonstrancePosture bowed(MonstrancePosture posture, float dried)
    {
        var stem = posture.stem();
        return dried <= 0 ? posture : new MonstrancePosture(new GreatStem(stem.straight(), stem.crook(), stem.bend() + Mth.smoothstep(dried) * BOWS, stem.sunk()), posture.size(), posture.thick());
    }
}
