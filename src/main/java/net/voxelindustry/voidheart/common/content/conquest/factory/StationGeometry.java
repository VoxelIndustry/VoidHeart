package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Box;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What a line is built of, in pixels: each station three blocks square and four high, seven for the kiln with its chimney, its front to the south and its
 * rail running from west to east through its fourth row, and a length of rail. Cut into blocks, it feeds both their shapes and their datagen models. Pure and
 * unit tested.
 */
public final class StationGeometry
{
    public enum Skin
    {
        POLISHED("voidstone_polished"),
        TILES("voidstone_tile_small"),
        BRICKS("voidstone_bricks"),
        BRONZE("green_bronze"),
        LEAD("cut_listless_lead"),
        ASHLAR("shores/pale_ashlar_c0_0"),
        /** What only the items show of what the tiles draw. */
        HIDE("conquest/score_hide"),
        BLOOD("font_quickened"),
        LEATHER("conquest/perch_leather"),
        /** What the tiles draw and move, felt where it rests but in no model. */
        UNSEEN("voidstone_polished");

        private final String texture;

        Skin(String texture)
        {
            this.texture = texture;
        }

        public String texture()
        {
            return texture;
        }
    }

    public record Piece(Box box, Skin skin)
    {
    }

    private static final int BLOCK = 16;
    public static final  int SIDE  = 3;
    /** The row of blocks the rail runs through. */
    public static final  int RAIL_ROW = 3;

    /** The rail's beam, in its own block. */
    private static final int BEAM_LOW = 6, BEAM_HIGH = 10, STRIP = 11, BEAM_FROM = 5, BEAM_TO = 11;
    /** Where the chain runs under it, in blocks over the floor a station stands on. */
    public static final  float CHAIN = RAIL_ROW + 4.5F / BLOCK;

    private static final Map<Station, List<Piece>>       STATIONS = new EnumMap<>(Station.class);
    private static final Map<Station, List<List<Piece>>> PIECES   = new EnumMap<>(Station.class);
    private static final Map<Station, VoxelShape[][]>    SHAPES   = new EnumMap<>(Station.class);

    static
    {
        STATIONS.put(Station.DRUM, drum());
        STATIONS.put(Station.PRESS, press());
        STATIONS.put(Station.VAT, vat());
        STATIONS.put(Station.ARMS, arms());
        STATIONS.put(Station.ARMOURY, armoury());
        STATIONS.put(Station.KILN, kiln());
        STATIONS.forEach((station, pieces) ->
        {
            var cut = new ArrayList<List<Piece>>();
            for (int part = 0; part < parts(station); part++)
                cut.add(cut(pieces, x(part) * BLOCK, y(part) * BLOCK, z(part) * BLOCK));
            PIECES.put(station, cut.stream().map(StationGeometry::seen).toList());
            SHAPES.put(station, cut.stream().map(StationGeometry::shapes).toArray(VoxelShape[][]::new));
        });
    }

    private StationGeometry()
    {
    }

    // Parts -----------------------------------------------------------------------------------------------------------

    public static int high(Station station)
    {
        return station == Station.KILN ? 7 : 4;
    }

    public static int parts(Station station)
    {
        return SIDE * SIDE * high(station);
    }

    public static int x(int part)
    {
        return part % SIDE;
    }

    public static int y(int part)
    {
        return part / (SIDE * SIDE);
    }

    public static int z(int part)
    {
        return part / SIDE % SIDE;
    }

    /** The middle of the floor, which keeps the tile. */
    public static final int FOOT = SIDE + 1;

    /** Where a part lies from the foot of a station with its front to a side. */
    public static BlockPos offset(int part, Direction front)
    {
        int x = x(part) - 1, z = z(part) - 1;
        for (int turn = 0; turn < turns(front); turn++)
        {
            int before = x;
            x = -z;
            z = before;
        }
        return new BlockPos(x, y(part), z);
    }

    /** Quarter turns clockwise from facing south. */
    public static int turns(Direction front)
    {
        return front.get2DDataValue();
    }

    /** The way along the rail from a station's west end to its east one. */
    public static Direction along(Direction front)
    {
        return front.getCounterClockWise();
    }

    public static boolean onRail(int part)
    {
        return y(part) == RAIL_ROW && z(part) == 1;
    }

    public static List<Piece> piece(Station station, int part)
    {
        return PIECES.get(station).get(part);
    }

