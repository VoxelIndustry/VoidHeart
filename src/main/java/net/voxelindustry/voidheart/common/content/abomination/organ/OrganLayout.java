package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Where an Amalgamation Organ's parts stand around its console. The console faces its player; behind it the ranks of pipes rise one row after another, each
 * three pipes wide and a block taller than the one before, the first two high. Each rank wants pipes of its own grade or better. The font stands two blocks
 * out from the console's face, leaving a block to stand on between them. Pure, so the layout is unit tested.
 */
public final class OrganLayout
{
    public static final int MAX_RANKS  = 3;
    public static final int RANK_WIDTH = 3;
    /** How far out from the console's face the font stands. */
    public static final int FONT_OUT   = 2;

    private OrganLayout()
    {
    }

    /** How tall a rank of pipes stands, counted from 1 for the rank nearest the console. */
    public static int rankHeight(int rank)
    {
        return rank + 1;
    }

    /** Every place a rank's pipes stand, behind a console facing this way. */
    public static List<BlockPos> rank(BlockPos console, Direction facing, int rank)
    {
        var back = facing.getOpposite();
        var side = facing.getClockWise();
        var places = new ArrayList<BlockPos>();
        for (int across = -RANK_WIDTH / 2; across <= RANK_WIDTH / 2; across++)
            for (int up = 0; up < rankHeight(rank); up++)
                places.add(console.relative(back, rank).relative(side, across).above(up));
        return places;
    }

    public static BlockPos font(BlockPos console, Direction facing)
    {
        return console.relative(facing, FONT_OUT);
    }

    /**
     * How many ranks stand whole, from the console back, stopping at the first that misses a pipe of its grade.
     *
     * @param pipeGrade the grade of the pipe at a place, 0 where none stands
     */
    public static int ranks(BlockPos console, Direction facing, ToIntFunction<BlockPos> pipeGrade)
    {
        int ranks = 0;
        while (ranks < MAX_RANKS && whole(console, facing, ranks + 1, pipeGrade))
            ranks++;
        return ranks;
    }

    private static boolean whole(BlockPos console, Direction facing, int rank, ToIntFunction<BlockPos> pipeGrade)
    {
        return rank(console, facing, rank).stream().allMatch(pos -> pipeGrade.applyAsInt(pos) >= rank);
    }

    /** The places the next rank still lacks a pipe of its grade, none once every rank stands. */
    public static List<BlockPos> missing(BlockPos console, Direction facing, ToIntFunction<BlockPos> pipeGrade)
    {
        int ranks = ranks(console, facing, pipeGrade);
        if (ranks >= MAX_RANKS)
            return List.of();
        int next = ranks + 1;
        return rank(console, facing, next).stream().filter(pos -> pipeGrade.applyAsInt(pos) < next).toList();
    }

    public static boolean hasFont(BlockPos console, Direction facing, Predicate<BlockPos> isFont)
    {
        return isFont.test(font(console, facing));
    }
}
