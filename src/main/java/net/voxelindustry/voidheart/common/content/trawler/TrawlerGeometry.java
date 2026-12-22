package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The boxes a formed trawler is drawn and shaped with, in whole pixels of each block. Shared by the blocks' shapes and their generated models.
 * <p>
 * The cage is a ribcage of polished voidstone over the armillary's rings. A low collar lips the open middle; from its corners four posts climb, stepping
 * inward, to the top layer, where four arches carry them to the crown in the middle like a sternum. Four legs hold it up from the ground, one at each
 * corner two blocks out from the core, clear of the rings: each is a shaft ten pixels thick on a stepped plinth, leaning inward a pixel every half block
 * past a knuckle at its knee, and ends in a broad head whose bracket bites the collar's corner. Ravenous Gold shows only as thin inlays at the joints: along the collar's inner lip, at each knuckle where a post meets its arches, a band
 * round each leg's foot and knee and a pin on its head, and as a ring round the crown's socket, which holds the one small void glint.
 * <p>
 * Each piece is laid out once, for its place north of the middle or at its north-west corner, and turned to the others: the blocks' facing turns them the
 * way a blockstate's y rotation does. Every box lies in one block: its own, or for a leg's bracket the neighbours it reaches into toward the collar,
 * which only its model draws; its shape keeps to its own block.
 */
public final class TrawlerGeometry
{
    public enum Skin
    {
        /** Polished voidstone. */
        VOID,
        /** Cut Ravenous Gold, for the inlays. */
        GOLD,
        /** The crown's void glint, lit from within. */
        GLINT
    }

    /** A box in pixels of its block, from 0 to 16 on each axis. */
    public record Box(int x0, int y0, int z0, int x1, int y1, int z1, Skin skin)
    {
        /** The same box turned a quarter clockwise, seen from above, about the middle of its block. */
        public Box turned()
        {
            return new Box(16 - z1, y0, x0, 16 - z0, y1, x1, skin);
        }

        public Box turned(Direction facing)
        {
            var box = this;
            for (int turn = 0; turn < turns(facing); turn++)
                box = box.turned();
            return box;
        }

        public long volume()
        {
            return (long) (x1 - x0) * (y1 - y0) * (z1 - z0);
        }
    }

    /** The pieces a trawler is formed of, each in the shape it takes there. */
    public enum Piece
    {
        /** The collar's lip on a side of the open middle. */
        COLLAR_EDGE,
        /** The collar at a corner, with the foot of a post. */
        COLLAR_CORNER,
        /** A post climbing inward from a corner of the collar. */
        RIB_POST,
        /** An arch carrying two posts to the crown. */
        RIB_ARCH,
        /** A leg's foot on the ground, beside the armillary's base corner. */
        LEG_FOOT,
        /** A leg's second block up. */
        LEG_LOW,
        /** A leg's third block up. */
        LEG_MID,
        /** A leg's fourth block up, level with the rings' top. */
        LEG_HIGH,
        /** A leg's head beside the collar's corner, its bracket reaching into the collar's block. */
        LEG_HEAD,
        CROWN
    }

    private static final Map<Piece, List<Box>> CANONICAL = new EnumMap<>(Piece.class);

    /** How far a leg's bracket reaches past its block's inner corner, in pixels: into the collar's slab, which starts three pixels in. */
    public static final int BRACKET_REACH = 4;
    /** A leg's shaft, in pixels a side. */
    private static final int LEG_THICKNESS = 10;

