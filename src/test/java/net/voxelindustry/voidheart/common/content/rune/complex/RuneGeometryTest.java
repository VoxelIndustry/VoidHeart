package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RuneGeometryTest
{
    @Test
    void anLShapedPieceHasSixCornersRoundItsRim()
    {
        var loop = PieceOutline.loop(Set.of(new Cell(0, 0), new Cell(0, 1), new Cell(1, 1)), 0);

        assertEquals(List.of(new PieceOutline.Point(0, 0), new PieceOutline.Point(1, 0), new PieceOutline.Point(1, 1), new PieceOutline.Point(2, 1),
                new PieceOutline.Point(2, 2), new PieceOutline.Point(0, 2)), loop);
        assertEquals(8, PieceOutline.length(loop), 1e-9);
    }

    @Test
    void anInsetRimRunsInsideThePiece()
    {
        var loop = PieceOutline.loop(Set.of(new Cell(0, 0), new Cell(0, 1), new Cell(1, 1)), 0.1);

        assertEquals(new PieceOutline.Point(0.1, 0.1), loop.get(0));
        assertEquals(new PieceOutline.Point(0.9, 1.1), loop.get(2), "the inner corner moves into the piece too");
        assertEquals(new PieceOutline.Point(1.9, 1.9), loop.get(4));
    }

    @Test
    void theRimIsWalkedAndNearedAlongItsEdges()
    {
        var loop = PieceOutline.loop(Set.of(new Cell(0, 0)), 0);

        assertEquals(new PieceOutline.Point(1, 0.5), PieceOutline.along(loop, 1.5));
        assertEquals(new PieceOutline.Point(1, 0.3), PieceOutline.nearest(loop, new PieceOutline.Point(3, 0.3)));
    }

    @Test
    void everyGlyphsRimClosesRoundAllItsCells()
    {
        for (var glyph : Glyph.values())
            for (int rotation = 0; rotation < 4; rotation++)
            {
                var placement = new Rune.Placement(glyph, 0, 0, rotation);
                var loop = PieceOutline.loop(placement.cells(), 0);
                int edges = 0;
                for (var cell : placement.cells())
                    for (var next : List.of(new Cell(cell.x() + 1, cell.y()), new Cell(cell.x() - 1, cell.y()), new Cell(cell.x(), cell.y() + 1), new Cell(cell.x(), cell.y() - 1)))
                        if (!placement.cells().contains(next))
                            edges++;
                assertEquals(edges, PieceOutline.length(loop), 1e-9, glyph + " turned " + rotation);
            }
    }

    @Test
    void aRuneOnTheGroundReadsWithItsTopToTheNorth()
    {
        var rune = Rune.blank(SlateSize.LESSER);
        var square = NodeSquare.of(new LaidComplex.Node(rune, List.of(RuneFace.of(0, 0, 0, Direction.UP))));

        assertEquals(new Vec3(0, 1, 0), square.at(0, 0));
        assertEquals(new Vec3(1, 1, 1), square.at(4, 4));
        assertEquals(new PieceOutline.Point(2, 2), square.cells(new Vec3(0.5, 1, 0.5)));
    }

    @Test
    void aRuneOnANorthFacingWallIsNotMirrored()
    {
        var rune = Rune.blank(SlateSize.LESSER);
        var square = NodeSquare.of(new LaidComplex.Node(rune, List.of(RuneFace.of(0, 0, 0, Direction.NORTH))));

        // Seen from the north, looking south, the viewer's right is west and the slate's top is up
        assertEquals(new Vec3(1, 1, 0), square.at(0, 0));
        assertEquals(new Vec3(0, 0, 0), square.at(4, 4));
    }

    @Test
    void aGreaterRuneLiesCentredOnItsFaces()
    {
        var rune = Rune.blank(SlateSize.GREATER);
        var faces = List.of(RuneFace.of(0, 0, 0, Direction.UP), RuneFace.of(1, 0, 0, Direction.UP), RuneFace.of(0, 0, 1, Direction.UP), RuneFace.of(1, 0, 1, Direction.UP));
        var square = NodeSquare.of(new LaidComplex.Node(rune, faces));

        assertEquals(new Vec3(0.375, 1, 0.375), square.at(0, 0));
        assertEquals(new Vec3(1.625, 1, 1.625), square.at(5, 5));
    }
}
