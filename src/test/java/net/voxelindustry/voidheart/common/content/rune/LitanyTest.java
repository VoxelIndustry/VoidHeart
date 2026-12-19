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
    // The Klein Star on a Greater slate: Deep reaching off the Contravoid, the Burst under it and Still against the Burst
    //   C D D D D
    //   C C C . .
    //   . . B . S
    //   . B B B S
    //   . . B . S
    private static final Rune KLEIN_STAR = new Rune(SlateSize.GREATER, List.of(
            new Placement(CONTRAVOID, 0, 0, 0),
            new Placement(DEEP, 1, 0, 0),
            new Placement(BURST, 1, 2, 0),
            new Placement(STILL, 4, 2, 1)));

    private static final Litany KLEIN_LITANY = Litany.of(KLEIN_STAR);

    @Test
    void theKleinStarWeighsThirty()
    {
        assertThat(KLEIN_STAR.weight()).isEqualTo(30);
        assertThat(KLEIN_LITANY.weight()).isEqualTo(30);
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
        assertThat(KLEIN_LITANY.matches(KLEIN_STAR.with(new Placement(CAST, 0, 4, 0)))).isTrue();
    }

    @Test
    void movingATemperToAnotherNeighbourStillMatches()
    {
        // Still now runs down the left edge, touching the Contravoid as well as the Burst: the glyphs are still one piece
        var moved = new Rune(SlateSize.GREATER, List.of(
                new Placement(CONTRAVOID, 0, 0, 0),
                new Placement(DEEP, 1, 0, 0),
                new Placement(BURST, 1, 2, 0),
                new Placement(STILL, 0, 2, 1)));
        assertThat(RuneGrammar.reads(moved, RuneCarrier.STAFF)).isTrue();
        assertThat(KLEIN_LITANY.matches(moved)).isTrue();
    }

    @Test
    void aGlyphLyingApartBreaksTheMatch()
    {
        // On a Supreme slate the Still stands off in the far column, touching nothing
        var apart = new Rune(SlateSize.SUPREME, List.of(
                new Placement(CONTRAVOID, 0, 0, 0),
                new Placement(DEEP, 1, 0, 0),
                new Placement(BURST, 1, 2, 0),
                new Placement(STILL, 5, 2, 1)));
        assertThat(KLEIN_LITANY.matches(apart)).isFalse();
    }

    @Test
    void aGlyphMissingBreaksTheMatch()
    {
        var missing = new Rune(SlateSize.GREATER, KLEIN_STAR.placements().subList(0, 3));
        assertThat(KLEIN_LITANY.matches(missing)).isFalse();
    }

    @Test
    void anExtraGlyphBreaksTheMatch()
    {
        assertThat(KLEIN_LITANY.matches(KLEIN_STAR.with(new Placement(SCOURED, 3, 1, 0)))).isFalse();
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