    static
    {
        // North of the middle, the open middle lying south of it
        CANONICAL.put(Piece.COLLAR_EDGE, List.of(
                new Box(0, 0, 3, 16, 5, 16, Skin.VOID),
                new Box(0, 5, 12, 16, 7, 16, Skin.VOID),
                new Box(0, 7, 13, 16, 8, 15, Skin.GOLD)));

        // The north-west corner: the slab and lip meet both sides, and a post's foot rises at the outer corner
        CANONICAL.put(Piece.COLLAR_CORNER, List.of(
                new Box(3, 0, 3, 16, 5, 16, Skin.VOID),
                new Box(12, 5, 12, 16, 7, 16, Skin.VOID),
                new Box(13, 7, 13, 16, 8, 15, Skin.GOLD),
                new Box(13, 7, 15, 15, 8, 16, Skin.GOLD),
                new Box(3, 5, 3, 8, 6, 8, Skin.GOLD),
                new Box(3, 6, 3, 8, 16, 8, Skin.VOID)));

        // Stepping in from the foot to the block's inner corner, where a gold knuckle meets both arches above
        CANONICAL.put(Piece.RIB_POST, List.of(
                new Box(3, 0, 3, 8, 4, 8, Skin.VOID),
                new Box(6, 4, 6, 11, 8, 11, Skin.VOID),
                new Box(8, 8, 8, 13, 12, 13, Skin.VOID),
                new Box(11, 12, 11, 16, 15, 16, Skin.VOID),
                new Box(11, 15, 11, 16, 16, 16, Skin.GOLD)));

        // A stepped arch against the crown's side, its feet on the knuckles of the posts at either end
        CANONICAL.put(Piece.RIB_ARCH, List.of(
                new Box(0, 0, 11, 4, 4, 16, Skin.VOID),
                new Box(2, 4, 11, 6, 8, 16, Skin.VOID),
                new Box(4, 8, 11, 8, 11, 16, Skin.VOID),
                new Box(8, 8, 11, 12, 11, 16, Skin.VOID),
                new Box(10, 4, 11, 14, 8, 16, Skin.VOID),
                new Box(12, 0, 11, 16, 4, 16, Skin.VOID),
                new Box(5, 11, 11, 11, 14, 16, Skin.VOID)));

        // The legs stand at the north-west corner, the collar's corner block diagonally south-east of them. Each leans a pixel inward every half block
        CANONICAL.put(Piece.LEG_FOOT, List.of(
                new Box(0, 0, 0, 14, 3, 14, Skin.VOID),
                new Box(1, 3, 1, 13, 6, 13, Skin.VOID),
                new Box(2, 6, 2, 12, 7, 12, Skin.GOLD),
                new Box(2, 7, 2, 12, 16, 12, Skin.VOID)));
        // The knee: a knuckle wider than the shaft, over a gold band
        CANONICAL.put(Piece.LEG_LOW, List.of(
                new Box(2, 0, 2, 12, 8, 12, Skin.VOID),
                new Box(3, 8, 3, 13, 11, 13, Skin.VOID),
                new Box(3, 11, 3, 13, 12, 13, Skin.GOLD),
                new Box(2, 12, 2, 14, 16, 14, Skin.VOID)));
        CANONICAL.put(Piece.LEG_MID, leg(4));
        CANONICAL.put(Piece.LEG_HIGH, leg(5));

        // The bracket leaves the leg's head as a broad plate and reaches over the block's corner into the collar's slab, a pixel up from its underside so
        // no face lies on one of the slab's
        CANONICAL.put(Piece.LEG_HEAD, List.of(
                new Box(5, 0, 5, 16, 6, 16, Skin.VOID),
                new Box(16, 1, 7, 16 + BRACKET_REACH, 4, 16, Skin.VOID),
                new Box(7, 1, 16, 16, 4, 16 + BRACKET_REACH, Skin.VOID),
                new Box(16, 1, 16, 16 + BRACKET_REACH, 4, 16 + BRACKET_REACH, Skin.VOID),
                new Box(7, 6, 7, 14, 8, 14, Skin.VOID),
                new Box(9, 8, 9, 12, 9, 12, Skin.GOLD)));

        // A knot with an arm to each arch, a cap, and under it the socket: a gold ring round the glint the grapple's line hangs from
        CANONICAL.put(Piece.CROWN, List.of(
                new Box(4, 4, 4, 12, 14, 12, Skin.VOID),
                new Box(5, 14, 5, 11, 16, 11, Skin.VOID),
                new Box(5, 11, 0, 11, 14, 4, Skin.VOID),
                new Box(5, 11, 12, 11, 14, 16, Skin.VOID),
                new Box(0, 11, 5, 4, 14, 11, Skin.VOID),
                new Box(12, 11, 5, 16, 14, 11, Skin.VOID),
                new Box(5, 3, 5, 11, 4, 6, Skin.GOLD),
                new Box(5, 3, 10, 11, 4, 11, Skin.GOLD),
                new Box(5, 3, 6, 6, 4, 10, Skin.GOLD),
                new Box(10, 3, 6, 11, 4, 10, Skin.GOLD),
                new Box(6, 3, 6, 10, 4, 10, Skin.GLINT)));
    }

    private static final Map<Piece, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Piece.class);

    /** A leg's block of shaft, its lower half {@code inset} pixels in from the outer faces and its upper half one more. */
    private static List<Box> leg(int inset)
    {
        return List.of(
                new Box(inset, 0, inset, inset + LEG_THICKNESS, 8, inset + LEG_THICKNESS, Skin.VOID),
                new Box(inset + 1, 8, inset + 1, inset + 1 + LEG_THICKNESS, 16, inset + 1 + LEG_THICKNESS, Skin.VOID));
    }

    /** Whether a box lies in its own block, not a neighbour a bracket reaches into. */
    public static boolean isOwn(Box box)
    {
        return box.x0() >= 0 && box.x1() <= 16 && box.y0() >= 0 && box.y1() <= 16 && box.z0() >= 0 && box.z1() <= 16;
    }

    private TrawlerGeometry()
    {
    }

    /** Quarter turns from north, clockwise seen from above, as a blockstate's y rotation counts them. */
    public static int turns(Direction facing)
    {
        return switch (facing)
        {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** The piece's boxes as laid out north of the middle, or at the north-west corner. */
    public static List<Box> canonical(Piece piece)
    {
        return CANONICAL.get(piece);
    }

    /** The piece's boxes turned to face this way. */
    public static List<Box> boxes(Piece piece, Direction facing)
    {
        var out = new ArrayList<Box>();
        for (var box : CANONICAL.get(piece))
            out.add(box.turned(facing));
        return out;
    }

    public static VoxelShape shape(Piece piece, Direction facing)
    {
        return SHAPES.computeIfAbsent(piece, key -> new EnumMap<>(Direction.class)).computeIfAbsent(facing, key ->
        {
            var shape = Shapes.empty();
            for (var box : boxes(piece, key))
                if (isOwn(box))
                    shape = Shapes.or(shape, Shapes.box(box.x0() / 16D, box.y0() / 16D, box.z0() / 16D, box.x1() / 16D, box.y1() / 16D, box.z1() / 16D));
            return shape.optimize();
        });
    }
}
