package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerGeometry.Piece;

import java.util.ArrayList;
import java.util.List;

/**
 * Where each block of a World Trawler stands around its crown. Pure, so it is unit tested.
 * <p>
 * The cage is three blocks wide and three tall over an armillary's core: the collar's layer four blocks over the core, clear of the three layers the
 * armillary keeps for its rings, the posts over the collar's corners, and the crown in the middle of the top layer between four arches. The middle of the
 * two lower layers stays open, so the grapple's line runs down through it into the rings. Four legs of ribs hold the collar's corners up from the core's
 * level, two blocks out from it on each diagonal, outside the armillary's base and clear of the rings' reach.
 */
public final class TrawlerLayout
{
    /** How far over the armillary's core the crown stands. */
    public static final int CROWN_HEIGHT = 6;
    /** How far a leg stands out from the core along each axis. */
    public static final int LEG_OUT = 2;
    /** A leg's pieces from the ground up, the last beside the collar's corner. */
    private static final Piece[] LEG = { Piece.LEG_FOOT, Piece.LEG_LOW, Piece.LEG_MID, Piece.LEG_HIGH, Piece.LEG_HEAD };
    /** Where the armillary's rings turn, from the core's corner, and how far they reach from there with their bands, in blocks. */
    public static final double RINGS_MIDDLE_X = 0.5;
    public static final double RINGS_MIDDLE_Y = 2.5;
    public static final double RINGS_MIDDLE_Z = 0.5;
    public static final double RINGS_REACH    = 1.55;

    public enum Kind
    {
        COLLAR,
        RIB
    }

    /**
     * One block of the cage.
     *
     * @param offset from the crown
     * @param facing which way its piece is turned: outward for an edge, and for a corner north for the north-west one, turning clockwise
     */
    public record Part(BlockPos offset, Kind kind, Piece piece, Direction facing)
    {
    }

    private static final List<Part> PARTS;

    static
    {
        var parts = new ArrayList<Part>();
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (dx == 0 && dz == 0)
                    continue;
                boolean corner = dx != 0 && dz != 0;
                var facing = corner ? cornerFacing(dx, dz) : Direction.getNearest(dx, 0, dz, Direction.NORTH);
                parts.add(new Part(new BlockPos(dx, -2, dz), Kind.COLLAR, corner ? Piece.COLLAR_CORNER : Piece.COLLAR_EDGE, facing));
                parts.add(new Part(new BlockPos(dx, corner ? -1 : 0, dz), Kind.RIB, corner ? Piece.RIB_POST : Piece.RIB_ARCH, facing));
            }
        }
        for (int dz = -LEG_OUT; dz <= LEG_OUT; dz += 2 * LEG_OUT)
        {
            for (int dx = -LEG_OUT; dx <= LEG_OUT; dx += 2 * LEG_OUT)
            {
                for (int up = 0; up < LEG.length; up++)
                    parts.add(new Part(new BlockPos(dx, up - CROWN_HEIGHT, dz), Kind.RIB, LEG[up], cornerFacing(dx, dz)));
            }
        }
        PARTS = List.copyOf(parts);
    }

    private TrawlerLayout()
    {
    }

    /** Every block of the cage but the crown. */
    public static List<Part> parts()
    {
        return PARTS;
    }

    /** The corner a piece laid out at the north-west is turned to: north-west north, then clockwise. */
    public static Direction cornerFacing(int dx, int dz)
    {
        if (dx < 0)
            return dz < 0 ? Direction.NORTH : Direction.WEST;
        return dz < 0 ? Direction.EAST : Direction.SOUTH;
    }

    /** The armillary's core under a crown. */
    public static BlockPos coreUnder(BlockPos crown)
    {
        return crown.below(CROWN_HEIGHT);
    }

    /** Where a crown would stand over an armillary's core. */
    public static BlockPos crownOver(BlockPos core)
    {
        return core.above(CROWN_HEIGHT);
    }

    /**
     * Where the crown of a cage holding a block here could stand: every place the block could be part of. A collar or rib looks for its crown among them.
     */
    public static List<BlockPos> crownsAround(BlockPos part)
    {
        var crowns = new ArrayList<BlockPos>();
        for (var each : PARTS)
            crowns.add(part.subtract(each.offset()));
        return crowns;
    }
}
