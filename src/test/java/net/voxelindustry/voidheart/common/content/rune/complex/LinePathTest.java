package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.SlateSize.LESSER;
import static org.junit.jupiter.api.Assertions.*;

class LinePathTest
{
    @Test
    void aLineEntersEachFaceFromWhereItCameAndTurnsWhereItMust()
    {
        var from = List.of(RuneFace.of(0, 0, 0, Direction.UP));
        var line = List.of(RuneFace.of(1, 0, 0, Direction.UP), RuneFace.of(1, 0, 1, Direction.UP));
        var to = List.of(RuneFace.of(2, 0, 1, Direction.UP));
        var path = LinePath.of(from, line, to);

        assertEquals(List.of(new LinePath.Crossing(line.get(0), Direction.WEST, Direction.SOUTH),
                new LinePath.Crossing(line.get(1), Direction.NORTH, Direction.EAST)), path);
        assertTrue(path.get(0).turns());
    }

    @Test
    void aLineFoldsOntoAWall()
    {
        var from = List.of(RuneFace.of(0, 0, 0, Direction.UP));
        var line = List.of(RuneFace.of(1, 0, 0, Direction.UP), RuneFace.of(2, 1, 0, Direction.WEST));
        var to = List.of(RuneFace.of(2, 2, 0, Direction.WEST));
        var path = LinePath.of(from, line, to);

        assertEquals(List.of(new LinePath.Crossing(line.get(0), Direction.WEST, Direction.EAST),
                new LinePath.Crossing(line.get(1), Direction.DOWN, Direction.UP)), path);
        assertFalse(path.get(1).turns());
    }

    @Test
    void everyLineOfAComplexWrappingAPitJoinsUp()
    {
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(3, 3, 3));
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 0, 1, Direction.UP));
        assertTrue(layout.complete());

        for (int edge = 0; edge < graph.edges().size(); edge++)
        {
            var joined = graph.edges().get(edge);
            var path = LinePath.of(layout.nodes().get(joined.from()), layout.lines().get(edge), layout.nodes().get(joined.to()));
            assertNotNull(path);
            for (int i = 1; i < path.size(); i++)
            {
                assertEquals(path.get(i - 1).out(), path.get(i - 1).face().toward(path.get(i).face()), "each face leads on to the next");
                assertEquals(path.get(i).in(), path.get(i).face().toward(path.get(i - 1).face()), "and each is entered from the last");
            }
        }
    }

    @Test
    void facesThatDontJoinGiveNoPath()
    {
        var from = List.of(RuneFace.of(0, 0, 0, Direction.UP));

        assertNull(LinePath.of(from, List.of(RuneFace.of(5, 0, 0, Direction.UP)), from));
    }
}
