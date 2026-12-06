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

    @Test
    void aLaidRuneFiringAloneStopsAtTheMessagesItSends()
    {
        var complex = chain();
        var firing = ComplexFiring.of(complex, EdgeTracks.of(complex), 0, -1, false);

        assertFalse(Float.isNaN(firing.sent()[0]), "its own message leaves");
        assertTrue(Float.isNaN(firing.sent()[1]), "the next rune acts on its own, later");
        for (float at : firing.glyphs()[1])
            assertTrue(Float.isNaN(at));
        var whole = ComplexFiring.of(complex, EdgeTracks.of(complex), 0);
        assertEquals(whole.arrives(0), firing.arrives(0), 1e-4, "its message runs as long either way");
    }

    @Test
    void aRuneWokenByAMessageLightsFromTheGlyphItReaches()
    {
        var complex = chain();
        var whole = ComplexFiring.of(complex, EdgeTracks.of(complex), 0);
        var woken = ComplexFiring.of(complex, EdgeTracks.of(complex), 1, 0, false);

        int reached = -1;
        for (int g = 0; g < whole.glyphs()[1].length; g++)
            if (Math.abs(whole.glyphs()[1][g] - whole.arrives(0)) < 1e-4)
                reached = g;
        assertTrue(reached >= 0);
        assertEquals(0, woken.glyphs()[1][reached], 1e-4);
    }

    @Test
    void firingsPlayingTogetherShowTheLatestLightToHaveCome()
    {
        var complex = chain();
        var first = ComplexFiring.of(complex, EdgeTracks.of(complex), 0, -1, false);
        var second = ComplexFiring.of(complex, EdgeTracks.of(complex), 0, -1, false);
        int glyph = ComplexFiring.first(complex.nodes().get(0).rune());

        var before = ComplexFiring.merge(java.util.List.of(first, second), new float[] { 0, 30 }, 10);
        assertEquals(0, before.glyphs()[0][glyph], 1e-4, "the second has not lit it yet");
        var after = ComplexFiring.merge(java.util.List.of(first, second), new float[] { 0, 30 }, 40);
        assertEquals(30, after.glyphs()[0][glyph], 1e-4, "the second lit it again");
        assertEquals(first.sent()[0] + 30, after.sent()[0], 1e-4);
    }
}
