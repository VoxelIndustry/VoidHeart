package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OrganLayoutTest
{
    private static final BlockPos CONSOLE = new BlockPos(10, 64, -20);

    /** Stands every pipe of the ranks up to this one, each of the given grade. */
    private static Map<BlockPos, Integer> pipes(Direction facing, int ranks, int grade)
    {
        var pipes = new HashMap<BlockPos, Integer>();
        for (int rank = 1; rank <= ranks; rank++)
            for (var pos : OrganLayout.rank(CONSOLE, facing, rank))
                pipes.put(pos, grade);
        return pipes;
    }

    @Test
    void rank_givenEachRank_thenThreeWideAndARowFartherBackEachOneTaller()
    {
        for (int rank = 1; rank <= OrganLayout.MAX_RANKS; rank++)
        {
            var places = OrganLayout.rank(CONSOLE, Direction.NORTH, rank);

            assertThat(places).hasSize(OrganLayout.RANK_WIDTH * OrganLayout.rankHeight(rank));
            // Facing north, the ranks stand south of the console
            int finalRank = rank;
            assertThat(places).allMatch(pos -> pos.getZ() == CONSOLE.getZ() + finalRank);
            assertThat(places).extracting(BlockPos::getX).containsOnly(9, 10, 11);
            assertThat(places).extracting(BlockPos::getY).allMatch(y -> y >= 64 && y < 64 + finalRank + 1);
        }
        assertThat(OrganLayout.rankHeight(1)).isEqualTo(2);
    }

    @Test
    void rank_givenEveryFacing_thenNoRankOverlapsAnotherOrTheFont()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var seen = new HashSet<BlockPos>();
            seen.add(CONSOLE);
            seen.add(OrganLayout.font(CONSOLE, facing));
            for (int rank = 1; rank <= OrganLayout.MAX_RANKS; rank++)
                for (var pos : OrganLayout.rank(CONSOLE, facing, rank))
                    assertThat(seen.add(pos)).as("%s rank %d at %s", facing, rank, pos).isTrue();
        }
    }

    @Test
    void font_givenFacing_thenTwoOutLeavingABlockToStandOn()
    {
        assertThat(OrganLayout.font(CONSOLE, Direction.EAST)).isEqualTo(CONSOLE.east(2));
        assertThat(OrganLayout.font(CONSOLE, Direction.SOUTH)).isEqualTo(CONSOLE.south(2));
    }

    @Test
    void ranks_givenNothingStanding_thenNone()
    {
        assertThat(OrganLayout.ranks(CONSOLE, Direction.WEST, pos -> 0)).isZero();
    }

    @Test
    void ranks_givenWholeRanks_thenCountsThem()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
            for (int ranks = 1; ranks <= OrganLayout.MAX_RANKS; ranks++)
            {
                var pipes = pipes(facing, ranks, OrganLayout.MAX_RANKS);
                assertThat(OrganLayout.ranks(CONSOLE, facing, pos -> pipes.getOrDefault(pos, 0))).isEqualTo(ranks);
            }
    }

    @Test
    void ranks_givenPipesBelowARanksGrade_thenStopsThere()
    {
        // Grade 1 pipes everywhere make only the first rank whole
        var pipes = pipes(Direction.NORTH, 3, 1);

        assertThat(OrganLayout.ranks(CONSOLE, Direction.NORTH, pos -> pipes.getOrDefault(pos, 0))).isEqualTo(1);
        assertThat(OrganLayout.missing(CONSOLE, Direction.NORTH, pos -> pipes.getOrDefault(pos, 0)))
                .containsExactlyInAnyOrderElementsOf(OrganLayout.rank(CONSOLE, Direction.NORTH, 2));
    }

    @Test
    void ranks_givenAGapInAnEarlierRank_thenLaterRanksDoNotCount()
    {
        var pipes = pipes(Direction.NORTH, 3, 3);
        var gap = OrganLayout.rank(CONSOLE, Direction.NORTH, 1).getFirst();
        pipes.remove(gap);

        assertThat(OrganLayout.ranks(CONSOLE, Direction.NORTH, pos -> pipes.getOrDefault(pos, 0))).isZero();
        assertThat(OrganLayout.missing(CONSOLE, Direction.NORTH, pos -> pipes.getOrDefault(pos, 0))).containsExactly(gap);
    }

    @Test
    void missing_givenEveryRankStanding_thenNothing()
    {
        var pipes = pipes(Direction.SOUTH, 3, 3);

        assertThat(OrganLayout.missing(CONSOLE, Direction.SOUTH, pos -> pipes.getOrDefault(pos, 0))).isEmpty();
    }

    @Test
    void hasFont_givenFontElsewhere_thenFalse()
    {
        var font = OrganLayout.font(CONSOLE, Direction.NORTH);

        assertThat(OrganLayout.hasFont(CONSOLE, Direction.NORTH, font::equals)).isTrue();
        assertThat(OrganLayout.hasFont(CONSOLE, Direction.SOUTH, font::equals)).isFalse();
    }
}
