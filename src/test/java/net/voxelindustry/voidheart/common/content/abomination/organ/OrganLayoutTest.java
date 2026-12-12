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

    @Test
    void creep_spillsFromTheFleshierRanks_fartherTheMoreStand()
    {
        // One plain rank spills nothing
        assertThat(OrganLayout.creep(0, 1)).isZero();
        assertThat(OrganLayout.creep(1, 1)).isZero();
        // Two: over the first rank and the console
        assertThat(OrganLayout.creep(0, 2)).isEqualTo(1);
        assertThat(OrganLayout.creep(1, 2)).isEqualTo(1);
        assertThat(OrganLayout.creep(2, 2)).isZero();
        // Three: thickest nearest the console, none on the source
        assertThat(OrganLayout.creep(0, 3)).isEqualTo(2);
        assertThat(OrganLayout.creep(1, 3)).isEqualTo(2);
        assertThat(OrganLayout.creep(2, 3)).isEqualTo(1);
        assertThat(OrganLayout.creep(3, 3)).isZero();
        // A rank not yet standing whole takes none
        assertThat(OrganLayout.creep(3, 2)).isZero();
    }

    @Test
    void voiceRank_pedalFromTheHindmost_bassTheSecond_melodyTheFirst()
    {
        for (var voice : OrganHymn.Voice.values())
            assertThat(OrganLayout.voiceRank(voice, 1)).isEqualTo(1);
        assertThat(OrganLayout.voiceRank(OrganHymn.Voice.PEDAL, 2)).isEqualTo(2);
        assertThat(OrganLayout.voiceRank(OrganHymn.Voice.BASS, 2)).isEqualTo(2);
        assertThat(OrganLayout.voiceRank(OrganHymn.Voice.FLUTE, 2)).isEqualTo(1);
        assertThat(OrganLayout.voiceRank(OrganHymn.Voice.PEDAL, 3)).isEqualTo(3);
        assertThat(OrganLayout.voiceRank(OrganHymn.Voice.BASS, 3)).isEqualTo(2);
        assertThat(OrganLayout.voiceRank(OrganHymn.Voice.FLUTE, 3)).isEqualTo(1);
    }

    @Test
    void pipeFor_spreadsTheNoteBlockRangeOverTheNinePipes_lowestFirst()
    {
        assertThat(OrganLayout.pipeFor(0)).isZero();
        assertThat(OrganLayout.pipeFor(12)).isEqualTo(4);
        assertThat(OrganLayout.pipeFor(24)).isEqualTo(OrganLayout.PIPES - 1);
        for (int semitone = 1; semitone <= 24; semitone++)
            assertThat(OrganLayout.pipeFor(semitone)).isGreaterThanOrEqualTo(OrganLayout.pipeFor(semitone - 1));
    }

    @Test
    void mouthHeight_givenEachRank_thenOnTheOneBlockStandingClearOfTheRankBefore()
    {
        for (int rank = 1; rank <= OrganLayout.MAX_RANKS; rank++)
        {
            int before = rank == 1 ? 1 : OrganLayout.rankHeight(rank - 1);
            assertThat(OrganLayout.mouthHeight(rank)).isEqualTo(before).isLessThan(OrganLayout.rankHeight(rank));
        }
    }

    @Test
    void mouth_givenEachPipe_thenOnItsTubeClearOfTheConsoleFacingIt_lowestOnThePlayersLeft()
    {
        // Facing north, the player stands north looking south, so their left is east; the first rank stands a block south
        double previousX = Double.MAX_VALUE;
        for (int pipe = 0; pipe < OrganLayout.PIPES; pipe++)
        {
            var mouth = OrganLayout.mouth(CONSOLE, Direction.NORTH, 1, pipe);
            double tubeX = 9 + pipe / 3 * -1 + 2 + (3 + 5 * (2 - pipe % 3)) / 16D;

            assertThat(mouth.x).isCloseTo(tubeX, org.assertj.core.data.Offset.offset(1e-6));
            assertThat(mouth.x).isLessThan(previousX);
            // On the rank's top block, the one standing over the console
            assertThat(mouth.y).isCloseTo(65 + 5 / 16D, org.assertj.core.data.Offset.offset(1e-6));
            // Out of the tube's face toward the console, which spans 6 to 10 pixels across its block
            assertThat(mouth.z).isLessThan(-20 + 1 + 6 / 16D).isGreaterThan(-20 + 1 + 5 / 16D);
            previousX = mouth.x;
        }
    }
}
