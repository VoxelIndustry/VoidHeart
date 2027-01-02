package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where a squad falls in before its perch, four abreast and up to four deep, the nearest rank filled first and from its middle, and how it leaves: the rank
 * nearest the way out steps off first, its middle two before its outer two, so that the ranks run out into two files without anybody crossing another.
 */
public final class MusterRanks
{
    public static final int FILES = 4;
    public static final double NEAREST = 3.25, BEHIND = 2.75, ABREAST = 2;
    public static final double LEADS = 1, GAP = 2.6;

    /** Somebody's place in a column: how far behind its head, and on which side of its middle, -1 or 1. */
    public record Slot(double behind, int side)
    {
    }

    private MusterRanks()
    {
    }

    public static double ahead(int place)
    {
        return NEAREST + place / FILES * BEHIND;
    }

    public static double aside(int place)
    {
        int file = place % FILES;
        return (file / 2 + 0.5) * ABREAST * side(place);
    }

    public static int side(int place)
    {
        return place % 2 == 0 ? -1 : 1;
    }

    public static Vec3 at(BlockPos perch, Direction front, int place)
    {
        return along(perch, front, ahead(place)).add(front.getClockWise().getUnitVec3().scale(aside(place)));
    }

    public static Vec3 along(BlockPos perch, Direction front, double ahead)
    {
        return Vec3.atBottomCenterOf(perch).add(front.getUnitVec3().scale(ahead));
    }

    public static double formsAt(int size, boolean outward)
    {
        return outward ? ahead(size - 1) + LEADS : NEAREST - LEADS;
    }

    public static double restsBehind(int place, int size, boolean outward)
    {
        return Math.abs(formsAt(size, outward) - ahead(place));
    }

    /** Where somebody marches who stood in a place, once everybody has fallen in behind the head. */
    public static Slot slot(int place, int size, boolean outward)
    {
        int rank = place / FILES, last = (size - 1) / FILES;
        int before = 0;
        for (int earlier = outward ? last : 0; earlier != rank; earlier += outward ? -1 : 1)
            before += pairs(earlier, size);
        return new Slot(LEADS + (before + place % FILES / 2) * GAP, outward ? side(place) : -side(place));
    }

    private static int pairs(int rank, int size)
    {
        return (Math.min(FILES, size - rank * FILES) + 1) / 2;
    }

    public static double length(int size)
    {
        return LEADS + ((size + 1) / 2 - 1) * GAP;
    }
}
