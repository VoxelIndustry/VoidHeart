package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The boxes a formed well is drawn and shaped with. Shared by the blocks' shapes and their generated models. Pure, so it is unit tested.
 * <p>
 * The whole well is laid out once, its mirror facing north, in pixels from the low north-west corner of its three blocks a side, and each block takes the
 * part of every box that lies in it. It reads as a well's mouth laid on its side: a thin rim round a deep mirror, and behind it a shaft stepping in
 * toward its throat, held at its four edges by stays that lean in with it. Ascended Orichalcum shows only as a thin line round the mirror's lip, a
 * band on each stay and the ring of the throat, which holds the one small glint.
 */
public final class WellGeometry
{
    public enum Skin
    {
        /** Dark stone, the rim and the shaft. */
        CASING,
        /** The stays' stone, dressed smoother. */
        STAY,
        /** What lies behind the mirror: black glass. */
        GLASS,
        /** Ascended Orichalcum, for the inlays. */
        METAL,
        /** The throat's glint, lit from within. */
        GLINT;

        public String key()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A box in pixels, with the faces it shows. */
    public record Box(int x0, int y0, int z0, int x1, int y1, int z1, Skin skin, List<Direction> faces)
    {
        public Box(int x0, int y0, int z0, int x1, int y1, int z1, Skin skin)
        {
            this(x0, y0, z0, x1, y1, z1, skin, List.of(Direction.values()));
        }

        /** The part of it in the block whose low corner lies here, in that block's own pixels, or null for none. A face made by the cut is not shown. */
        public @Nullable Box in(int left, int bottom, int front)
        {
            int cx0 = Math.max(x0, left), cy0 = Math.max(y0, bottom), cz0 = Math.max(z0, front);
            int cx1 = Math.min(x1, left + BLOCK), cy1 = Math.min(y1, bottom + BLOCK), cz1 = Math.min(z1, front + BLOCK);
            if (cx0 >= cx1 || cy0 >= cy1 || cz0 >= cz1)
                return null;
            var shown = new ArrayList<Direction>();
            for (var face : faces)
            {
                boolean whole = switch (face)
                {
                    case WEST -> cx0 == x0;
                    case EAST -> cx1 == x1;
                    case DOWN -> cy0 == y0;
                    case UP -> cy1 == y1;
                    case NORTH -> cz0 == z0;
                    case SOUTH -> cz1 == z1;
                };
                if (whole)
                    shown.add(face);
            }
            return new Box(cx0 - left, cy0 - bottom, cz0 - front, cx1 - left, cy1 - bottom, cz1 - front, skin, List.copyOf(shown));
        }

        public Box turned(Direction facing)
        {
            var box = this;
            for (int turn = 0; turn < WellLayout.turns(facing); turn++)
                box = new Box(BLOCK - box.z1, box.y0, box.x0, BLOCK - box.z0, box.y1, box.x1, box.skin, box.faces);
            return box;
        }
    }

    private static final int BLOCK = 16;
    /** The well's side. */
    public static final int SIDE = 3 * BLOCK;
    /** How thick the rim round the mirror is, so the mirror is two and a half blocks a side. */
    public static final int RIM = 4;
    /** How far behind the rim's face the mirror lies, and the glass backing it. */
    public static final int MIRROR = 3;
    private static final int BACKING = 5;

    private static final List<Box> WELL = lay();
    private static final Map<WellLayout.Kind, List<List<Box>>> PIECES = new EnumMap<>(WellLayout.Kind.class);

    static
    {
        for (var part : WellLayout.parts())
        {
            var boxes = new ArrayList<Box>();
            for (var box : WELL)
            {
                var cut = box.in((part.offset().getX() + 1) * BLOCK, (part.offset().getY() + 1) * BLOCK, (part.offset().getZ() + 1) * BLOCK);
                if (cut != null)
                    boxes.add(cut);
            }
            PIECES.computeIfAbsent(part.kind(), kind -> new ArrayList<>()).add(List.copyOf(boxes));
        }
    }

    private WellGeometry()
    {
    }

