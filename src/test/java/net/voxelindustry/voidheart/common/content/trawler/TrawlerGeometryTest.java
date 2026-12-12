package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerGeometry.Box;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerGeometry.Piece;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

import static org.assertj.core.api.Assertions.assertThat;

class TrawlerGeometryTest
{
    /** A box placed in the cage, in pixels from the crown block's corner. */
    private record Placed(int x0, int y0, int z0, int x1, int y1, int z1, String part)
    {
        static Placed of(Box box, int dx, int dy, int dz, String part)
        {
            return new Placed(dx * 16 + box.x0(), dy * 16 + box.y0(), dz * 16 + box.z0(), dx * 16 + box.x1(), dy * 16 + box.y1(), dz * 16 + box.z1(), part);
        }

        /** Sharing a patch of face: overlapping on two axes and meeting on the third. */
        boolean facesOnto(Placed other)
        {
            int open = 0;
            int meet = 0;
            for (int axis = 0; axis < 3; axis++)
            {
                int lo = Math.max(min(axis), other.min(axis));
                int hi = Math.min(max(axis), other.max(axis));
                if (hi > lo)
                    open++;
                else if (hi == lo)
                    meet++;
            }
            return open == 2 && meet == 1;
        }

        /** Touching at all, even along an edge. */
        boolean touches(Placed other)
        {
            for (int axis = 0; axis < 3; axis++)
            {
                if (Math.max(min(axis), other.min(axis)) > Math.min(max(axis), other.max(axis)))
                    return false;
            }
            return true;
        }

        int min(int axis)
        {
            return axis == 0 ? x0 : axis == 1 ? y0 : z0;
        }

        int max(int axis)
        {
            return axis == 0 ? x1 : axis == 1 ? y1 : z1;
        }
    }

    private static List<Placed> placed(Kind kind, Piece piece)
    {
        var out = new ArrayList<Placed>();
        for (var part : TrawlerLayout.parts())
        {
            if (kind != null && part.kind() != kind || piece != null && part.piece() != piece)
                continue;
            for (var box : TrawlerGeometry.boxes(part.piece(), part.facing()))
                out.add(Placed.of(box, part.offset().getX(), part.offset().getY(), part.offset().getZ(), part.offset().toShortString()));
        }
        return out;
    }

    private static List<Placed> crown()
    {
        return TrawlerGeometry.canonical(Piece.CROWN).stream().map(box -> Placed.of(box, 0, 0, 0, "crown")).toList();
    }

    /** Whether every box is joined to the first through others. */
    private static boolean connected(List<Placed> boxes, BiPredicate<Placed, Placed> joined)
    {
        var reached = new boolean[boxes.size()];
        var queue = new ArrayList<Integer>();
        reached[0] = true;
        queue.add(0);
        while (!queue.isEmpty())
        {
            var from = boxes.get(queue.removeLast());
            for (int i = 0; i < boxes.size(); i++)
            {
                if (!reached[i] && joined.test(from, boxes.get(i)))
                {
                    reached[i] = true;
                    queue.add(i);
                }
            }
        }
        for (var each : reached)
        {
            if (!each)
                return false;
        }
        return true;
    }

    /** Every box lies in one block: its own, or for a leg's bracket a neighbour toward the collar, never further than the bracket reaches. */
    @Test
    void everyBox_liesInOneBlockWithSomeSize()
    {
        for (var piece : Piece.values())
        {
            for (var facing : Direction.Plane.HORIZONTAL)
            {
                for (var box : TrawlerGeometry.boxes(piece, facing))
                {
                    assertThat(box.x1()).as("%s %s", piece, box).isGreaterThan(box.x0());
                    assertThat(box.y1()).as("%s %s", piece, box).isGreaterThan(box.y0());
                    assertThat(box.z1()).as("%s %s", piece, box).isGreaterThan(box.z0());
                    assertThat(Math.floorDiv(box.x0(), 16)).as("%s %s", piece, box).isEqualTo(Math.floorDiv(box.x1() - 1, 16));
                    assertThat(Math.floorDiv(box.z0(), 16)).as("%s %s", piece, box).isEqualTo(Math.floorDiv(box.z1() - 1, 16));
                    assertThat(box.y0()).as("%s %s", piece, box).isBetween(0, 15);
                    assertThat(box.y1()).as("%s %s", piece, box).isBetween(1, 16);
                    if (piece == Piece.LEG_HEAD)
                    {
                        assertThat(box.x0()).as("%s %s", piece, box).isGreaterThanOrEqualTo(-TrawlerGeometry.BRACKET_REACH);
                        assertThat(box.x1()).as("%s %s", piece, box).isLessThanOrEqualTo(16 + TrawlerGeometry.BRACKET_REACH);
                        assertThat(box.z0()).as("%s %s", piece, box).isGreaterThanOrEqualTo(-TrawlerGeometry.BRACKET_REACH);
                        assertThat(box.z1()).as("%s %s", piece, box).isLessThanOrEqualTo(16 + TrawlerGeometry.BRACKET_REACH);
                    }
                    else
                        assertThat(TrawlerGeometry.isOwn(box)).as("%s %s", piece, box).isTrue();
                }
            }
        }
    }

