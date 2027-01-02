package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Where finished soldiers stand before the kiln they came out of, four abreast and three deep, the farthest places the first to fill. Pure and unit tested. */
public final class Ranks
{
    public static final  int    FILES = 4, DEEP = 3, PLACES = FILES * DEEP;
    /** How far from the kiln's middle one just out of it takes to its own feet, and where the nearest rank is. */
    public static final  double DOORSTEP = 2.75;
    private static final double NEAREST  = 4, ABREAST = 2, BEHIND = 3;

    private Ranks()
    {
    }

    public static double ahead(int place)
    {
        return NEAREST + (DEEP - 1 - place / FILES) * BEHIND;
    }

    public static double aside(int place)
    {
        int file = place % FILES;
        return ((file / 2) * 2 + 1) * ABREAST / 2 * (file % 2 == 0 ? -1 : 1);
    }

    /** A place over the floor the kiln stands on, for a way out of it. */
    public static Vec3 at(BlockPos kiln, Direction out, int place)
    {
        var right = out.getClockWise();
        return Vec3.atBottomCenterOf(kiln).add(out.getStepX() * ahead(place) + right.getStepX() * aside(place), 0,
                out.getStepZ() * ahead(place) + right.getStepZ() * aside(place));
    }
}
