package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Where a breach over water has dry land to send its gorgers to graze: along rays out from the tear, the first dry column past the water, within its raid
 * range. Read from the world as it was made, so it never changes for a breach. Pure, so it is unit tested.
 */
public final class CoastFinder
{
    public static final int RAYS = 32;
    public static final int STEP = 3;
    // How far onto the land past the shore a gorger makes for, so it lands where there is grazing rather than on the beach's edge
    public static final int INLAND = 4;

    /**
     * A column's heights, as {@link BreachWaters} reads them: the first y over its top block, fluids counted, and over its top solid block.
     */
    public interface Column
    {
        int surface(int x, int z);

        int floor(int x, int z);

        default boolean wet(int x, int z)
        {
            return BreachWaters.wet(surface(x, z), floor(x, z));
        }
    }

    // The most a shore may rise over the water's top for a gorger to climb out onto it
    public static final int CLIMB = 1;

    /**
     * A spot on the land a gorger swims to.
     *
     * @param distance how far it lies from the tear
     */
    public record Landing(int x, int z, double distance)
    {
    }

    private CoastFinder()
    {
    }

    /**
     * Every landing along rays out from a point, nearest first, where the shore rises gently enough out of the water to climb. A ray that starts on
     * land, the tear standing by the shore, finds none, as that land is grazed by walking to it, nor does one meeting a cliff.
     */
    public static List<Landing> landings(Column column, int x, int z, int range)
    {
        var landings = new ArrayList<Landing>();
        for (int ray = 0; ray < RAYS; ray++)
        {
            double angle = ray * Math.PI * 2 / RAYS;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            boolean crossedWater = false;
            int lastWater = 0;
            for (int along = STEP; along <= range; along += STEP)
            {
                int cx = x + (int) Math.round(dx * along), cz = z + (int) Math.round(dz * along);
                if (column.wet(cx, cz))
                {
                    crossedWater = true;
                    lastWater = column.surface(cx, cz);
                    continue;
                }
                if (!crossedWater || column.surface(cx, cz) - lastWater > CLIMB)
                    break;
                int inland = Math.min(range, along + INLAND);
                int lx = x + (int) Math.round(dx * inland), lz = z + (int) Math.round(dz * inland);
                // Past a narrow spit back into the water it lands on the shore itself
                if (column.wet(lx, lz))
                {
                    lx = cx;
                    lz = cz;
                }
                landings.add(new Landing(lx, lz, Math.sqrt((lx - x) * (double) (lx - x) + (lz - z) * (double) (lz - z))));
                break;
            }
        }
        landings.sort(Comparator.comparingDouble(Landing::distance));
        return landings;
    }

    /**
     * The landing nearest a point, as the one a gorger in the water makes for.
     */
    public static Landing nearest(List<Landing> landings, double x, double z)
    {
        Landing best = landings.getFirst();
        double bestDistance = Double.MAX_VALUE;
        for (var landing : landings)
        {
            double distance = (landing.x() + 0.5 - x) * (landing.x() + 0.5 - x) + (landing.z() + 0.5 - z) * (landing.z() + 0.5 - z);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = landing;
            }
        }
        return best;
    }
}
