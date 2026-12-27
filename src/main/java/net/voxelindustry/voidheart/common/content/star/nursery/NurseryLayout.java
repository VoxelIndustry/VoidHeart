package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Where each block of a nursery stands from its lance. Pure, so it is unit tested.
 * <p>
 * A rim seven blocks a side lies round a mouth of five by five: a sluice on each corner and kerbs between them. From the middle of each side a rib rises
 * and bends in over the mouth, and the four meet at the lance, five blocks over the mouth's middle. All four quarters are the same one, turned, so only
 * the one to the north is laid out here.
 */
public final class NurseryLayout
{
    public enum Kind
    {
        KERB,
        SLUICE,
        RIB
    }

    /**
     * One block of the north quarter.
     *
     * @param offset from the lance
     * @param spot   which of its kind it is in a quarter, from 1: 0 stands for a loose block
     */
    public record Part(BlockPos offset, Kind kind, int spot)
    {
        /** Where it stands from the lance in the quarter to this side. */
        public BlockPos offset(Direction side)
        {
            return turn(offset, side);
        }
    }

    /** A block of the whole nursery: a part in one of its quarters. */
    public record Placed(Part part, Direction side)
    {
        public BlockPos offset()
        {
            return part.offset(side);
        }
    }

    /** How far the rim's middle line is from the lance's, across. */
    public static final int REACH  = 3;
    /** How far under the lance the mouth lies. */
    public static final int HEIGHT = 5;
    /** The mouth's side. */
    public static final int MOUTH  = 2 * REACH - 1;
    public static final int KERBS  = MOUTH;
    public static final int RIBS   = 7;
    public static final int MOUTHS = MOUTH * MOUTH;
    public static final int CORNERS = 4;

    private static final List<Part>   QUARTER;
    private static final List<Placed> PLACED;

    static
    {
        var quarter = new ArrayList<Part>();
        quarter.add(new Part(new BlockPos(-REACH, -HEIGHT, -REACH), Kind.SLUICE, 1));
        for (int spot = 1; spot <= KERBS; spot++)
            quarter.add(new Part(new BlockPos(spot - REACH, -HEIGHT, -REACH), Kind.KERB, spot));
        int[][] rib = { { 1, 3 }, { 2, 3 }, { 3, 3 }, { 4, 3 }, { 4, 2 }, { 5, 2 }, { 5, 1 } };
        for (int spot = 1; spot <= RIBS; spot++)
            quarter.add(new Part(new BlockPos(0, rib[spot - 1][0] - HEIGHT, -rib[spot - 1][1]), Kind.RIB, spot));
        QUARTER = List.copyOf(quarter);

        var placed = new ArrayList<Placed>();
        for (var side : Direction.Plane.HORIZONTAL)
            QUARTER.forEach(part -> placed.add(new Placed(part, side)));
        PLACED = List.copyOf(placed);
    }

    private NurseryLayout()
    {
    }

    /** The parts of the quarter to the north. */
    public static List<Part> quarter()
    {
        return QUARTER;
    }

    /** Every block of a nursery but its lance and its mouth. */
    public static List<Placed> parts()
    {
        return PLACED;
    }

    public static Part part(Kind kind, int spot)
    {
        for (var part : QUARTER)
        {
            if (part.kind() == kind && part.spot() == spot)
                return part;
        }
        throw new IllegalArgumentException("No " + kind + " at spot " + spot);
    }

    /** Which corner of the rim this lies toward from the lance, 0 to 3 round it from the south east through the south west. */
    public static int corner(int x, int z)
    {
        return z > 0 ? x > 0 ? 0 : 1 : x > 0 ? 3 : 2;
    }

    /** Where a block of the mouth lies from the lance, its spots counted from 1 west to east, then north to south. */
    public static BlockPos mouth(int spot)
    {
        int index = spot - 1;
        int half = MOUTH / 2;
        return new BlockPos(index % MOUTH - half, -HEIGHT, index / MOUTH - half);
    }

    static BlockPos turn(BlockPos offset, Direction side)
    {
        int x = offset.getX();
        int z = offset.getZ();
        for (int turn = 0; turn < WellLayout.turns(side); turn++)
        {
            int was = x;
            x = -z;
            z = was;
        }
        return new BlockPos(x, offset.getY(), z);
    }
}
