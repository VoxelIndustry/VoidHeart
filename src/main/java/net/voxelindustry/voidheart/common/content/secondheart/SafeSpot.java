package net.voxelindustry.voidheart.common.content.secondheart;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Where a second heart reforms its player, or a back portal lands one: right where they died, unless that spot would kill them again; then the last safe
 * ground, then the nearest ground round the spot, under a ceiling such as the Nether's the column below its roof, and only then the top of the world over
 * it, which under a ceiling is its roof.
 */
public final class SafeSpot
{
    /** How far down a death spot may look for ground before it counts as over the void. */
    public static final int GROUND_SEARCH = 24;
    /** How far round an unsafe spot, across and up or down, to look for ground to stand on before falling back further. */
    public static final int NEARBY_ACROSS = 8;
    public static final int NEARBY_UP_DOWN = 8;

    private SafeSpot()
    {
    }

    /**
     * What makes a spot deadly, worked out by the caller from the world.
     *
     * @param belowWorld below the dimension's floor
     * @param inLava     lava at the feet or the body
     * @param inWall     the body overlaps blocks
     * @param overVoid   no ground within {@link #GROUND_SEARCH} blocks below
     */
    public record Hazards(boolean belowWorld, boolean inLava, boolean inWall, boolean overVoid)
    {
        public static final Hazards NONE = new Hazards(false, false, false, false);

        public boolean safe()
        {
            return !belowWorld && !inLava && !inWall && !overVoid;
        }
    }

    /**
     * @param lastSafe    where the player last stood on safe ground, if known
     * @param lastHazards what makes that ground deadly now, since the world may have changed since
     * @param fallback    where to go when neither is safe, such as the top of the world at the death spot
     */
    public static Vec3 choose(Vec3 death, Hazards hazards, @Nullable Vec3 lastSafe, Hazards lastHazards, Vec3 fallback)
    {
        return choose(death, hazards, lastSafe, lastHazards, () -> fallback);
    }

    /** As above, working out the fallback only when it is needed, since finding one searches the world. */
    public static Vec3 choose(Vec3 death, Hazards hazards, @Nullable Vec3 lastSafe, Hazards lastHazards, Supplier<Vec3> fallback)
    {
        if (hazards.safe())
            return death;
        if (lastSafe != null && lastHazards.safe())
            return lastSafe;
        return fallback.get();
    }

    /**
     * The block offsets round an unsafe spot to try in turn for ground to stand on, nearest first, level with it before above or below at the same
     * distance.
     */
    public static List<int[]> nearby()
    {
        var offsets = new ArrayList<int[]>();
        for (int dx = -NEARBY_ACROSS; dx <= NEARBY_ACROSS; dx++)
            for (int dz = -NEARBY_ACROSS; dz <= NEARBY_ACROSS; dz++)
                for (int dy = -NEARBY_UP_DOWN; dy <= NEARBY_UP_DOWN; dy++)
                    offsets.add(new int[]{dx, dy, dz});
        offsets.sort(Comparator.<int[]>comparingInt(o -> o[0] * o[0] + o[1] * o[1] + o[2] * o[2]).thenComparingInt(o -> Math.abs(o[1])));
        return List.copyOf(offsets);
    }

    /**
     * The heights of a column to try in turn under a ceiling, nearest the spot first and below before above at the same distance, from {@code lowest} to
     * {@code highest}, which the caller keeps under the ceiling so its roof is never among them.
     */
    public static List<Integer> column(int from, int lowest, int highest)
    {
        var heights = new ArrayList<Integer>();
        for (int distance = 0; from - distance >= lowest || from + distance <= highest; distance++)
        {
            if (from - distance >= lowest && from - distance <= highest)
                heights.add(from - distance);
            if (distance > 0 && from + distance <= highest && from + distance >= lowest)
                heights.add(from + distance);
        }
        return heights;
    }

    /**
     * @return whether a spot the player stands on can be remembered as safe
     */
    public static boolean remember(boolean onGround, boolean inFluid, Hazards hazards)
    {
        return onGround && !inFluid && hazards.safe();
    }
}