    public static VoxelShape shape(Station station, int part, Direction front)
    {
        return SHAPES.get(station)[part][turns(front)];
    }

    /** What of some boxes lies in the block whose low corner lies here. */
    public static List<Piece> cut(List<Piece> pieces, int left, int bottom, int front)
    {
        var cut = new ArrayList<Piece>();
        for (var piece : pieces)
            if (piece.box().in(left, bottom, front) instanceof Box box)
                cut.add(new Piece(box, piece.skin()));
        return List.copyOf(cut);
    }

    private static List<Piece> seen(List<Piece> pieces)
    {
        return pieces.stream().filter(piece -> piece.skin() != Skin.UNSEEN).toList();
    }

    /** The shape of some boxes in each of the four turns. */
    public static VoxelShape[] shapes(List<Piece> pieces)
    {
        var turned = new VoxelShape[4];
        for (int turn = 0; turn < 4; turn++)
        {
            var shape = Shapes.empty();
            for (var piece : pieces)
                shape = Shapes.or(shape, shape(piece.box(), turn));
            turned[turn] = shape;
        }
        return turned;
    }

    private static VoxelShape shape(Box box, int turns)
    {
        for (int turn = 0; turn < turns; turn++)
            box = new Box(BLOCK - box.z1(), box.y0(), box.x0(), BLOCK - box.z0(), box.y1(), box.x1(), box.skin());
        return Block.box(box.x0(), box.y0(), box.z0(), box.x1(), box.y1(), box.z1());
    }

    // The boxes -------------------------------------------------------------------------------------------------------

    public static void box(List<Piece> pieces, int x0, int y0, int z0, int x1, int y1, int z1, Skin skin)
    {
        pieces.add(new Piece(new Box(x0, y0, z0, x1, y1, z1, null), skin));
    }

    /** Rail through a station from one place across it to another. */
    private static void rail(List<Piece> pieces, int from, int to)
    {
        int row = RAIL_ROW * BLOCK, middle = BLOCK;
        box(pieces, from, row + BEAM_LOW, middle + BEAM_FROM, to, row + BEAM_HIGH, middle + BEAM_TO, Skin.POLISHED);
        box(pieces, from, row + BEAM_HIGH, middle + BEAM_FROM + 1, to, row + STRIP, middle + BEAM_TO - 1, Skin.BRONZE);
    }