    /** Overlapping boxes would draw coplanar faces over each other and fight. */
    @Test
    void noPiece_overlapsItself()
    {
        for (var piece : Piece.values())
        {
            var boxes = TrawlerGeometry.canonical(piece);
            for (int i = 0; i < boxes.size(); i++)
            {
                for (int j = i + 1; j < boxes.size(); j++)
                {
                    var a = boxes.get(i);
                    var b = boxes.get(j);
                    boolean overlaps = Math.max(a.x0(), b.x0()) < Math.min(a.x1(), b.x1())
                                       && Math.max(a.y0(), b.y0()) < Math.min(a.y1(), b.y1())
                                       && Math.max(a.z0(), b.z0()) < Math.min(a.z1(), b.z1());
                    assertThat(overlaps).as("%s: %s and %s", piece, a, b).isFalse();
                }
            }
        }
    }

    @Test
    void turning_fourTimesComesBackAndKeepsVolume()
    {
        for (var piece : Piece.values())
        {
            for (var box : TrawlerGeometry.canonical(piece))
            {
                assertThat(box.turned().turned().turned().turned()).isEqualTo(box);
                assertThat(box.turned(Direction.EAST).volume()).isEqualTo(box.volume());
            }
        }
    }

    /** Turning matches a blockstate's y rotation: north goes east. */
    @Test
    void turning_takesTheNorthSideEast()
    {
        var north = new Box(0, 0, 0, 16, 1, 2, TrawlerGeometry.Skin.VOID);
        assertThat(north.turned(Direction.EAST)).isEqualTo(new Box(14, 0, 0, 16, 1, 16, TrawlerGeometry.Skin.VOID));
        assertThat(north.turned(Direction.SOUTH)).isEqualTo(new Box(0, 0, 14, 16, 1, 16, TrawlerGeometry.Skin.VOID));
        assertThat(north.turned(Direction.WEST)).isEqualTo(new Box(0, 0, 0, 2, 1, 16, TrawlerGeometry.Skin.VOID));
    }

    @Test
    void collar_closesIntoOneRingByItsFaces()
    {
        assertThat(connected(placed(Kind.COLLAR, null), Placed::facesOnto)).isTrue();
    }

    @Test
    void crownAndArches_holdTogetherByTheirFaces()
    {
        var boxes = new ArrayList<>(crown());
        boxes.addAll(placed(Kind.RIB, Piece.RIB_ARCH));
        assertThat(connected(boxes, Placed::facesOnto)).isTrue();
    }

    @Test
    void eachPost_standsOnTheCollarAndMeetsTwoArches()
    {
        var collar = placed(Kind.COLLAR, null);
        var arches = placed(Kind.RIB, Piece.RIB_ARCH);
        for (var part : TrawlerLayout.parts())
        {
            if (part.piece() != Piece.RIB_POST)
                continue;
            var post = placed(Kind.RIB, Piece.RIB_POST).stream().filter(box -> box.part().equals(part.offset().toShortString())).toList();
            assertThat(post.stream().anyMatch(box -> collar.stream().anyMatch(box::facesOnto))).as("post at %s on the collar", part.offset()).isTrue();
            var met = arches.stream().filter(arch -> post.stream().anyMatch(arch::touches)).map(Placed::part).distinct().count();
            assertThat(met).as("arches meeting the post at %s", part.offset()).isEqualTo(2);
        }
    }

    @Test
    void wholeCage_isOneBody()
    {
        var boxes = new ArrayList<>(crown());
        boxes.addAll(placed(null, null));
        assertThat(connected(boxes, Placed::touches)).isTrue();
    }

