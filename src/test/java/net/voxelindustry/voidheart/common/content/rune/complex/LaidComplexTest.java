package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.SlateSize.GREATER;
import static net.voxelindustry.voidheart.common.content.rune.SlateSize.LESSER;
import static org.junit.jupiter.api.Assertions.*;

class LaidComplexTest
{
    @Test
    void facesKnowTheEdgeTheyShare()
    {
        var floor = RuneFace.of(0, 0, 0, Direction.UP);

        assertEquals(Direction.EAST, floor.toward(RuneFace.of(1, 0, 0, Direction.UP)));
        assertEquals(Direction.NORTH, floor.toward(RuneFace.of(0, 1, -1, Direction.SOUTH)), "the wall rising at the floor's north edge");
        assertEquals(Direction.DOWN, RuneFace.of(0, 1, -1, Direction.SOUTH).toward(floor), "and back down from the wall");
        assertNull(floor.toward(RuneFace.of(1, 0, 1, Direction.UP)), "corners don't join");
        assertNull(floor.toward(RuneFace.of(0, 0, 0, Direction.NORTH)), "outer edges don't join");
    }

    @Test
    void aLaidComplexKeepsEachNodesRuneAndItsLines()
    {
        var graph = ComplexGraph.chain(LESSER, GREATER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(11, 11));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(5, 0, 5, Direction.UP));
        var runes = SampleRunes.forNodes(graph.nodes());
        var laid = LaidComplex.of(7, runes, graph, layout);

        assertEquals(3, laid.nodes().size());
        assertEquals(runes.get(1), laid.nodes().get(1).rune());
        assertEquals(2, laid.nodes().get(1).span());
        assertEquals(List.of(new LaidComplex.Line(0, 1, layout.lines().get(0)), new LaidComplex.Line(1, 2, layout.lines().get(1))), laid.lines());
        assertEquals(laid, LaidComplex.CODEC.parse(JsonOps.INSTANCE, LaidComplex.CODEC.encodeStart(JsonOps.INSTANCE, laid).getOrThrow()).getOrThrow());
    }

    @Test
    void aRunesKeyIsKeptWithTheComplex()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER);
        var layout = ComplexLayout.solve(graph, ComplexWorlds.surface(ComplexWorlds.floor(7, 7)), RuneFace.of(3, 0, 3, Direction.UP));
        var laid = LaidComplex.of(3, SampleRunes.forNodes(graph.nodes()), graph, layout);
        var sapling = Identifier.withDefaultNamespace("spruce_sapling");
        var keyed = new LaidComplex(laid.id(), List.of(laid.nodes().get(0).keyed(sapling), laid.nodes().get(1)), laid.lines());

        assertNull(laid.nodes().get(0).key());
        assertEquals(sapling, keyed.nodes().get(0).key());
        assertEquals(keyed, LaidComplex.CODEC.parse(JsonOps.INSTANCE, LaidComplex.CODEC.encodeStart(JsonOps.INSTANCE, keyed).getOrThrow()).getOrThrow());
        assertNotEquals(laid, keyed);
    }

    @Test
    void aRefusedLayoutLeavesOutWhatNeverFit()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(3, 3));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 0, 1, Direction.UP));
        var laid = LaidComplex.of(-1, SampleRunes.forNodes(graph.nodes()), graph, layout);

        assertFalse(layout.complete());
        assertEquals(5, laid.nodes().size());
        assertTrue(laid.lines().isEmpty());
    }

    @Test
    void sampleRunesFillTheirSlates()
    {
        var runes = SampleRunes.forNodes(List.of(LESSER, GREATER, LESSER, LESSER, LESSER, LESSER));
        for (var rune : runes)
            assertTrue(rune.placements().size() >= 2 && rune.single(GlyphRole.ELEMENT).isPresent(), () -> "too few glyphs fit on " + rune);
        assertNotEquals(runes.get(0), runes.get(2));
    }
}
