package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Box;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Skin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The boxes a formed nursery is drawn and shaped with, in the Abyss Well's materials. Shared by the blocks' shapes and their generated models. Pure, so
 * it is unit tested.
 * <p>
 * Laid out once in pixels from the low north-west corner of its seven blocks a side and six high, the mouth's level at the bottom. Its rim is low and
 * plain, stepped in at its corners until the mouth is round; a rib stands on each side and thins as it bends in over the mouth, a band of metal where it
 * first leans; and the lance hangs where they meet, its nozzle down.
 */
public final class NurseryGeometry
{
    private static final int BLOCK = 16;
    /** The nursery's side. */
    static final int SIDE = (2 * NurseryLayout.REACH + 1) * BLOCK;
    /** The height of the mouth's surface over the bottom of its blocks. */
    public static final int SURFACE = 8;
    private static final int FILL_TOP = 12;
    /** How far the steps in the mouth's corner reach along each side, in rows of four pixels from the rim: what lies outside a circle of its width. */
    private static final int[] STEPS = { 7, 5, 3, 2, 2, 1, 1 };
    private static final int STEP = 4;

    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);

    private static final List<Box> QUARTER = quarterBoxes();
    private static final List<Box> MOUTH   = mouthBoxes();
    private static final List<Box> LANCE   = lanceBoxes();
    private static final Map<NurseryLayout.Kind, List<List<Box>>> PIECES = new EnumMap<>(NurseryLayout.Kind.class);
    private static final List<List<Box>> MOUTHS = new ArrayList<>();
    private static final VoxelShape LANCE_SHAPE = shape(LANCE, Direction.NORTH);

    static
    {
        for (var part : NurseryLayout.quarter())
            PIECES.computeIfAbsent(part.kind(), kind -> new ArrayList<>()).add(cut(QUARTER, part.offset()));
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            MOUTHS.add(cut(MOUTH, NurseryLayout.mouth(spot)));
    }

    private NurseryGeometry()
    {
    }

    /** What of these boxes lies in the block at this offset from the lance, in that block's pixels. */
    private static List<Box> cut(List<Box> boxes, BlockPos offset)
    {
        var piece = new ArrayList<Box>();
        for (var box : boxes)
        {
            var cut = box.in((offset.getX() + NurseryLayout.REACH) * BLOCK, (offset.getY() + NurseryLayout.HEIGHT) * BLOCK, (offset.getZ() + NurseryLayout.REACH) * BLOCK);
            if (cut != null)
                piece.add(cut);
        }
        return List.copyOf(piece);
    }

    private static List<Box> quarterBoxes()
    {
        var quarter = new ArrayList<Box>();
        int end = SIDE - BLOCK;
        // The kerbs: a low course, a narrower one on it and a thin line of metal along its inner foot
        quarter.add(new Box(BLOCK, 0, 0, end, 11, BLOCK, Skin.CASING));
        quarter.add(new Box(BLOCK, 11, 2, end, 14, 14, Skin.CASING));
        quarter.add(new Box(BLOCK, 11, 14, end, 12, 15, Skin.METAL));

        // The sluice: a basin with a ring of metal at its bottom round the one glint
        quarter.add(new Box(0, 0, 0, BLOCK, 11, BLOCK, Skin.CASING));
        ring(quarter, 1, 11, 15, 3, Skin.STAY);
        ring(quarter, 5, 11, 13, 1, Skin.METAL);
        quarter.add(new Box(6, 11, 6, 10, 12, 10, Skin.GLINT, List.of(Direction.UP)));

        // The rib: a foot on the kerb, then limb after limb leaning in
        quarter.add(new Box(48, 14, 1, 64, 22, 15, Skin.CASING));
        quarter.add(new Box(51, 22, 2, 61, 54, 12, Skin.STAY));
        quarter.add(new Box(49, 51, 1, 63, 55, 14, Skin.METAL));
        quarter.add(new Box(50, 54, 5, 62, 74, 15, Skin.STAY));
        quarter.add(new Box(51, 68, 9, 61, 79, 26, Skin.STAY));
        quarter.add(new Box(50, 74, 19, 62, 90, 30, Skin.STAY));
        quarter.add(new Box(51, 82, 28, 61, 92, 48, Skin.STAY));
        quarter.add(new Box(50, 81, 42, 62, 93, 45, Skin.METAL));
        return List.copyOf(quarter);
    }

    /** Four bars round a corner block, their outer edge this far in, this thick. */
    private static void ring(List<Box> boxes, int in, int y0, int y1, int thick, Skin skin)
    {
        int out = BLOCK - in;
        boxes.add(new Box(in, y0, in, out, y1, in + thick, skin));
        boxes.add(new Box(in, y0, out - thick, out, y1, out, skin));
        boxes.add(new Box(in, y0, in + thick, in + thick, y1, out - thick, skin));
        boxes.add(new Box(out - thick, y0, in + thick, out, y1, out - thick, skin));
    }

    private static List<Box> mouthBoxes()
    {
        var mouth = new ArrayList<Box>();
        int start = BLOCK;
        int end = SIDE - BLOCK;
        mouth.add(new Box(start, 0, start, end, SURFACE - 1, end, Skin.CASING, List.of(Direction.DOWN)));
        mouth.add(new Box(start, SURFACE - 1, start, end, SURFACE, end, Skin.GLASS, List.of(Direction.UP)));
        for (int row = 0; row < STEPS.length; row++)
        {
            int reach = STEPS[row] * STEP;
            int near = start + row * STEP;
            int far = end - row * STEP;
            for (int z : new int[] { near, far - STEP })
            {
                mouth.add(new Box(start, SURFACE, z, start + reach, FILL_TOP, z + STEP, Skin.CASING, stepped()));
                mouth.add(new Box(end - reach, SURFACE, z, end, FILL_TOP, z + STEP, Skin.CASING, stepped()));
            }
        }
        return List.copyOf(mouth);
    }

    private static List<Direction> stepped()
    {
        var faces = new ArrayList<>(SIDES);
        faces.add(Direction.UP);
        return List.copyOf(faces);
    }

    /** The lance in its own block's pixels: a core the four ribs run into, capped above, its nozzle ringed below. */
    private static List<Box> lanceBoxes()
    {
        return List.of(
                new Box(3, 2, 3, 13, 14, 13, Skin.CASING),
                new Box(5, 3, 0, 11, 11, 3, Skin.STAY),
                new Box(5, 3, 13, 11, 11, 16, Skin.STAY),
                new Box(0, 3, 5, 3, 11, 11, Skin.STAY),
                new Box(13, 3, 5, 16, 11, 11, Skin.STAY),
                new Box(5, 14, 5, 11, 16, 11, Skin.METAL),
                new Box(5, 0, 5, 11, 2, 6, Skin.METAL),
                new Box(5, 0, 10, 11, 2, 11, Skin.METAL),
                new Box(5, 0, 6, 6, 2, 10, Skin.METAL),
                new Box(10, 0, 6, 11, 2, 10, Skin.METAL),
                new Box(6, 1, 6, 10, 2, 10, Skin.GLINT, List.of(Direction.DOWN)));
    }

    /** The boxes of the north quarter, laid out whole from the low north-west corner. */
    public static List<Box> quarter()
    {
        return QUARTER;
    }

    static List<Box> mouth()
    {
        return MOUTH;
    }

    /** The boxes of one block of the north quarter, for its model. */
    public static List<Box> piece(NurseryLayout.Kind kind, int spot)
    {
        return PIECES.get(kind).get(spot - 1);
    }

    /** The boxes of one block of the mouth. */
    public static List<Box> mouthPiece(int spot)
    {
        return MOUTHS.get(spot - 1);
    }

    public static List<Box> lance()
    {
        return LANCE;
    }

    private static VoxelShape shape(List<Box> boxes, Direction side)
    {
        var shape = Shapes.empty();
        for (var box : boxes)
        {
            var turned = box.turned(side);
            shape = Shapes.or(shape, Shapes.box(turned.x0() / 16.0, turned.y0() / 16.0, turned.z0() / 16.0, turned.x1() / 16.0, turned.y1() / 16.0, turned.z1() / 16.0));
        }
        return shape.optimize();
    }

    private record Shaped(NurseryLayout.Kind kind, int spot, Direction side)
    {
    }

    private static final Map<Shaped, VoxelShape>  SHAPES       = new ConcurrentHashMap<>();
    private static final Map<Integer, VoxelShape> MOUTH_SHAPES = new ConcurrentHashMap<>();

    /** The shape of a block in the quarter to this side. */
    public static VoxelShape shape(NurseryLayout.Kind kind, int spot, Direction side)
    {
        return SHAPES.computeIfAbsent(new Shaped(kind, spot, side), shaped -> shape(piece(kind, spot), side));
    }

    public static VoxelShape mouthShape(int spot)
    {
        return MOUTH_SHAPES.computeIfAbsent(spot, at -> shape(mouthPiece(at), Direction.NORTH));
    }

    public static VoxelShape lanceShape()
    {
        return LANCE_SHAPE;
    }
}