    /** A length of rail from west to east. */
    public static List<Piece> straight()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, BEAM_LOW, BEAM_FROM, BLOCK, BEAM_HIGH, BEAM_TO, Skin.POLISHED);
        box(pieces, 0, BEAM_HIGH, BEAM_FROM + 1, BLOCK, STRIP, BEAM_TO - 1, Skin.BRONZE);
        return pieces;
    }

    /** A length of rail turning from the south to the east. */
    public static List<Piece> corner()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, BEAM_FROM, BEAM_LOW, BEAM_FROM, BLOCK, BEAM_HIGH, BEAM_TO, Skin.POLISHED);
        box(pieces, BEAM_FROM, BEAM_LOW, BEAM_TO, BEAM_TO, BEAM_HIGH, BLOCK, Skin.POLISHED);
        box(pieces, BEAM_FROM + 1, BEAM_HIGH, BEAM_FROM + 1, BLOCK, STRIP, BEAM_TO - 1, Skin.BRONZE);
        box(pieces, BEAM_FROM + 1, BEAM_HIGH, BEAM_TO - 1, BEAM_TO - 1, STRIP, BLOCK, Skin.BRONZE);
        return pieces;
    }

    /** A station whole, with what its tile draws put in plainly, for its item. */
    public static List<Piece> whole(Station station)
    {
        var pieces = new ArrayList<>(seen(STATIONS.get(station)));
        if (station == Station.PRESS)
        {
            box(pieces, DIE_X0, 1, LEAF_FOOT, DIE_X1, 1 + DIE_THICK, LEAF_FOOT + DIE_TALL, Skin.LEAD);
            box(pieces, DIE_X0, DIE_LOW, DIE_OPEN, DIE_X1, DIE_LOW + DIE_TALL, DIE_OPEN + DIE_THICK, Skin.LEAD);
        }
        if (station == Station.VAT)
        {
            box(pieces, 5, BLOOD_LOW, 5, 43, BLOOD_HIGH, 43, Skin.BLOOD);
            for (int end = 0; end < 2; end++)
            {
                box(pieces, end * 42 + 1, SILL, NOTCH, end * 42 + 5, LIP, 48 - NOTCH, Skin.POLISHED);
                box(pieces, end * 42, LIP, NOTCH, end * 42 + 6, LIP + 2, 48 - NOTCH, Skin.BRONZE);
            }
        }
        if (station == Station.DRUM)
        {
            box(pieces, 11, 19, 7, 37, 29, 41, Skin.HIDE);
            box(pieces, 15, 14, 7, 33, 34, 41, Skin.HIDE);
            box(pieces, 19, 11, 7, 29, 37, 41, Skin.HIDE);
        }
        if (station == Station.ARMS)
            for (int x = 4; x <= 41; x += 37)
            {
                box(pieces, x, 15, 41, x + 3, 34, 44, Skin.POLISHED);
                box(pieces, x, 34, 24, x + 3, 37, 44, Skin.LEAD);
            }
        if (station == Station.ARMOURY)
        {
            for (int x = 7; x <= 38; x += 31)
            {
                box(pieces, x, 15, 11, x + 3, 38, 14, Skin.POLISHED);
                box(pieces, x, 38, 8, x + 3, 41, 14, Skin.LEAD);
            }
            for (int x = 14; x <= 32; x += 9)
                box(pieces, x, LEDGE, WEAPONS_DEEP - 1, x + 2, LEDGE + 17, WEAPONS_DEEP + 1, Skin.ASHLAR);
        }
        return pieces;
    }

    /** The barrel's middle over the floor and how far out its staves lie, in pixels. */
    public static final int BARREL_HEIGHT = 24, BARREL_RADIUS = 13;

    /** Two cheeks holding the barrel's axle over a plinth, and the post its chain climbs to the rail. The barrel turns, so it is drawn by its tile. */
    private static List<Piece> drum()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, 0, 1, 48, 6, 47, Skin.POLISHED);
        box(pieces, 2, 6, 3, 46, 8, 45, Skin.TILES);
        for (int side = 0; side < 2; side++)
        {
            int z0 = side == 0 ? 3 : 41, z1 = z0 + 4;
            box(pieces, 9, 8, z0, 37, 18, z1, Skin.POLISHED);
            box(pieces, 15, 18, z0, 31, 29, z1, Skin.POLISHED);
            box(pieces, 20, 20, z0 - 1, 26, 28, z1 + 1, Skin.BRONZE);
        }
        box(pieces, 41, 8, 20, 47, 62, 28, Skin.POLISHED);
        box(pieces, 40, 46, 19, 48, 48, 29, Skin.BRONZE);
        rail(pieces, 47, 48);
        return pieces;
    }

    /** Where the moulds hang on the rack, in pixels: the first one's low corner, how far apart they are and how large. */
    public static final int RACK_X = 5, RACK_Y = 24, RACK_FACE = 4, MOULD = 7, MOULD_COLUMNS = 5, MOULD_ROWS = 4;

    /** A rack at the back for the moulds, a lintel over it holding the rail, and what the arms stand on. The arms move, so they are drawn by the tile. */
    private static List<Piece> arms()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, 0, 0, 48, 6, 48, Skin.POLISHED);
        box(pieces, 4, 6, 4, 44, 8, 44, Skin.TILES);
        box(pieces, 0, 6, 0, 5, 59, 6, Skin.POLISHED);
        box(pieces, 43, 6, 0, 48, 59, 6, Skin.POLISHED);
        box(pieces, 5, 13, 1, 43, 59, RACK_FACE, Skin.BRICKS);
        box(pieces, 0, 59, 0, 48, 63, 7, Skin.POLISHED);
        box(pieces, 5, 60, 7, 43, 61, 8, Skin.BRONZE);
        for (int x = 0; x <= 43; x += 43)
            box(pieces, x, 59, 7, x + 5, 63, 29, Skin.POLISHED);
        box(pieces, 2, 8, 39, 9, 15, 46, Skin.POLISHED);
        box(pieces, 39, 8, 39, 46, 15, 46, Skin.POLISHED);
        box(pieces, 6, 8, 7, 13, 15, 14, Skin.POLISHED);
        rail(pieces, 0, 48);
        return pieces;
    }

    /** An Armoury's rack, in pixels: how high its weapons stand and how far out from the back, and how high the middles of its shields hang. */
    public static final int LEDGE = 20, WEAPONS_DEEP = 7, SHIELDS_HIGH = 48;

    /** A cage of four posts round where a body is armed, its back a rack with a ledge for weapons to stand on under a row of pegs for shields. */
    private static List<Piece> armoury()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, 0, 0, 48, 6, 48, Skin.POLISHED);
        box(pieces, 4, 6, 4, 44, 8, 44, Skin.TILES);
        for (int x = 0; x <= 43; x += 43)
        {
            box(pieces, x, 6, 0, x + 5, 59, 6, Skin.POLISHED);
            box(pieces, x, 6, 43, x + 5, 59, 48, Skin.POLISHED);
            box(pieces, x, 59, 7, x + 5, 63, 48, Skin.POLISHED);
        }
        box(pieces, 5, 6, 1, 43, 59, 4, Skin.POLISHED);
        box(pieces, 5, LEDGE - 3, 4, 43, LEDGE, 9, Skin.POLISHED);
        box(pieces, 5, LEDGE - 2, 9, 43, LEDGE + 1, 10, Skin.BRONZE);
        box(pieces, 5, LEDGE + 8, 4, 43, LEDGE + 9, 6, Skin.LEAD);
        box(pieces, 5, SHIELDS_HIGH + 2, 4, 43, SHIELDS_HIGH + 3, 5, Skin.BRONZE);
        box(pieces, 0, 59, 0, 48, 63, 7, Skin.POLISHED);
        box(pieces, 5, 60, 7, 43, 61, 8, Skin.BRONZE);
        box(pieces, 5, 8, 9, 12, 15, 16, Skin.POLISHED);
        box(pieces, 36, 8, 9, 43, 15, 16, Skin.POLISHED);
        rail(pieces, 0, 48);
        return pieces;
    }

    /** The press's two dies, in pixels: how wide, tall and thick they are, where they meet, how far back the rear one rests and where the leaf's foot lies open. */
    public static final int DIE_X0 = 7, DIE_X1 = 41, DIE_LOW = 14, DIE_TALL = 34, DIE_THICK = 10, DIE_OPEN = 4, LEAF_FOOT = 11;

    private static void frame(List<Piece> pieces, int from, int near, int far)
    {
        for (int x = 0; x <= 41; x += 41)
        {
            for (int z : new int[] { near, far })
            {
                box(pieces, x + 1, from, z, x + 6, 58, z + 5, Skin.POLISHED);
                box(pieces, x, 53, z - 1, x + 7, 58, z + 6, Skin.TILES);
            }
            box(pieces, x, 58, near - 1, x + 7, 63, far + 6, Skin.POLISHED);
            box(pieces, x + 2, 63, near + 1, x + 5, 64, far + 4, Skin.BRONZE);
        }
    }

    /** Four posts over a pit the front leaf falls open into, and the braces its rams push from. The dies move, so they are drawn by the tile. */
    private static List<Piece> press()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, 0, 0, 48, 1, 48, Skin.POLISHED);
        box(pieces, 0, 1, 0, 48, 9, 10, Skin.POLISHED);
        box(pieces, 0, 1, 10, 6, 9, 48, Skin.POLISHED);
        box(pieces, 42, 1, 10, 48, 9, 48, Skin.POLISHED);
        box(pieces, 6, 1, 46, 42, 9, 48, Skin.POLISHED);
        for (int x = 0; x <= 41; x += 41)
            box(pieces, x, 9, 41, x + 7, 13, 48, Skin.TILES);
        frame(pieces, 9, 1, 42);
        for (int y = 20; y <= 38; y += 18)
        {
            box(pieces, 6, y, 1, 42, y + 4, 3, Skin.POLISHED);
            for (int x = 13; x <= 29; x += 16)
                box(pieces, x, y - 1, 0, x + 6, y + 5, 4, Skin.BRONZE);
        }
        rail(pieces, 0, 48);
        box(pieces, DIE_X0, 1, LEAF_FOOT, DIE_X1, 1 + DIE_THICK, LEAF_FOOT + DIE_TALL, Skin.UNSEEN);
        box(pieces, DIE_X0, DIE_LOW, DIE_OPEN, DIE_X1, DIE_LOW + DIE_TALL, DIE_OPEN + DIE_THICK, Skin.UNSEEN);
        return pieces;
    }

    /**
     * The vat, in pixels: how high its blood stands, full and let out for a body too low to come over its lip, the bottom of that lip, and the notch in each end
     * such a body goes through, its sill and where it begins across the end.
     */
    public static final int BLOOD_HIGH = 21, BLOOD_LOW = 9, LIP = 23, SILL = 9, NOTCH = 10;
    /** Its sight-glasses: where the first begins, how far apart they are, and the blood in one. */
    public static final int GLASS_X = 7, GLASS_APART = 13, GLASS_WIDE = 8, GLASS_LOW = 9, GLASS_HIGH = 21;

    /** A trough with a bronze lip, sight-glasses in its front and a notch in each end. Its blood and the boards shutting the notches are drawn by the tile. */
    private static List<Piece> vat()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, 0, 0, 48, 3, 48, Skin.POLISHED);
        box(pieces, 1, 3, 1, 47, 8, 47, Skin.TILES);
        for (int side = 0; side < 2; side++)
        {
            int far = side * 42;
            box(pieces, 1, 8, far + 1, 47, LIP, far + 5, Skin.POLISHED);
            box(pieces, 0, LIP, far, 48, LIP + 2, far + 6, Skin.BRONZE);
            box(pieces, far + 1, 8, NOTCH, far + 5, SILL, 48 - NOTCH, Skin.POLISHED);
            for (int z : new int[] { 5, 48 - NOTCH })
                box(pieces, far + 1, 8, z, far + 5, LIP, z + 5, Skin.POLISHED);
            for (int z : new int[] { 6, 48 - NOTCH })
                box(pieces, far, LIP, z, far + 6, LIP + 2, z + 4, Skin.BRONZE);
            box(pieces, far + 1, SILL, NOTCH, far + 5, LIP + 2, 48 - NOTCH, Skin.UNSEEN);
        }
        for (int glass = 0; glass < 3; glass++)
        {
            int x = GLASS_X + glass * GLASS_APART;
            box(pieces, x, GLASS_LOW, 47, x + GLASS_WIDE, GLASS_HIGH + 1, 48, Skin.LEAD);
        }
        box(pieces, 5, 8, 5, 43, BLOOD_HIGH - 3, 43, Skin.UNSEEN);
        frame(pieces, LIP + 2, 4, 39);
        rail(pieces, 0, 48);
        return pieces;
    }

    /** The kiln's mouths, in pixels: where one begins across an end, its floor and its lintel, and the slot in that the chain goes through. */
    public static final int MOUTH = 11, HEARTH = 3, LINTEL = 50, SLOT = 20;
    /** The bed its embers lie in, and how high it is. */
    public static final int BED = 9, BED_HIGH = 6;
    /** The mouth of its chimney. */
    public static final int CHIMNEY = 101;

    /** A brick kiln with a mouth in each end, its roof stepping in to a chimney. Its doors and its embers are drawn by the tile. */
    private static List<Piece> kiln()
    {
        var pieces = new ArrayList<Piece>();
        box(pieces, 0, 0, 0, 48, HEARTH, 48, Skin.POLISHED);
        for (int side = 0; side < 2; side++)
        {
            int far = side * 40, end = side * 41;
            box(pieces, 1, HEARTH, far + 1, 47, 60, far + 7, Skin.BRICKS);
            box(pieces, end + 1, 55, 7, end + 6, 60, 41, Skin.BRICKS);
            for (int z : new int[] { 7, 48 - MOUTH })
                box(pieces, end, HEARTH, z, end + 7, LINTEL, z + 4, Skin.ASHLAR);
            box(pieces, end, LINTEL, 7, end + 7, 55, SLOT, Skin.ASHLAR);
            box(pieces, end, LINTEL, 48 - SLOT, end + 7, 55, 41, Skin.ASHLAR);
        }
        box(pieces, 0, 60, 0, 48, 64, 48, Skin.TILES);
        int[] steps = { 21, 17, 13 };
        for (int step = 0; step < steps.length; step++)
            box(pieces, 24 - steps[step], 64 + step * 6, 24 - steps[step], 24 + steps[step], 70 + step * 6, 24 + steps[step], Skin.BRICKS);
        box(pieces, 14, 82, 14, 34, CHIMNEY - 3, 34, Skin.BRICKS);
        box(pieces, 12, CHIMNEY - 3, 12, 36, CHIMNEY, 36, Skin.ASHLAR);
        box(pieces, BED, HEARTH, BED, 48 - BED, BED_HIGH, 48 - BED, Skin.UNSEEN);
        rail(pieces, 0, 48);
        return pieces;
    }
}
