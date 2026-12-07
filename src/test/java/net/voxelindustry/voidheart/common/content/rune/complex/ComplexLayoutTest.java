package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.SlateSize.GREATER;
import static net.voxelindustry.voidheart.common.content.rune.SlateSize.LESSER;
import static org.junit.jupiter.api.Assertions.*;

class ComplexLayoutTest
{
    private static final RuneFace FLOOR_START = RuneFace.of(4, 0, 4, Direction.UP);

    @Test
    void aSingleRuneTakesTheChosenFace()
    {
        var layout = ComplexLayout.solve(ComplexGraph.chain(LESSER), ComplexWorlds.surface(ComplexWorlds.floor(9, 9)), FLOOR_START);

        assertTrue(layout.complete());
        assertEquals(List.of(FLOOR_START), layout.nodes().getFirst());
    }

    @Test
    void aGreaterRuneTakesTwoByTwoFacesInOnePlaneAroundTheChosenFace()
    {
        var layout = ComplexLayout.solve(ComplexGraph.chain(GREATER), ComplexWorlds.surface(ComplexWorlds.floor(9, 9)), FLOOR_START);

        var node = layout.nodes().getFirst();
        assertEquals(4, node.size());
        assertTrue(node.contains(FLOOR_START));
        assertTrue(node.stream().allMatch(face -> face.facing() == Direction.UP && face.block().getY() == 0));
    }

