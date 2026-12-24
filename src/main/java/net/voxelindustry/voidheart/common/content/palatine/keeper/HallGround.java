package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.jspecify.annotations.Nullable;

/**
 * The halls as a keeper's feet and body know them, whether read from the world or from a plan nothing has been written from yet.
 */
public interface HallGround
{
    /** How far over a foot must be clear for it to stand. */
    int CLEAR = 3;

    boolean solid(int x, int y, int z);

    /** How high the top of what stands in a solid block lies. */
    default double top(int x, int y, int z)
    {
        return y + 1;
    }

    /** Whether no foot may be set here, whatever the ground: salt lies on it, or the land isn't loaded. */
    default boolean barred(int x, int y, int z)
    {
        return false;
    }

    /** The ground nearest a height in one column, no further than {@code span} from it, or NaN where there is none to stand on. */
    default double groundNear(double x, double y, double z, int span)
    {
        int blockX = (int) Math.floor(x), blockZ = (int) Math.floor(z);
        int under = (int) Math.ceil(y - 0.001) - 1;
        double nearest = Double.NaN;
        for (int step = 0; step <= span * 2; step++)
        {
            int at = under + (step % 2 == 0 ? -step / 2 : (step + 1) / 2);
            // Nothing this far off or further lies nearer than what was found, a top standing within its block
            if (!Double.isNaN(nearest) && (step + 1) / 2 - 1 > Math.abs(nearest - y))
                break;
            if (!solid(blockX, at, blockZ) || barred(blockX, at + 1, blockZ))
                continue;
            boolean clear = true;
            for (int over = 1; over <= CLEAR && clear; over++)
                clear = !solid(blockX, at + over, blockZ);
            double top = clear ? top(blockX, at, blockZ) : Double.NaN;
            if (clear && Math.abs(top - y) <= span && (Double.isNaN(nearest) || Math.abs(top - y) < Math.abs(nearest - y)))
                nearest = top;
        }
        return nearest;
    }

    /** Where a foot may stand at a place or as near it as there is ground, within {@code stray} blocks of it, or null. */
    default double @Nullable [] footing(double x, double y, double z, int span, double stray)
    {
        double here = groundNear(x, y, z, span);
        if (!Double.isNaN(here))
            return new double[] { x, here, z };
        for (double ring = 1.5; ring <= stray; ring += 1.5)
        {
            for (int turn = 0; turn < 8; turn++)
            {
                double angle = turn * Math.PI / 4;
                double nearX = x + Math.cos(angle) * ring, nearZ = z + Math.sin(angle) * ring;
                double ground = groundNear(nearX, y, nearZ, span);
                if (!Double.isNaN(ground))
                    return new double[] { nearX, ground, nearZ };
            }
        }
        return null;
    }
}
