package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Where an organ's parts stand: ranks of pipes behind the console, each three wide and a block taller than the last, and the font two blocks out from its face.
 */
public final class OrganLayout
{
    public static final int MAX_RANKS  = 3;
    public static final int RANK_WIDTH = 3;
    public static final int FONT_OUT   = 2;
    public static final int MAX_CREEP  = 2;
    public static final int PIPES      = RANK_WIDTH * 3;

    /** In blocks: the blood stands over the font's own and under its rim while a making knits. */
    public static final float FONT_SURFACE = 13.5F / 16;
    private static final float MOUTH_UP     = 5 / 16F;
    private static final float MOUTH_OUT    = 2.2F / 16;
    private static final float PIPE_SPACING = 5 / 16F;

    private OrganLayout()
    {
    }

    public static int rankHeight(int rank)
    {
        return rank + 1;
    }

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

    /** Flesh spilled over a rank's blocks (0 for the console) by the fleshier ranks standing behind it. */
    public static int creep(int rank, int ranks)
    {
        if (rank > ranks)
            return 0;
        return Math.clamp(ranks - Math.max(rank, 1), 0, MAX_CREEP);
    }

    /** The rank that sounds a voice: the pedal the hindmost standing, the bass the second, the melody the first. */
    public static int voiceRank(OrganHymn.Voice voice, int ranks)
    {
        int rank = switch (voice)
        {
            case PEDAL -> ranks;
            case BASS -> Math.min(2, ranks);
            case FLUTE -> 1;
        };
        return Math.clamp(rank, 1, MAX_RANKS);
    }

    /** Which of a rank's pipes a note sounds from, counted from the player's left, low notes leftmost as on a keyboard. */
    public static int pipeFor(int semitone)
    {
        return Math.clamp(Math.round(semitone * (PIPES - 1) / 24F), 0, PIPES - 1);
    }

    /** Which block of a rank's columns shows the mouth, from 0 at the foot: the top one, the only one standing clear of the rank before it. */
    public static int mouthHeight(int rank)
    {
        return rankHeight(rank) - 1;
    }

    public static Vec3 mouth(BlockPos console, Direction facing, int rank, int pipe)
    {
        var left = facing.getClockWise();
        double across = RANK_WIDTH / 2 - pipe / 3 + (1 - pipe % 3) * PIPE_SPACING;
        return Vec3.atBottomCenterOf(console.relative(facing.getOpposite(), rank))
                .add(Vec3.atLowerCornerOf(left.getUnitVec3i()).scale(across))
                .add(Vec3.atLowerCornerOf(facing.getUnitVec3i()).scale(MOUTH_OUT))
                .add(0, mouthHeight(rank) + MOUTH_UP, 0);
    }

    public static BlockPos font(BlockPos console, Direction facing)
    {
        return console.relative(facing, FONT_OUT);
    }

    /** How many ranks stand whole from the console back; {@code pipeGrade} is 0 where no pipe stands. */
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
