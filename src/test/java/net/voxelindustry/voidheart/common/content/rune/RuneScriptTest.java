package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class RuneScriptTest
{
    @Test
    void everyCellCarriesACharacterOfTheScript()
    {
        for (var glyph : Glyph.values())
        {
            var characters = RuneScript.characters(glyph);
            assertThat(characters).as(glyph.name()).hasSize(glyph.shape().size());
            for (int character : characters)
                assertThat(character).as(glyph.name()).isBetween(0, RuneScript.CHARACTERS - 1);
        }
    }

    @Test
    void theSingleCellGlyphsAreDistinctCharacters()
    {
        var used = new HashSet<Integer>();
        for (var glyph : Glyph.values())
            if (glyph.shape().size() == 1)
                assertThat(used.add(RuneScript.characters(glyph)[0])).as(glyph.name()).isTrue();
    }

    @Test
    void glyphsOfOneShapeAreWrittenDifferently()
    {
        for (var one : Glyph.values())
            for (var other : Glyph.values())
                if (one != other && one.shape().equals(other.shape()))
                    assertThat(RuneScript.characters(one)).as(one + " and " + other).isNotEqualTo(RuneScript.characters(other));
    }

    @Test
    void neighbouringCellsNeverRepeatACharacter()
    {
        for (var glyph : Glyph.values())
            for (var join : RuneScript.joins(glyph, 0))
            {
                var marks = RuneScript.marks(glyph, 0);
                int here = characterAt(marks, join.x(), join.y());
                int there = join.down() ? characterAt(marks, join.x(), join.y() + 1) : characterAt(marks, join.x() + 1, join.y());
                assertThat(here).as(glyph.name()).isNotEqualTo(there);
            }
    }

    @Test
    void turnedMarksCoverTheTurnedShape()
    {
        for (var glyph : Glyph.values())
            for (int turn = 0; turn < 4; turn++)
            {
                var covered = new ArrayList<ComponentShape.Cell>();
                for (var mark : RuneScript.marks(glyph, turn))
                {
                    covered.add(new ComponentShape.Cell(mark.x(), mark.y()));
                    assertThat(mark.turn()).isEqualTo(turn);
                }
                assertThat(covered).as(glyph + " turned " + turn).containsExactlyInAnyOrderElementsOf(glyph.shape().rotated(turn).cells());
            }
    }

    @Test
    void aGlyphHasOneJoinForEachSharedEdge()
    {
        assertThat(RuneScript.joins(Glyph.TOUCH, 0)).isEmpty();
        assertThat(RuneScript.joins(Glyph.STILLNESS, 1)).hasSize(4);
        assertThat(RuneScript.joins(Glyph.BURST, 2)).hasSize(4);
        assertThat(RuneScript.joins(Glyph.BEAM, 1)).allSatisfy(join -> assertThat(join.down()).isTrue());
    }

    private static int characterAt(java.util.List<RuneScript.Mark> marks, int x, int y)
    {
        return marks.stream().filter(mark -> mark.x() == x && mark.y() == y).findFirst().orElseThrow().character();
    }

    @Test
    void charactersStayTheSameEachTime()
    {
        assertThat(Arrays.equals(RuneScript.characters(Glyph.WARD), RuneScript.characters(Glyph.WARD))).isTrue();
    }
}
