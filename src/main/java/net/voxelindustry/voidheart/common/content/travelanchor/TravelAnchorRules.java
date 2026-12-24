package net.voxelindustry.voidheart.common.content.travelanchor;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;
import java.util.Set;

/**
 * The rules of the Travel Anchor, kept apart from the game so they can be tested. Every way into the depths is a portal of some kind, and a player
 * entering one stood in it the moment before: so the anchor holds the last place they stood a step clear of where they left from, beside the portal rather
 * than in it, where landing would send them straight back through.
 */
public final class TravelAnchorRules
{
    /** The depths an anchor draws its holder out of. */
    public static final Set<ResourceKey<Level>> DEPTHS = Set.of(VoidDungeons.WORLD_KEY, VoidDaedalus.WORLD_KEY, VoidShores.WORLD_KEY,
            VoidPalatine.WORLD_KEY);

    /** How long the anchor takes to draw its holder home once used, three seconds. */
    public static final int    OPENING_TICKS  = 60;
    /** How long it rests after drawing someone home, a minute. */
    public static final int    COOLDOWN_TICKS = 1200;
    /** How far across from the spot they left from the place it holds must lie. */
    public static final double BESIDE         = 1.5;
    /** How many of the last places stood are remembered while outside the depths, two seconds of them. */
    public static final int    TRAIL          = 40;

    /** How far a player may move in one tick before they were carried off rather than went, faster than any flight. */
    public static final double LEAP           = 10;

    private TravelAnchorRules()
    {
    }

    public static boolean inDepths(ResourceKey<Level> dimension)
    {
        return DEPTHS.contains(dimension);
    }

    /**
     * The place to hold, out of the places last stood, oldest first, the last being where they left from: the latest a step across from it, else the oldest
     * known, else the last itself.
     *
     * @return the index into the trail, or -1 when it is empty
     */
    public static int beside(List<double[]> trail)
    {
        if (trail.isEmpty())
            return -1;
        var last = trail.getLast();
        for (int i = trail.size() - 2; i >= 0; i--)
        {
            double dx = trail.get(i)[0] - last[0];
            double dz = trail.get(i)[2] - last[2];
            if (dx * dx + dz * dz >= BESIDE * BESIDE)
                return i;
        }
        return 0;
    }

    /** Whether going from one place to the next in a tick was a teleport, so that what came before is no part of the way to a portal. */
    public static boolean leapt(double[] from, double[] to)
    {
        double dx = to[0] - from[0];
        double dy = to[1] - from[1];
        double dz = to[2] - from[2];
        return dx * dx + dy * dy + dz * dz > LEAP * LEAP;
    }

    /** How far through its drawing an anchor used {@code elapsed} ticks ago is, from 0 to 1. */
    public static float drawing(int elapsed)
    {
        return Math.clamp(elapsed / (float) OPENING_TICKS, 0, 1);
    }
}
