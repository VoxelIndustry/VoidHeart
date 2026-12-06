package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.rune.SlateSize.GREATER;
import static net.voxelindustry.voidheart.common.content.rune.SlateSize.LESSER;
import static org.junit.jupiter.api.Assertions.*;

class ComplexFiringTest
{
    private static LaidComplex chain()
    {
        var graph = ComplexGraph.chain(LESSER, GREATER, LESSER, LESSER);
        var layout = ComplexLayout.solve(graph, ComplexWorlds.surface(ComplexWorlds.floor(13, 13)), RuneFace.of(6, 0, 6, Direction.UP));
        assertTrue(layout.complete());
        return LaidComplex.of(0, SampleRunes.forNodes(graph.nodes()), graph, layout);
    }

    @Test
    void lightSpreadsGlyphByGlyphThenRuneByRuneAlongTheEdges()
    {
        var complex = chain();
        var firing = ComplexFiring.of(complex, EdgeTracks.of(complex), 0);

        assertEquals(0, firing.glyphs()[0][ComplexFiring.first(complex.nodes().get(0).rune())]);
        for (int line = 0; line < complex.lines().size(); line++)
        {
            var joined = complex.lines().get(line);
            assertFalse(Float.isNaN(firing.sent()[line]), "every edge of a chain fires");
            float lastLit = Float.NaN;
            for (float at : firing.glyphs()[joined.from()])
                if (!Float.isNaN(at))
                    lastLit = Float.isNaN(lastLit) ? at : Math.min(lastLit, at);
            assertTrue(firing.sent()[line] > lastLit, "a message leaves once its rune has lit");
            float reached = Float.MAX_VALUE;
            for (float at : firing.glyphs()[joined.to()])
                reached = Math.min(reached, at);
            assertEquals(firing.arrives(line), reached, 1e-4, "the next rune lights when the message arrives");
        }
    }

    @Test
    void touchingGlyphsLightAStepApart()
    {
        var complex = chain();
        var firing = ComplexFiring.of(complex, EdgeTracks.of(complex), 0);
        var placements = complex.nodes().get(1).rune().placements();
        var lit = firing.glyphs()[1];
        for (int a = 0; a < placements.size(); a++)
            for (int b = 0; b < placements.size(); b++)
                if (a != b && placements.get(a).touches(placements.get(b)) && !Float.isNaN(lit[a]) && !Float.isNaN(lit[b]))
                    assertTrue(Math.abs(lit[a] - lit[b]) <= ComplexFiring.GLYPH_STEP + 1e-4, "glyphs " + a + " and " + b + " are neighbours");
    }

    @Test
    void edgesCarryLightOnlyTheWayTheyPoint()
    {
        var complex = chain();
        var firing = ComplexFiring.of(complex, EdgeTracks.of(complex), 2);

        for (float at : firing.glyphs()[0])
            assertTrue(Float.isNaN(at), "nothing flows back up the chain");
        assertTrue(Float.isNaN(firing.sent()[0]) && Float.isNaN(firing.sent()[1]));
        assertFalse(Float.isNaN(firing.sent()[2]));
    }
}