    /** Boxes of two blocks that overlap, as a leg's bracket does the collar's slab, must not have a face on one plane, or the two fight. */
    @Test
    void overlappingBoxes_shareNoPlane()
    {
        var boxes = new ArrayList<>(crown());
        boxes.addAll(placed(null, null));
        for (int i = 0; i < boxes.size(); i++)
        {
            for (int j = i + 1; j < boxes.size(); j++)
            {
                var a = boxes.get(i);
                var b = boxes.get(j);
                boolean overlaps = true;
                for (int axis = 0; axis < 3; axis++)
                    overlaps &= Math.max(a.min(axis), b.min(axis)) < Math.min(a.max(axis), b.max(axis));
                if (!overlaps)
                    continue;
                for (int axis = 0; axis < 3; axis++)
                {
                    assertThat(a.min(axis)).as("%s and %s", a, b).isNotEqualTo(b.min(axis));
                    assertThat(a.max(axis)).as("%s and %s", a, b).isNotEqualTo(b.max(axis));
                }
            }
        }
    }

    /** Each leg stands on the ground and its bracket bites into the slab of the collar's corner beside it. */
    @Test
    void eachLeg_standsOnTheGroundAndBitesTheCollar()
    {
        var collar = placed(Kind.COLLAR, Piece.COLLAR_CORNER);
        for (var part : TrawlerLayout.parts())
        {
            if (part.piece() == Piece.LEG_FOOT)
            {
                var foot = placed(Kind.RIB, Piece.LEG_FOOT).stream().filter(box -> box.part().equals(part.offset().toShortString())).toList();
                assertThat(foot.stream().mapToInt(Placed::y0).min().orElseThrow()).isEqualTo(-TrawlerLayout.CROWN_HEIGHT * 16);
            }
            if (part.piece() != Piece.LEG_HEAD)
                continue;
            var head = placed(Kind.RIB, Piece.LEG_HEAD).stream().filter(box -> box.part().equals(part.offset().toShortString())).toList();
            boolean bites = head.stream().anyMatch(box -> collar.stream().anyMatch(slab ->
            {
                for (int axis = 0; axis < 3; axis++)
                {
                    if (Math.max(box.min(axis), slab.min(axis)) >= Math.min(box.max(axis), slab.max(axis)))
                        return false;
                }
                return true;
            }));
            assertThat(bites).as("leg at %s bites its collar corner", part.offset()).isTrue();
        }
        var legs = new ArrayList<Placed>();
        for (var piece : Piece.values())
        {
            if (piece.name().startsWith("LEG"))
                legs.addAll(placed(Kind.RIB, piece));
        }
        // With the whole collar ring, every leg's blocks join into one body: no leg breaks between its blocks
        legs.addAll(placed(Kind.COLLAR, null));
        assertThat(connected(legs, Placed::touches)).isTrue();
    }

    /** Nothing of the trawler comes within the reach of the armillary's turning rings. */
    @Test
    void nothing_comesIntoTheRings()
    {
        double cx = TrawlerLayout.RINGS_MIDDLE_X * 16;
        double cy = (TrawlerLayout.RINGS_MIDDLE_Y - TrawlerLayout.CROWN_HEIGHT) * 16;
        double cz = TrawlerLayout.RINGS_MIDDLE_Z * 16;
        double reach = TrawlerLayout.RINGS_REACH * 16;
        var boxes = new ArrayList<>(crown());
        boxes.addAll(placed(null, null));
        for (var box : boxes)
        {
            double dx = Math.max(0, Math.max(box.x0() - cx, cx - box.x1()));
            double dy = Math.max(0, Math.max(box.y0() - cy, cy - box.y1()));
            double dz = Math.max(0, Math.max(box.z0() - cz, cz - box.z1()));
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("%s from the rings' middle", box).isGreaterThan(reach);
        }
    }

    /** The grapple's line hangs from the glint, so nothing may stand under it down to the collar's layer. */
    @Test
    void line_fallsClearFromTheGlint()
    {
        var glint = TrawlerGeometry.canonical(Piece.CROWN).stream().filter(box -> box.skin() == TrawlerGeometry.Skin.GLINT).findFirst().orElseThrow();
        var under = new Placed(glint.x0(), -48, glint.z0(), glint.x1(), glint.y0(), glint.z1(), "line");
        var boxes = new ArrayList<>(crown());
        boxes.addAll(placed(null, null));
        for (var box : boxes)
        {
            boolean inside = Math.max(box.x0(), under.x0()) < Math.min(box.x1(), under.x1())
                             && Math.max(box.y0(), under.y0()) < Math.min(box.y1(), under.y1())
                             && Math.max(box.z0(), under.z0()) < Math.min(box.z1(), under.z1());
            assertThat(inside).as("%s blocks the line", box).isFalse();
        }
    }
}
