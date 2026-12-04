package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.SlateSize.GREATER;
import static net.voxelindustry.voidheart.common.content.rune.SlateSize.LESSER;
import static org.junit.jupiter.api.Assertions.*;

class EdgeTracksTest
{
    private static final double EPSILON = 1e-6;

    @Test
    void tracksRunStraightAndBendSquareFromRimToRim()
    {
        var graph = ComplexGraph.chain(LESSER, GREATER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        var surface = ComplexWorlds.surface(ComplexWorlds.pit(4, 4, 3));
        var layout = ComplexLayout.solve(graph, surface, RuneFace.of(1, 0, 1, Direction.UP));
        assertTrue(layout.complete());
        var complex = LaidComplex.of(0, SampleRunes.forNodes(graph.nodes()), graph, layout);

        var tracks = EdgeTracks.of(complex);
        for (int i = 0; i < tracks.size(); i++)
        {
            var track = tracks.get(i);
            assertNotNull(track);
            for (int p = 1; p < track.size(); p++)
                assertSquare(track.get(p - 1).at(), track.get(p).at());
            var line = complex.lines().get(i);
            assertOnRim(complex.nodes().get(line.from()), track.getFirst().at());
            assertOnRim(complex.nodes().get(line.to()), track.getLast().at());
            assertFromAGlyphsMiddle(complex.nodes().get(line.from()), track.get(0).at(), track.get(1).at());
            assertFromAGlyphsMiddle(complex.nodes().get(line.to()), track.getLast().at(), track.get(track.size() - 2).at());
        }
    }

    @Test
    void edgesSharingFacesRunInParallelLanes()
    {
        var runes = SampleRunes.forNodes(List.of(LESSER, LESSER, LESSER, LESSER));
        var corridor = List.of(RuneFace.of(1, 0, 0, Direction.UP), RuneFace.of(2, 0, 0, Direction.UP), RuneFace.of(3, 0, 0, Direction.UP));
        var complex = new LaidComplex(0,
                List.of(new LaidComplex.Node(runes.get(0), List.of(RuneFace.of(0, 0, 0, Direction.UP))),
                        new LaidComplex.Node(runes.get(1), List.of(RuneFace.of(4, 0, 0, Direction.UP))),
                        new LaidComplex.Node(runes.get(2), List.of(RuneFace.of(1, 0, 1, Direction.UP))),
                        new LaidComplex.Node(runes.get(3), List.of(RuneFace.of(3, 0, 1, Direction.UP)))),
                List.of(new LaidComplex.Line(0, 1, corridor), new LaidComplex.Line(2, 3, corridor)));

        var tracks = EdgeTracks.of(complex);
        var straight = zOn(tracks.get(0), 2.5);
        var bent = zOn(tracks.get(1), 2.5);
        assertTrue(Math.abs(straight - bent) >= EdgeTracks.LANE - EPSILON, "side by side on the face both cross, a lane apart");
        for (var track : tracks)
            for (int p = 1; p < track.size(); p++)
                assertSquare(track.get(p - 1).at(), track.get(p).at());
    }

    @Test
    void edgesRunningOppositeWaysStillTakeTheirOwnLanes()
    {
        var runes = SampleRunes.forNodes(List.of(LESSER, LESSER, LESSER, LESSER));
        var corridor = List.of(RuneFace.of(1, 0, 0, Direction.UP), RuneFace.of(2, 0, 0, Direction.UP), RuneFace.of(3, 0, 0, Direction.UP));
        var back = List.of(corridor.get(2), corridor.get(1), corridor.get(0));
        var complex = new LaidComplex(0,
                List.of(new LaidComplex.Node(runes.get(0), List.of(RuneFace.of(0, 0, 0, Direction.UP))),
                        new LaidComplex.Node(runes.get(1), List.of(RuneFace.of(4, 0, 0, Direction.UP))),
                        new LaidComplex.Node(runes.get(2), List.of(RuneFace.of(1, 0, 1, Direction.UP))),
                        new LaidComplex.Node(runes.get(3), List.of(RuneFace.of(3, 0, 1, Direction.UP)))),
                List.of(new LaidComplex.Line(0, 1, corridor), new LaidComplex.Line(3, 2, back)));

        var tracks = EdgeTracks.of(complex);
        assertTrue(Math.abs(zOn(tracks.get(0), 2.5) - zOn(tracks.get(1), 2.5)) >= EdgeTracks.LANE - EPSILON);
    }

    @Test
    void aTrackTurningOnceIsASingleSquareBendFromGlyphToGlyph()
    {
        var runes = SampleRunes.forNodes(List.of(LESSER, LESSER));
        var line = List.of(RuneFace.of(1, 0, 0, Direction.UP), RuneFace.of(2, 0, 0, Direction.UP), RuneFace.of(2, 0, 1, Direction.UP));
        var complex = new LaidComplex(0,
                List.of(new LaidComplex.Node(runes.get(0), List.of(RuneFace.of(0, 0, 0, Direction.UP))),
                        new LaidComplex.Node(runes.get(1), List.of(RuneFace.of(2, 0, 2, Direction.UP)))),
                List.of(new LaidComplex.Line(0, 1, line)));

        var track = EdgeTracks.of(complex).getFirst();
        int bends = 0;
        for (int p = 1; p < track.size() - 1; p++)
        {
            var before = track.get(p).at().subtract(track.get(p - 1).at());
            var after = track.get(p + 1).at().subtract(track.get(p).at());
            if (before.lengthSqr() > EPSILON && after.lengthSqr() > EPSILON && before.normalize().dot(after.normalize()) < 0.999)
                bends++;
        }
        assertEquals(1, bends, "an L between the runes, not " + track);
    }

    @Test
    void tracksNeverRunOverEachOther()
    {
        var star = new ComplexGraph(List.of(GREATER, LESSER, LESSER, GREATER, LESSER),
                List.of(new ComplexGraph.Edge(0, 1), new ComplexGraph.Edge(0, 2), new ComplexGraph.Edge(0, 3), new ComplexGraph.Edge(0, 4)));
        var chain = ComplexGraph.chain(LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER, LESSER);
        assertApart(star, ComplexWorlds.surface(ComplexWorlds.floor(13, 13)), RuneFace.of(6, 0, 6, Direction.UP));
        assertApart(star, ComplexWorlds.surface(ComplexWorlds.floor(7, 7)), RuneFace.of(3, 0, 3, Direction.UP));
        assertApart(chain, ComplexWorlds.surface(ComplexWorlds.pit(3, 3, 3)), RuneFace.of(1, 0, 1, Direction.UP));
    }

    private static void assertApart(ComplexGraph graph, FaceSurface surface, RuneFace start)
    {
        var layout = ComplexLayout.solve(graph, surface, start);
        assertTrue(layout.complete());
        var tracks = EdgeTracks.of(LaidComplex.of(0, SampleRunes.forNodes(graph.nodes()), graph, layout));
        for (var track : tracks)
            assertNoSmallSteps(track);
        for (int a = 0; a < tracks.size(); a++)
            for (int b = a + 1; b < tracks.size(); b++)
                for (int i = 1; i < tracks.get(a).size(); i++)
                    for (int j = 1; j < tracks.get(b).size(); j++)
                        assertNotAlongside(tracks.get(a).get(i - 1), tracks.get(a).get(i), tracks.get(b).get(j - 1), tracks.get(b).get(j));
    }

    /** A piece between two square bends on one face is a step across, and must be at least a slate cell, or it reads as the line breaking. */
    private static void assertNoSmallSteps(List<LinePath.Point> track)
    {
        for (int p = 1; p + 2 < track.size(); p++)
        {
            var a = track.get(p - 1).at();
            var b = track.get(p).at();
            var c = track.get(p + 1).at();
            var d = track.get(p + 2).at();
            if (track.get(p - 1).normal() != track.get(p + 2).normal() || b.distanceTo(c) < EPSILON || a.distanceTo(b) < EPSILON || c.distanceTo(d) < EPSILON)
                continue;
            boolean bendsBefore = Math.abs(b.subtract(a).normalize().dot(c.subtract(b).normalize())) < 0.5;
            boolean bendsAfter = Math.abs(c.subtract(b).normalize().dot(d.subtract(c).normalize())) < 0.5;
            if (bendsBefore && bendsAfter)
                assertTrue(b.distanceTo(c) >= 0.25 - EPSILON, "a step of " + b.distanceTo(c) + " from " + b + " to " + c);
        }
    }

    /** Two pieces running the same way on the same face, side by side for some of their length, must keep a lane apart. */
    private static void assertNotAlongside(LinePath.Point a0, LinePath.Point a1, LinePath.Point b0, LinePath.Point b1)
    {
        if (a0.normal() != a1.normal() || b0.normal() != b1.normal() || a0.normal() != b0.normal())
            return;
        var da = a1.at().subtract(a0.at());
        var db = b1.at().subtract(b0.at());
        if (da.lengthSqr() < EPSILON || db.lengthSqr() < EPSILON || Math.abs(da.normalize().dot(db.normalize())) < 0.999)
            return;
        var along = da.normalize();
        var normal = new Vec3(a0.normal().getStepX(), a0.normal().getStepY(), a0.normal().getStepZ());
        if (Math.abs(a0.at().subtract(b0.at()).dot(normal)) > EPSILON)
            return;
        var across = normal.cross(along);
        double a0s = a0.at().dot(along), a1s = a1.at().dot(along), b0s = b0.at().dot(along), b1s = b1.at().dot(along);
        double overlap = Math.min(Math.max(a0s, a1s), Math.max(b0s, b1s)) - Math.max(Math.min(a0s, a1s), Math.min(b0s, b1s));
        if (overlap <= EPSILON)
            return;
        double apart = Math.abs(a0.at().subtract(b0.at()).dot(across));
        assertTrue(apart >= EdgeTracks.LANE - EPSILON, "tracks run over each other from " + a0.at() + " to " + a1.at() + " and " + b0.at() + " to " + b1.at());
    }

    @Test
    void aTrackMeetingNoRimHeadOnStepsRoundToTheNearest()
    {
        var rims = List.of(PieceOutline.loop(java.util.Set.of(new net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell(2, 2)), 0));
        var points = RimEntry.towards(rims, new PieceOutline.Point(0.5, 0), 0, 1, 0.125, 0.25);

        assertEquals(List.of(new PieceOutline.Point(0.5, 1.875), new PieceOutline.Point(2, 1.875), new PieceOutline.Point(2, 2)), points);
        assertEquals(List.of(new PieceOutline.Point(2.5, 2)), RimEntry.towards(rims, new PieceOutline.Point(2.5, 0), 0, 1, 0.125, 0.25));
    }

    @Test
    void aTrackNeverThreadsTheSeamBetweenTwoGlyphs()
    {
        var cell = (java.util.function.BiFunction<Integer, Integer, net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell>)
                net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell::new;
        var rims = List.of(PieceOutline.loop(java.util.Set.of(cell.apply(0, 2), cell.apply(1, 2)), 0.03),
                PieceOutline.loop(java.util.Set.of(cell.apply(2, 2), cell.apply(3, 2)), 0.03));
        var points = RimEntry.towards(rims, new PieceOutline.Point(2, 0), 0, 1, 0.125, 0.375);

        assertEquals(2.03, points.getLast().y(), 1e-9, "it stops at the glyphs' front, not between them");
    }

    /** The middle of a track's points over the face at this x, on the ground. */
    private static double zOn(List<LinePath.Point> track, double x)
    {
        for (int p = 1; p < track.size(); p++)
        {
            var a = track.get(p - 1).at();
            var b = track.get(p).at();
            if (Math.abs(a.z - b.z) < EPSILON && Math.min(a.x, b.x) <= x && Math.max(a.x, b.x) >= x)
                return a.z;
        }
        throw new AssertionError("No run across x " + x + " in " + track);
    }

    private static void assertSquare(Vec3 a, Vec3 b)
    {
        int moved = (Math.abs(a.x - b.x) > EPSILON ? 1 : 0) + (Math.abs(a.y - b.y) > EPSILON ? 1 : 0) + (Math.abs(a.z - b.z) > EPSILON ? 1 : 0);
        assertTrue(moved <= 1, "a slanted piece from " + a + " to " + b);
    }

    /** The piece of track at a rune's rim runs in line with the middle of one of its glyphs. */
    private static void assertFromAGlyphsMiddle(LaidComplex.Node node, Vec3 rim, Vec3 next)
    {
        var square = NodeSquare.of(node);
        var a = square.cells(rim);
        var b = square.cells(next);
        boolean alongX = Math.abs(a.y() - b.y()) < EPSILON;
        for (var placement : node.rune().placements())
        {
            var middle = EdgeTracks.middle(placement.cells());
            if (alongX ? Math.abs(a.y() - middle.y()) < EPSILON : Math.abs(a.x() - middle.x()) < EPSILON)
                return;
        }
        fail("the track meets the rim at " + a + ", in line with no glyph's middle");
    }

    private static void assertOnRim(LaidComplex.Node node, Vec3 point)
    {
        var square = NodeSquare.of(node);
        var cells = square.cells(point);
        double best = Double.MAX_VALUE;
        for (var rim : PieceOutline.rims(node.rune()))
            best = Math.min(best, PieceOutline.nearest(rim, cells).distance(cells));
        assertEquals(0, best, EPSILON, "the track should end on a rim, not at " + cells);
    }
}