    @Test
    void aChainOnOpenGroundStaysOnTheFloor()
    {
        var graph = ComplexGraph.chain(LESSER, GREATER, LESSER, LESSER, GREATER);
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(15, 15));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(7, 0, 7, Direction.UP));

        assertValid(graph, surface, layout);
        assertTrue(layout.covered().stream().allMatch(face -> face.facing() == Direction.UP));
    }

    @Test
    void aPinnedRuneCoversTheFaceItWasPinnedTo()
    {
        var graph = ComplexGraph.chain(LESSER, GREATER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(15, 15));
        var start = RuneFace.of(7, 0, 7, Direction.UP);
        var pin = RuneFace.of(12, 0, 3, Direction.UP);
        var free = ComplexLayout.solve(graph, surface, start);
        var layout = ComplexLayout.solve(graph, surface, start, ComplexLayout.Reach.DEFAULT, java.util.Map.of(1, pin));

        assertFalse(free.nodes().get(1).contains(pin), "left to itself the layout keeps the rune close by");
        assertValid(graph, surface, layout);
        assertTrue(layout.nodes().get(1).contains(pin));
        assertEquals(List.of(start), layout.nodes().getFirst());
    }

    @Test
    void aPinOutOfReachRefusesTheLayout()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(15, 15));
        var start = RuneFace.of(7, 0, 7, Direction.UP);

        var off = ComplexLayout.solve(graph, surface, start, ComplexLayout.Reach.DEFAULT, java.util.Map.of(1, RuneFace.of(30, 0, 30, Direction.UP)));
        assertEquals(ComplexLayout.Refusal.ROOM, off.refusal());
        var onTheFirst = ComplexLayout.solve(graph, surface, start, ComplexLayout.Reach.DEFAULT, java.util.Map.of(1, start));
        assertFalse(onTheFirst.complete(), "a rune can't be pinned under another");
    }

    @Test
    void joinedNodesLieCloseTogether()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(15, 15));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(7, 0, 7, Direction.UP));

        assertValid(graph, surface, layout);
        for (var line : layout.lines())
            assertEquals(1, line.size(), "neighbours keep a single face between them");
    }

    @Test
    void inAHoleItFillsTheFloorFirstThenWrapsTheWalls()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(3, 3, 3));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 0, 1, Direction.UP));

        assertValid(graph, surface, layout);
        var floorNodes = layout.nodes().stream().filter(node -> node.getFirst().facing() == Direction.UP).count();
        var walls = new HashSet<Direction>();
        for (var node : layout.nodes())
            if (node.getFirst().facing() != Direction.UP)
                walls.add(node.getFirst().facing());
        assertTrue(floorNodes >= 2, "the floor is used first");
        assertTrue(walls.size() >= 3, "it wraps several walls, not just one: " + walls);
        for (var node : layout.nodes())
            for (var face : node)
                assertTrue(face.block().getY() >= 0 && face.facing() != Direction.DOWN);
    }

    @Test
    void theFloorIsFilledBeforeAnyWallIsUsed()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(5, 5, 3));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(2, 0, 2, Direction.UP));

        assertValid(graph, surface, layout);
        assertTrue(layout.nodes().stream().allMatch(node -> node.getFirst().facing() == Direction.UP));
    }

    @Test
    void startingOnAWallItFoldsOntoTheFloor()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(3, 3, 2));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 1, -1, Direction.SOUTH));

        assertValid(graph, surface, layout);
        assertEquals(Direction.SOUTH, layout.nodes().getFirst().getFirst().facing());
        assertTrue(layout.nodes().stream().anyMatch(node -> node.getFirst().facing() != Direction.SOUTH));
    }

    @Test
    void itNeverWrapsAroundAnOuterEdge()
    {
        var solid = ComplexWorlds.floor(3, 3);
        var surface = ComplexWorlds.surface(solid);
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 0, 1, Direction.UP));

        assertFalse(layout.complete());
        assertEquals(ComplexLayout.Refusal.ROOM, layout.refusal());
        assertTrue(layout.nodes().stream().filter(node -> node != null).allMatch(node -> node.getFirst().facing() == Direction.UP));
    }

    @Test
    void withNoFoldsAllowedItKeepsToItsPlane()
    {
        var graph = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(3, 3, 3));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 0, 1, Direction.UP), new ComplexLayout.Reach(0, 16));

        assertEquals(ComplexLayout.Refusal.ROOM, layout.refusal());
        assertEquals(5, layout.stuck(), "a 3x3 floor holds five single runes, on its centre and corners");
        for (int node = 0; node < 5; node++)
            assertNotNull(layout.nodes().get(node), "what fit stays laid, for the ghost to show");
        assertNull(layout.nodes().get(5));
    }

    @Test
    void aFaceOutOfReachIsRefusedAtTheStart()
    {
        var surface = ComplexWorlds.surface(ComplexWorlds.floor(3, 3));
        var layout = ComplexLayout.solve(ComplexGraph.chain(LESSER), surface, RuneFace.of(1, 1, 1, Direction.UP));

        assertEquals(ComplexLayout.Refusal.START, layout.refusal());
    }

    @Test
    void aGreaterRuneNeedsTwoByTwoFacesAtTheStart()
    {
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(1, 1, 2));
        var layout = ComplexLayout.solve(ComplexGraph.chain(GREATER), surface, RuneFace.of(0, 0, 0, Direction.UP));

        assertEquals(ComplexLayout.Refusal.START, layout.refusal());
    }

    @Test
    void aBranchingGraphGetsEveryLine()
    {
        var graph = new ComplexGraph(List.of(GREATER, LESSER, LESSER, LESSER, GREATER),
                List.of(new ComplexGraph.Edge(0, 1), new ComplexGraph.Edge(0, 2), new ComplexGraph.Edge(0, 3),
                        new ComplexGraph.Edge(1, 4), new ComplexGraph.Edge(2, 4), new ComplexGraph.Edge(3, 4)));
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(6, 6, 4));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(2, 0, 2, Direction.UP));

        assertValid(graph, surface, layout);
    }

    @Test
    void theSameInputsGiveTheSameLayout()
    {
        var graph = ComplexGraph.chain(LESSER, GREATER, LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(4, 4, 3));
        var start = RuneFace.of(1, 0, 1, Direction.UP);

        assertEquals(ComplexLayout.solve(graph, surface, start), ComplexLayout.solve(graph, surface, start));
    }

    @Test
    void anInnerCornerJoinsTheFloorToItsWall()
    {
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(2, 2, 2));
        var steps = surface.steps(RuneFace.of(0, 0, 0, Direction.UP));

        assertTrue(steps.contains(new FaceSurface.Step(RuneFace.of(-1, 1, 0, Direction.EAST), true)));
        assertTrue(steps.contains(new FaceSurface.Step(RuneFace.of(0, 1, -1, Direction.SOUTH), true)));
        assertTrue(steps.contains(new FaceSurface.Step(RuneFace.of(1, 0, 0, Direction.UP), false)));
        assertEquals(4, steps.size());
    }

    @Test
    void edgesMustJoinRealNodes()
    {
        assertThrows(IllegalArgumentException.class, () -> new ComplexGraph(List.of(LESSER), List.of(new ComplexGraph.Edge(0, 1))));
        assertThrows(IllegalArgumentException.class, () -> new ComplexGraph(List.<SlateSize>of(), List.of()));
    }

    /** Every node laid on reachable faces in one plane, nodes apart with a face between them, and each line a walk from one node to the other. */
    static void assertValid(ComplexGraph graph, FaceSurface surface, ComplexLayout layout)
    {
        assertTrue(layout.complete(), () -> "refused " + layout.refusal() + " at " + layout.stuck());
        var owner = new HashMap<RuneFace, Integer>();
        for (int node = 0; node < graph.nodes().size(); node++)
        {
            var faces = layout.nodes().get(node);
            assertEquals(graph.span(node) * graph.span(node), faces.size());
            var facing = faces.getFirst().facing();
            for (var face : faces)
            {
                assertTrue(surface.has(face));
                assertEquals(facing, face.facing(), "a node keeps to one plane");
                assertNull(owner.put(face, node), "nodes never overlap");
            }
        }
        for (var entry : owner.entrySet())
            for (var step : surface.steps(entry.getKey()))
            {
                var other = owner.get(step.face());
                assertTrue(other == null || other.equals(entry.getValue()), "nodes keep a face between them");
            }
        for (int edge = 0; edge < graph.edges().size(); edge++)
        {
            var from = Set.copyOf(layout.nodes().get(graph.edges().get(edge).from()));
            var to = Set.copyOf(layout.nodes().get(graph.edges().get(edge).to()));
            var line = layout.lines().get(edge);
            RuneFace previous = null;
            for (var face : line)
            {
                assertFalse(owner.containsKey(face), "lines run between nodes, not over them");
                assertTrue(previous == null ? touches(surface, from, face) : joined(surface, previous, face));
                previous = face;
            }
            assertTrue(previous == null ? from.stream().anyMatch(face -> touches(surface, to, face)) : touches(surface, to, previous));
        }
    }

    private static boolean touches(FaceSurface surface, Set<RuneFace> node, RuneFace face)
    {
        return node.stream().anyMatch(own -> joined(surface, own, face));
    }

    private static boolean joined(FaceSurface surface, RuneFace a, RuneFace b)
    {
        return surface.steps(a).stream().anyMatch(step -> step.face().equals(b));
    }
}
