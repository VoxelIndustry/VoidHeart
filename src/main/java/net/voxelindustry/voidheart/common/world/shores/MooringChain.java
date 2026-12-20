package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * The great chain a mooring holds its world by, laid along z from its tower south over the sea. Its links of iron alternate: flat, a stud-link ring three
 * blocks wide whose eyes are plated over, walked as a deck; and upright, a ring a block wide hanging three blocks deep, whose top rim is walked as a beam.
 * Each link is {@link #LINK} cells long and shares its end cells with the links it passes through. Every cell has a walking height in half blocks, so the
 * chain sags in half-block steps, and every block of it is one {@link Shape}, half a block thick, low or high in its block. Pure.
 */
public final class MooringChain
{
    /** A link's length along the chain, its end cells shared with the links either side. */
    public static final int LINK   = 7;
    /** A flat link and an upright one, from one shared end cell to the next but one. */
    public static final int PERIOD = 2 * (LINK - 1);
    /** How far the upright links hang under the walking height, to their bottom rim's underside, in half blocks. */
    public static final int HANG   = 6;
    /** How far either side of the chain's middle a flat link reaches. */
    public static final int HALF_WIDTH = 1;

    /** A block of the chain, its plate half a block thick in the low or high half of the block. */
    public enum Shape implements StringRepresentable
    {
        /** A flat link's rim, or the stud across its middle. */
        RIM_LOW,
        RIM_HIGH,
        /** A flat link's eye, plated over a quarter block under its rim. */
        EYE_LOW,
        EYE_HIGH,
        /** A flat link's rounded end, its corner cut away; canonically the north-west corner, turned by the block's facing. */
        CORNER_LOW,
        CORNER_HIGH,
        /** An upright link's rim, a block's half wide: its top walked as a beam, its bottom hanging under, or the ends of its posts. */
        BAR_LOW,
        BAR_HIGH,
        /** An upright link's end, a whole block of its post. */
        POST,
        /** Where an upright link passes through a flat one's end: the flat rim high and the post under it. */
        JOINT;

        public boolean low()
        {
            return this == RIM_LOW || this == EYE_LOW || this == CORNER_LOW || this == BAR_LOW;
        }

        /** Whether it is part of where two links pass through each other, which rusts. */
        public boolean joint()
        {
            return this == CORNER_LOW || this == CORNER_HIGH || this == POST || this == JOINT;
        }

        /** Whether its block turns with its facing; the rest all face north. */
        public boolean turns()
        {
            return this == CORNER_LOW || this == CORNER_HIGH;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A box of a shape, in sixteenths of its block, laid out with its rounded corner at the north-west. */
    public record Box(int x0, int y0, int z0, int x1, int y1, int z1)
    {
    }

    /** One block of the chain: its shape, and for a corner, which way its rounded corner faces, north for the north-west one, turning clockwise. */
    public record Piece(Shape shape, Direction facing)
    {
    }

    private static final int SLIM_FROM = 4;
    private static final int SLIM_TO   = 12;
    private static final int EYE_SINK  = 4;
    /** The steps a flat link's rounded corner is cut in. */
    private static final int CUT       = 6;
    private static final int CUT_INNER = 3;

    private final int   x;
    private final int   z0;
    private final int[] halves;
    private final int   laid;

    /**
     * @param x      the chain's middle
     * @param z0     the first cell, the northmost, on its tower's top
     * @param halves each cell's walking height, twice the y feet stand at on it
     * @param laid   how many of its first cells lie flush on the tower's floor, plates alone with nothing hanging under them
     */
    public MooringChain(int x, int z0, int[] halves, int laid)
    {
        this.x = x;
        this.z0 = z0;
        this.halves = halves.clone();
        this.laid = laid;
    }

    public int x()
    {
        return x;
    }

    public int firstZ()
    {
        return z0;
    }

    public int lastZ()
    {
        return z0 + halves.length - 1;
    }

    public int cells()
    {
        return halves.length;
    }

    /** How many of its first cells lie on its tower's floor. */
    public int laid()
    {
        return laid;
    }

    /** The height feet stand at on a cell, in half blocks: twice its y. */
    public int halves(int cell)
    {
        return halves[cell];
    }

    /** The height feet stand at on a cell. */
    public double feet(int cell)
    {
        return halves[cell] / 2.0;
    }

    /** Whether a cell of the chain is a link's end, shared by two links. */
    public static boolean isJoint(int cell)
    {
        return cell % (LINK - 1) == 0;
    }

    /** Whether a cell lies in a flat link, its ends included, rather than inside an upright one. */
    public static boolean isFlat(int cell)
    {
        return cell % PERIOD <= LINK - 1;
    }

    /** How wide a cell can be walked, in blocks either side of the middle: a flat link's deck or an upright link's beam. */
    public static int walkHalfWidth(int cell)
    {
        return isFlat(cell) ? HALF_WIDTH : 0;
    }

    /** The block of the chain at a place, or null where it has none. */
    public @Nullable Piece at(int bx, int by, int bz)
    {
        int cell = bz - z0;
        if (cell < 0 || cell >= halves.length || Math.abs(bx - x) > HALF_WIDTH)
            return null;
        int feet = halves[cell];
        int across = bx - x;
        boolean flat = isFlat(cell);
        boolean joint = isJoint(cell);
        boolean hangs = cell >= laid;
        if (across != 0)
        {
            if (!flat)
                return null;
            var deck = plate(feet, by, joint ? Shape.CORNER_LOW : Shape.RIM_LOW, joint ? Shape.CORNER_HIGH : Shape.RIM_HIGH);
            if (deck == null)
                return null;
            if (!joint)
                return new Piece(deck, Direction.NORTH);
            // The flat link's first end lies at the north of it, its last at the south
            boolean north = cell % PERIOD == 0;
            var facing = north ? across < 0 ? Direction.NORTH : Direction.EAST : across < 0 ? Direction.WEST : Direction.SOUTH;
            return new Piece(deck, facing);
        }

        if (joint)
        {
            if (!hangs)
                return piece(plate(feet, by, Shape.RIM_LOW, Shape.RIM_HIGH));
            // The deck over the post of the upright link passing through it
            return piece(post(feet - HANG, feet - 2, feet - 1, by));
        }
        if (flat)
        {
            boolean stud = cell % PERIOD == LINK / 2;
            return piece(stud ? plate(feet, by, Shape.RIM_LOW, Shape.RIM_HIGH) : plate(feet, by, Shape.EYE_LOW, Shape.EYE_HIGH));
        }
        var top = plate(feet, by, Shape.BAR_LOW, Shape.BAR_HIGH);
        if (top != null)
            return piece(top);
        return hangs ? piece(plate(feet - HANG + 1, by, Shape.BAR_LOW, Shape.BAR_HIGH)) : null;
    }

    private static @Nullable Piece piece(@Nullable Shape shape)
    {
        return shape == null ? null : new Piece(shape, Direction.NORTH);
    }

    /** The plate half a block thick whose top feet stand on at a height in half blocks, if it lies in a block. */
    private static @Nullable Shape plate(int feet, int by, Shape low, Shape high)
    {
        int bottom = feet - 1;
        if (Math.floorDiv(bottom, 2) != by)
            return null;
        return Math.floorMod(bottom, 2) == 0 ? low : high;
    }

    /**
     * The block of an upright link's post where it passes through a flat link's end: halves from one to another, both inclusive, then the deck's half over
     * them. A half block is a half index h, the slab from h / 2 to (h + 1) / 2.
     */
    private static @Nullable Shape post(int from, int to, int deck, int by)
    {
        int low = by * 2;
        int high = low + 1;
        boolean postLow = low >= from && low <= to;
        boolean postHigh = high >= from && high <= to;
        if (high == deck)
            return postLow ? Shape.JOINT : Shape.RIM_HIGH;
        if (low == deck)
            return Shape.RIM_LOW;
        if (postLow && postHigh)
            return Shape.POST;
        if (postLow)
            return Shape.BAR_LOW;
        if (postHigh)
            return Shape.BAR_HIGH;
        return null;
    }

    /** The heights a column holds the chain in, low and high inclusive, or null for none. */
    public int @Nullable [] span(int bx, int bz)
    {
        int cell = bz - z0;
        if (cell < 0 || cell >= halves.length || Math.abs(bx - x) > HALF_WIDTH)
            return null;
        if (bx != x && !isFlat(cell))
            return null;
        int top = Math.floorDiv(halves[cell] - 1, 2);
        boolean hangs = cell >= laid && bx == x && (!isFlat(cell) || isJoint(cell));
        int bottom = hangs ? Math.floorDiv(halves[cell] - HANG, 2) : top;
        return new int[] { bottom, top };
    }

    /** The lowest block a cell of the chain fills. */
    public int bottom(int cell)
    {
        boolean hangs = cell >= laid && (!isFlat(cell) || isJoint(cell));
        return Math.floorDiv(halves[cell] - (hangs ? HANG : 1), 2);
    }

    /** A shape's boxes, in sixteenths of its block, with a corner's cut at the north-west. */
    public static List<Box> boxes(Shape shape)
    {
        return switch (shape)
        {
            case RIM_LOW -> List.of(new Box(0, 0, 0, 16, 8, 16));
            case RIM_HIGH -> List.of(new Box(0, 8, 0, 16, 16, 16));
            case EYE_LOW -> List.of(new Box(0, 0, 0, 16, 8 - EYE_SINK, 16));
            case EYE_HIGH -> List.of(new Box(0, 8, 0, 16, 16 - EYE_SINK, 16));
            case CORNER_LOW -> corner(0);
            case CORNER_HIGH -> corner(8);
            case BAR_LOW -> List.of(new Box(SLIM_FROM, 0, 0, SLIM_TO, 8, 16));
            case BAR_HIGH -> List.of(new Box(SLIM_FROM, 8, 0, SLIM_TO, 16, 16));
            case POST -> List.of(new Box(SLIM_FROM, 0, 0, SLIM_TO, 16, 16));
            case JOINT -> List.of(new Box(SLIM_FROM, 0, 0, SLIM_TO, 8, 16), new Box(0, 8, 0, 16, 16, 16));
        };
    }

    private static List<Box> corner(int y)
    {
        return List.of(new Box(CUT, y, 0, 16, y + 8, 16), new Box(0, y, CUT, CUT, y + 8, 16), new Box(CUT_INNER, y, CUT_INNER, CUT, y + 8, CUT));
    }
}
