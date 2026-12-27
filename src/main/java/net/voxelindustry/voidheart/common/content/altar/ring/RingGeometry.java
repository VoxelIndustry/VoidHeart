package net.voxelindustry.voidheart.common.content.altar.ring;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The boxes a formed Accretion Ring is drawn and shaped with, shared by its blocks' shapes and their generated models. Pure, so it is unit tested.
 * <p>
 * The square of blocks becomes one ring with its corners cut in steps of half a block, laid out once in pixels from the low north-west corner of its
 * five blocks a side and cut into a piece per block: two stone rims, a body set in between them, a muted metal line round its outside and, round its inside, the channel that lights while it
 * works.
 */
public final class RingGeometry
{
    public enum Skin
    {
        RIM, BODY, METAL, CHANNEL;

        public String key()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * A box in its block's own pixels, with the faces it shows.
     */
    public record Box(int x0, int y0, int z0, int x1, int y1, int z1, Skin skin, Set<Direction> faces)
    {
    }

    /**
     * A band of the ring: what lies between two heights and two stepped outlines, each named by how far its flat sides stand from the middle.
     */
    private record Band(int y0, int y1, int inner, int outer, Skin skin)
    {
        boolean fills(int x, int z)
        {
            float reach = outline(x + 0.5F - SIDE / 2F, z + 0.5F - SIDE / 2F);
            return reach >= inner && reach < outer;
        }
    }

    private static final int BLOCK = 16;
    /** The square's side. */
    public static final int SIDE = (2 * RingLayout.REACH + 1) * BLOCK;
    /** How deep and long each step cut out of a corner is, two to a corner. */
    public static final int STEP = 8;
    /** The outline of the ring's opening. */
    public static final int INNER = 32;

    private static final List<Band> BANDS = List.of(
            new Band(2, 5, INNER, SIDE / 2, Skin.RIM),
            new Band(5, 7, 34, 38, Skin.BODY),
            new Band(7, 9, 36, 39, Skin.METAL),
            new Band(7, 9, 33, 36, Skin.CHANNEL),
            new Band(9, 11, 34, 38, Skin.BODY),
            new Band(11, 14, INNER, SIDE / 2, Skin.RIM));

    private static final List<List<Box>> PIECES = cut();
    private static final List<VoxelShape> SHAPES = PIECES.stream().map(RingGeometry::shapeOf).toList();

    private RingGeometry()
    {
    }

    /**
     * Which stepped outline a point lies on, in pixels from the ring's middle: a square whose corners are cut in two steps, every outline keeping the same
     * steps so that a band is as thick all the way round.
     */
    public static float outline(float x, float z)
    {
        float wide = Math.max(Math.abs(x), Math.abs(z));
        float narrow = Math.min(Math.abs(x), Math.abs(z));
        return Math.min(Math.max(wide, narrow + 2 * STEP), wide + STEP);
    }

    private static List<List<Box>> cut()
    {
        var pieces = new ArrayList<List<Box>>();
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            var boxes = new ArrayList<Box>();
            for (var band : BANDS)
                cut(band, RingLayout.offset(piece), boxes);
            pieces.add(List.copyOf(boxes));
        }
        return List.copyOf(pieces);
    }

    /**
     * Lays the band's pixels in one block as few boxes, each as long along x as it goes and then as deep.
     */
    private static void cut(Band band, BlockPos offset, List<Box> boxes)
    {
        int left = (offset.getX() + RingLayout.REACH) * BLOCK;
        int front = (offset.getZ() + RingLayout.REACH) * BLOCK;
        var taken = new boolean[BLOCK][BLOCK];
        for (int z = 0; z < BLOCK; z++)
        {
            for (int x = 0; x < BLOCK; x++)
            {
                if (taken[z][x] || !band.fills(left + x, front + z))
                    continue;
                int x1 = x + 1;
                while (x1 < BLOCK && !taken[z][x1] && band.fills(left + x1, front + z))
                    x1++;
                int z1 = z + 1;
                while (z1 < BLOCK && rowFills(band, taken, left, front, x, x1, z1))
                    z1++;
                for (int row = z; row < z1; row++)
                    java.util.Arrays.fill(taken[row], x, x1, true);
                boxes.add(new Box(x, band.y0, z, x1, band.y1, z1, band.skin, shown(band, left + x, front + z, left + x1, front + z1)));
            }
        }
    }

    private static boolean rowFills(Band band, boolean[][] taken, int left, int front, int x0, int x1, int z)
    {
        for (int x = x0; x < x1; x++)
        {
            if (taken[z][x] || !band.fills(left + x, front + z))
                return false;
        }
        return true;
    }

    /**
     * A box's side is left out where the band itself carries on past all of it, in this block or the next.
     */
    private static Set<Direction> shown(Band band, int x0, int z0, int x1, int z1)
    {
        var faces = EnumSet.of(Direction.UP, Direction.DOWN);
        for (int x = x0; x < x1; x++)
        {
            if (!band.fills(x, z0 - 1))
                faces.add(Direction.NORTH);
            if (!band.fills(x, z1))
                faces.add(Direction.SOUTH);
        }
        for (int z = z0; z < z1; z++)
        {
            if (!band.fills(x0 - 1, z))
                faces.add(Direction.WEST);
            if (!band.fills(x1, z))
                faces.add(Direction.EAST);
        }
        return faces;
    }

    private static VoxelShape shapeOf(List<Box> boxes)
    {
        var shape = Shapes.empty();
        for (var box : boxes)
            shape = Shapes.or(shape, Shapes.box(box.x0 / 16.0, box.y0 / 16.0, box.z0 / 16.0, box.x1 / 16.0, box.y1 / 16.0, box.z1 / 16.0));
        return shape.optimize();
    }

    /**
     * @param piece from 1 to {@value RingLayout#PIECES}
     */
    public static List<Box> piece(int piece)
    {
        return PIECES.get(piece - 1);
    }

    public static VoxelShape shape(int piece)
    {
        return SHAPES.get(piece - 1);
    }
}
