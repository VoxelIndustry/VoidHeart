package net.voxelindustry.voidheart.common.content.altar.ring;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Where an Accretion Ring's blocks stand: a square of sixteen, five a side, level over a Void Altar and centred on it, from {@value #LOWEST} to
 * {@value #HIGHEST} blocks up. Every offset is from the altar. Pure, so it is unit tested.
 */
public final class RingLayout
{
    /** How far the ring's sides stand from its middle. */
    public static final int REACH   = 2;
    public static final int LOWEST  = 3;
    public static final int HIGHEST = 8;
    public static final int PIECES  = 8 * REACH;

    private static final List<BlockPos> OFFSETS = lay();

    private RingLayout()
    {
    }

    private static List<BlockPos> lay()
    {
        var offsets = new ArrayList<BlockPos>();
        for (int z = -REACH; z <= REACH; z++)
        {
            for (int x = -REACH; x <= REACH; x++)
            {
                if (Math.max(Math.abs(x), Math.abs(z)) == REACH)
                    offsets.add(new BlockPos(x, 0, z));
            }
        }
        return List.copyOf(offsets);
    }

    /**
     * @param piece from 1 to {@value #PIECES}
     * @return where that piece stands from the ring's middle
     */
    public static BlockPos offset(int piece)
    {
        return OFFSETS.get(piece - 1);
    }

    /**
     * @return the piece standing there from the ring's middle, or 0 for none
     */
    public static int pieceAt(BlockPos offset)
    {
        return OFFSETS.indexOf(offset) + 1;
    }

    /**
     * The ring an altar works under: the one it has while that still stands, else the lowest whole one. An altar standing between it and a ring takes that
     * ring for itself, so altars stacked under one ring never share it.
     *
     * @param current height of the ring it has, or 0
     * @param part    whether a ring block it may use stands at an offset from the altar
     * @param altar   whether another Void Altar stands at an offset from it
     * @return how high the ring stands over the altar, or 0 for none
     */
    public static int find(int current, Predicate<BlockPos> part, Predicate<BlockPos> altar)
    {
        int free = HIGHEST;
        for (int up = 1; up < free; up++)
        {
            if (altar.test(new BlockPos(0, up, 0)))
                free = up;
        }
        if (current >= LOWEST && current <= free && isWhole(current, part))
            return current;
        for (int height = LOWEST; height <= free; height++)
        {
            if (isWhole(height, part))
                return height;
        }
        return 0;
    }

    private static boolean isWhole(int height, Predicate<BlockPos> part)
    {
        return OFFSETS.stream().allMatch(offset -> part.test(offset.above(height)));
    }

    /**
     * Where a ring being built stands: the height holding the most of its blocks, or the lowest there is when none is laid yet.
     */
    public static int begun(Predicate<BlockPos> part)
    {
        int best = LOWEST;
        long most = 0;
        for (int height = LOWEST; height <= HIGHEST; height++)
        {
            int at = height;
            long laid = OFFSETS.stream().filter(offset -> part.test(offset.above(at))).count();
            if (laid > most)
            {
                most = laid;
                best = height;
            }
        }
        return best;
    }
}
