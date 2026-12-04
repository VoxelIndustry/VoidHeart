package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class LitanyTest
{
    // The Klein Star on a Greater slate: Contravoid above the Burst, Deep beside it, Still under it
    //   C C D D
    //   B B . .
    //   B B . .
    //   S . . .
    private static final Rune KLEIN_STAR = new Rune(SlateSize.GREATER, List.of(
            new Placement(CONTRAVOID, 0, 0, 0),
            new Placement(DEEP, 2, 0, 0),
            new Placement(BURST, 0, 1, 0),
            new Placement(STILL, 0, 3, 0)));

    private static final Litany KLEIN_LITANY = Litany.of(KLEIN_STAR);

    @Test
    void theKleinStarWeighsThirtyFive()
    {
        assertThat(KLEIN_STAR.weight()).isEqualTo(35);
        assertThat(KLEIN_LITANY.weight()).isEqualTo(35);
        assertThat(RuneGrammar.reads(KLEIN_STAR, RuneCarrier.STAFF)).isTrue();
    }

    @Test
    void anArrangementMatchesItsOwnLitany()
    {
        assertThat(KLEIN_LITANY.matches(KLEIN_STAR)).isTrue();
    }

    @Test
    void aTurnedSlateStillMatches()
    {
        assertThat(KLEIN_LITANY.matches(turned(KLEIN_STAR))).isTrue();
    }

    @Test
    void aCastGlyphDoesNotSpoilTheMatch()
    {
        assertThat(KLEIN_LITANY.matches(KLEIN_STAR.with(new Placement(CAST, 3, 3, 0)))).isTrue();
    }

    @Test
    void movingATemperToAnotherNeighbourBreaksTheMatch()
    {
        var moved = new Rune(SlateSize.GREATER, List.of(
                new Placement(CONTRAVOID, 0, 0, 0),
                new Placement(BURST, 0, 1, 0),
                new Placement(DEEP, 2, 1, 1),
                new Placement(STILL, 0, 3, 0)));
        assertThat(RuneGrammar.reads(moved, RuneCarrier.STAFF)).isTrue();
        assertThat(KLEIN_LITANY.matches(moved)).isFalse();
    }

    @Test
    void anExtraGlyphBreaksTheMatch()
    {
        assertThat(KLEIN_LITANY.matches(KLEIN_STAR.with(new Placement(CLEAR, 2, 1, 0)))).isFalse();
    }

    @Test
    void aLitanyIsWrittenAsJson()
    {
        var json = Litany.CODEC.encodeStart(JsonOps.INSTANCE, KLEIN_LITANY).getOrThrow();
        assertThat(Litany.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(KLEIN_LITANY);
    }

    private static Rune turned(Rune rune)
    {
        int last = rune.slate().grid() - 1;
        var placements = new ArrayList<Placement>();
        for (var placement : rune.placements())
        {
            // A quarter turn clockwise of the whole slate moves cell (x, y) to (last - y, x); the glyph's new corner is its turned cells' smallest
            var cells = placement.cells();
            int minX = cells.stream().mapToInt(cell -> last - cell.y()).min().orElseThrow();
            int minY = cells.stream().mapToInt(cell -> cell.x()).min().orElseThrow();
            placements.add(new Placement(placement.glyph(), minX, minY, (placement.rotation() + 1) % 4));
        }
        var result = new Rune(rune.slate(), placements);
        for (int i = 0; i < placements.size(); i++)
            assertThat(result.placements().get(i).cells()).hasSameSizeAs(rune.placements().get(i).cells());
        return result;
    }
}