    private static List<Box> lay()
    {
        var well = new ArrayList<Box>();
        // The rim: its outer frame, a step in at its face, and a line of metal round the mirror's lip
        frame(well, 0, 0, BLOCK, 2, Skin.CASING);
        frame(well, 2, 1, BLOCK, 1, Skin.CASING);
        frame(well, 3, 2, BLOCK, 1, Skin.METAL);
        // What backs the mirror
        well.add(new Box(RIM, RIM, BACKING, SIDE - RIM, SIDE - RIM, BLOCK, Skin.GLASS, List.of(Direction.NORTH)));
        // The shaft, stepping in toward the throat
        well.add(new Box(3, 3, 16, SIDE - 3, SIDE - 3, 27, Skin.CASING, behindTheMirror()));
        well.add(new Box(6, 6, 27, SIDE - 6, SIDE - 6, 37, Skin.CASING));
        well.add(new Box(9, 9, 37, SIDE - 9, SIDE - 9, 45, Skin.CASING));
        // Four stays leaning in along it, each with a band where it steps
        for (int cornerX = 0; cornerX < 2; cornerX++)
        {
            for (int cornerY = 0; cornerY < 2; cornerY++)
            {
                stay(well, cornerX, cornerY, 1, 10, 16, 24, Skin.STAY);
                stay(well, cornerX, cornerY, 2, 9, 24, 26, Skin.METAL);
                stay(well, cornerX, cornerY, 1, 10, 26, 29, Skin.STAY);
                stay(well, cornerX, cornerY, 4, 12, 29, 39, Skin.STAY);
                stay(well, cornerX, cornerY, 7, 15, 39, 47, Skin.STAY);
            }
        }
        // The throat: a ring of metal standing off the shaft's end round the glint
        well.add(new Box(17, 17, 45, 31, 20, 47, Skin.METAL));
        well.add(new Box(17, 28, 45, 31, 31, 47, Skin.METAL));
        well.add(new Box(17, 20, 45, 20, 28, 47, Skin.METAL));
        well.add(new Box(28, 20, 45, 31, 28, 47, Skin.METAL));
        well.add(new Box(20, 20, 45, 28, 28, 46, Skin.GLINT, List.of(Direction.SOUTH)));
        return List.copyOf(well);
    }

    /** Four bars round the front, their outer edge this far in, this thick. */
    private static void frame(List<Box> well, int in, int z0, int z1, int thick, Skin skin)
    {
        int out = SIDE - in;
        well.add(new Box(in, in, z0, out, in + thick, z1, skin));
        well.add(new Box(in, out - thick, z0, out, out, z1, skin));
        well.add(new Box(in, in + thick, z0, in + thick, out - thick, z1, skin));
        well.add(new Box(out - thick, in + thick, z0, out, out - thick, z1, skin));
    }

    /** The faces of what stands against the panes' backs, whose front nobody sees. */
    private static List<Direction> behindTheMirror()
    {
        return List.of(Direction.DOWN, Direction.UP, Direction.SOUTH, Direction.WEST, Direction.EAST);
    }

    private static void stay(List<Box> well, int cornerX, int cornerY, int from, int to, int z0, int z1, Skin skin)
    {
        int x0 = cornerX == 0 ? from : SIDE - to;
        int y0 = cornerY == 0 ? from : SIDE - to;
        well.add(new Box(x0, y0, z0, x0 + to - from, y0 + to - from, z1, skin, z0 == BLOCK ? behindTheMirror() : List.of(Direction.values())));
    }

    /** Every box of the well in its own pixels, its mirror facing north. */
    static List<Box> well()
    {
        return WELL;
    }

    /** The boxes of one block, its mirror facing north, for its model. */
    public static List<Box> piece(WellLayout.Kind kind, int spot)
    {
        return PIECES.get(kind).get(spot - 1);
    }

    private record Shaped(WellLayout.Kind kind, int spot, Direction facing, boolean open)
    {
    }

    private static final Map<Shaped, VoxelShape> SHAPES = new java.util.concurrent.ConcurrentHashMap<>();

    /** The shape of one block of a well facing this way; a pane of an open one is only its rim, so one can walk in. */
    public static VoxelShape shape(WellLayout.Kind kind, int spot, Direction facing, boolean open)
    {
        return SHAPES.computeIfAbsent(new Shaped(kind, spot, facing, open), shaped ->
        {
            var shape = Shapes.empty();
            for (var box : piece(kind, spot))
            {
                if (open && box.skin() == Skin.GLASS)
                    continue;
                var turned = box.turned(facing);
                shape = Shapes.or(shape, Shapes.box(turned.x0 / 16.0, turned.y0 / 16.0, turned.z0 / 16.0, turned.x1 / 16.0, turned.y1 / 16.0, turned.z1 / 16.0));
            }
            return shape.optimize();
        });
    }
}
