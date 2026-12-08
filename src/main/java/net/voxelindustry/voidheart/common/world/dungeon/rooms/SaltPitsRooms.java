package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * A salt mine sunk whole into the void's rock: a chapel carved from the salt with its chandeliers, galleries timbered every few blocks with a loaded
 * cart waiting at the head of the line, shafts climbed by ladder past rotting landings, brine lakes crossed on boardwalks, stair halls carved between
 * the levels, lamp rooms and a strongroom.
 */
public final class SaltPitsRooms
{
    public static final String CHAPEL = "salt_chapel";
    public static final String GALLERY = "gallery";
    public static final String SHAFT = "shaft";
    public static final String BRINE_CHAMBER = "brine_chamber";
    public static final String STAIR_HALL = "stair_hall";
    public static final String LAMP_ROOM = "lamp_room";
    public static final String STRONGROOM = "strongroom";

    private static final int HEADROOM = 3;
    private static final int LOWEST_SAFE_TREAD = HEADROOM + 1;
    /** Mine sets: a post each side and a cap across, this many blocks apart. */
    private static final int SET_SPACING = 4;
    private static final int LANDING_SPACING = 4;
    private static final int CHANDELIER_SPACING = 6;
    /** How far into a gallery the tripwire lies at the least, so a cart gathers some speed before it reaches whoever crossed it. */
    private static final int TRIP_FROM_CART = 5;

    private SaltPitsRooms()
    {
    }

    /**
     * The landmark: a long hall carved whole from the salt, its floor cut in tiles, reliefs between salt pillars along the walls, chandeliers down its
     * length and an altar on a dais at the far end.
     */
    static void chapel(RoomCanvas c)
    {
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        int mid = breadth / 2;
        for (int u = 1; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
                c.setUV(u, 0, v, (u / 2 + v / 2) % 2 == 0 ? FLOOR_TRIM : FLOOR);
        }

        int relief = Math.min(c.h - 2, 6);
        for (int u = 2; u < length - 1; u++)
        {
            boolean pillar = u % SET_SPACING == 0;
            for (int y = 1; y < c.h; y++)
            {
                if (pillar)
                {
                    c.setUV(u, y, 1, COLUMN, Direction.UP);
                    c.setUV(u, y, breadth - 1, COLUMN, Direction.UP);
                }
                else if (y >= 2 && y <= relief)
                {
                    c.setUV(u, y, 0, PANEL);
                    c.setUV(u, y, breadth, PANEL);
                }
            }
        }

        // Pews in two blocks either side of the aisle, facing the altar
        var towardAltar = c.forward();
        for (int u = 3; u < length - 6; u += 2)
        {
            for (int v = 3; v < breadth - 2; v++)
            {
                if (Math.abs(v - mid) > 1)
                    c.setUV(u, 1, v, STAIRS, towardAltar.getOpposite());
            }
        }
        c.fillUV(1, 1, mid, length - 5, 1, mid, RUNNER);

        // The dais, a step up the width of the aisle and more, and the altar on it
        int dais = length - 4;
        c.fillUV(dais, 1, mid - 3, dais, 1, mid + 3, SLAB);
        c.fillUV(dais + 1, 1, mid - 3, length - 1, 1, mid + 3, FLOOR_TRIM);
        c.fillUV(length - 2, 2, mid - 1, length - 2, 2, mid + 1, METAL_CUT);
        c.setUV(length - 2, 3, mid - 1, CANDLE);
        c.setUV(length - 2, 3, mid + 1, CANDLE);
        if (c.h - 2 > 4)
            c.fillUV(length - 1, 3, mid, length - 1, Math.min(c.h - 2, 7), mid, WALL_TRIM);

        for (int u = CHANDELIER_SPACING / 2 + 1; u < length - 2; u += CHANDELIER_SPACING)
            chandelier(c, u, mid, Math.max(1, c.h / 3));
    }

    /** A salt chandelier hung on a chain, low enough to light the hall but never into a walkway's headroom. */
    private static void chandelier(RoomCanvas c, int u, int v, int drop)
    {
        int bottom = Math.max(c.h - 1 - drop, HEADROOM + 2);
        if (bottom >= c.h)
            return;
        for (int y = c.h - 1; y > bottom; y--)
            c.setUV(u, y, v, CHAIN, Direction.UP);
        c.setUV(u, bottom, v, CHANDELIER);
    }

    /**
     * A mine gallery timbered every few blocks, with a line of track down its middle. A loaded cart waits on a platform at one end, chocked at the
     * head of a short slope, and a tripwire is strung across the gallery partway down: whoever crosses it lets the cart go.
     */
    static void gallery(RoomCanvas c)
    {
        c.rigid = true;
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        // The caps sit over a walkway's headroom, so the walkways cut through a set's posts at most
        int cap = HEADROOM + 1;
        for (int u = SET_SPACING; u < length; u += SET_SPACING)
            mineSet(c, u, breadth, Math.min(cap, c.h));
        for (int u = SET_SPACING * 2; u < length - 1; u += SET_SPACING * 2)
            c.setUV(u + 1, cap - 1, 1, LANTERN, Direction.DOWN, true);
        c.setUV(length - 1, 1, 1, BARREL, Direction.UP);
        c.setUV(length - 1, 1, breadth - 1, BARREL, Direction.UP);
        c.afterDoors(canvas -> track(canvas, breadth / 2));
    }

    /** Two posts against the walls and a cap across between them, under the gallery's roof. */
    private static void mineSet(RoomCanvas c, int u, int breadth, int cap)
    {
        var across = c.side();
        for (int y = 1; y < cap; y++)
        {
            c.setUV(u, y, 1, FRAME, Direction.UP);
            c.setUV(u, y, breadth - 1, FRAME, Direction.UP);
        }
        if (cap >= c.h)
            return;
        for (int v = 1; v < breadth; v++)
            c.setUV(u, cap, v, LOG, across);
    }

    /**
     * Lays the track once the walkways are cut. The cart goes at whichever end leaves its platform clear of them; with neither, the gallery keeps a
     * bare line.
     */
    private static void track(RoomCanvas c, int v)
    {
        int length = c.length();
        boolean atBack = cartFits(c, v, false);
        boolean atFront = !atBack && cartFits(c, v, true);
        for (int u = 1; u < length; u++)
        {
            if (c.get(uToX(c, u, v), 1, uToZ(c, u, v)).isPassable() && c.get(uToX(c, u, v), 0, uToZ(c, u, v)).isAnchor())
            {
                c.setUV(u, 1, v, RAIL, c.forward());
                c.keepUV(u, 1, v);
            }
        }
        if (!atBack && !atFront)
            return;

        // The cart's end of the line: a platform two long, the cart on its far block and a slope down from it toward the run
        int platform = atBack ? 1 : length - 2;
        int toward = atBack ? 1 : -1;
        var runs = atBack ? c.forward() : c.back();
        c.setUV(platform, 1, v, FLOOR_TRIM);
        c.setUV(platform + toward, 1, v, FLOOR_TRIM);
        c.setUV(platform, 2, v, AIR);
        c.setUV(platform + toward, 2, v, ORE_CART, runs);
        c.setUV(platform + 2 * toward, 1, v, RAIL_SLOPE, runs.getOpposite());
        for (int step = 0; step < 3; step++)
        {
            for (int y = 1; y <= 3; y++)
                c.keepUV(platform + step * toward, y, v);
        }

        int cartU = platform + toward;
        // A cart with no trip down its line would never run: the line keeps an empty platform instead
        if (!trip(c, v, cartU, toward))
            c.setUV(cartU, 2, v, AIR);
    }

    private static boolean cartFits(RoomCanvas c, int v, boolean atFront)
    {
        int length = c.length();
        if (length < TRIP_FROM_CART + 4)
            return false;
        int platform = atFront ? length - 2 : 1;
        int toward = atFront ? -1 : 1;
        for (int step = 0; step < 3; step++)
        {
            int u = platform + step * toward;
            for (int y = 0; y <= 3; y++)
            {
                if (c.isWalkway(uToX(c, u, v), y, uToZ(c, u, v)))
                    return false;
            }
        }
        return true;
    }

    /** Strings a tripwire across the gallery between hooks on its two walls, where the walls stand whole behind them. */
    private static boolean trip(RoomCanvas c, int v, int cartU, int toward)
    {
        int length = c.length();
        int breadth = c.breadth();
        int nearest = cartU + toward * TRIP_FROM_CART;
        for (int offset = 0; offset < length; offset++)
        {
            int u = nearest + toward * offset;
            if (u <= 1 || u >= length - 1)
                return false;
            if (u % SET_SPACING == 0 || !c.get(uToX(c, u, 0), 1, uToZ(c, u, 0)).isAnchor() || !c.get(uToX(c, u, breadth), 1, uToZ(c, u, breadth)).isAnchor())
                continue;
            if (!c.get(uToX(c, u, 1), 1, uToZ(c, u, 1)).isPassable() || !c.get(uToX(c, u, breadth - 1), 1, uToZ(c, u, breadth - 1)).isPassable())
                continue;
            var across = c.side();
            c.setUV(u, 1, 1, TRIP_HOOK, across);
            c.setUV(u, 1, breadth - 1, TRIP_HOOK, across.getOpposite());
            for (int wire = 2; wire < breadth - 1; wire++)
            {
                c.setUV(u, 1, wire, TRIPWIRE, across);
                c.keepUV(u, 1, wire);
            }
            c.keepUV(u, 1, 1);
            c.keepUV(u, 1, breadth - 1);
            return true;
        }
        return false;
    }

    private static int uToX(RoomCanvas c, int u, int v)
    {
        return c.alongX ? u : v;
    }

    private static int uToZ(RoomCanvas c, int u, int v)
    {
        return c.alongX ? v : u;
    }

    /**
     * A shaft sunk through the levels: timber cribbing up its corners, a ladder up one wall past plank landings, and a windlass's chain hanging down
     * the middle. The top landing keeps a chest.
     */
    static void shaft(RoomCanvas c)
    {
        c.rigid = true;
        c.shell(WALL, FLOOR, CEILING);
        for (int x : new int[] { 1, c.w - 1 })
        {
            for (int z : new int[] { 1, c.d - 1 })
            {
                for (int y = 1; y < c.h; y++)
                    c.set(x, y, z, FRAME, Direction.UP);
            }
        }
        int cx = c.w / 2;
        int cz = c.d / 2;
        for (int x = 1; x < c.w; x++)
            c.set(x, c.h - 1, cz, LOG, Direction.EAST);
        for (int y = c.h - 2; y > HEADROOM + 1; y--)
            c.set(cx, y, cz, CHAIN, Direction.UP);
        c.set(cx, 1, cz, BARREL, Direction.UP);
        c.afterDoors(canvas -> landings(canvas, cx));
    }

    /** Landings along the north wall every few blocks, reached by a ladder that runs up beside them. */
    private static void landings(RoomCanvas c, int ladderX)
    {
        int top = c.h - 1 - HEADROOM;
        if (c.fragment || top < LANDING_SPACING || c.isWalkway(ladderX, 1, 1))
        {
            c.set(c.w / 2, c.h - 2, c.d / 2, LANTERN, Direction.DOWN, true);
            return;
        }
        int lastLanding = 0;
        for (int y = LANDING_SPACING; y <= top; y += LANDING_SPACING)
        {
            for (int x = 2; x < c.w - 1; x++)
            {
                for (int z = 1; z <= 2; z++)
                {
                    if (x == ladderX && z == 1)
                        continue;
                    c.set(x, y, z, PLANKS);
                }
            }
            for (int above = 1; above <= HEADROOM && y + above < c.h - 1; above++)
            {
                for (int x = 2; x < c.w - 1; x++)
                {
                    for (int z = 1; z <= 2; z++)
                    {
                        if (c.get(x, y + above, z) != FRAME)
                            c.set(x, y + above, z, AIR);
                    }
                }
            }
            c.set(c.w - 2, y + 1, 2, LANTERN);
            lastLanding = y;
        }
        for (int y = 1; y <= lastLanding + 1 && y < c.h - 1; y++)
        {
            c.set(ladderX, y, 1, LADDER, Direction.SOUTH);
            c.keep(ladderX, y, 1);
        }
        if (lastLanding > 0)
            c.set(2, lastLanding + 1, 2, CHEST, Direction.SOUTH);
    }

    /**
     * A brine lake filling most of the floor, crossed on a boardwalk on posts, with salt hanging from the roof over it and lamps on posts at its corners.
     */
    static void brineChamber(RoomCanvas c)
    {
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        if (length >= 6 && breadth >= 6)
        {
            int x0 = 2;
            int z0 = 2;
            c.pool(x0, z0, c.w - 2, c.d - 2, 2);
            int mid = breadth / 2;
            for (int u = 1; u < length; u++)
            {
                c.setUV(u, 0, mid, PLANKS);
                if (u % 3 == 0)
                    c.setUV(u, -1, mid, FRAME, Direction.UP);
            }
            for (int x : new int[] { 1, c.w - 1 })
            {
                for (int z : new int[] { 1, c.d - 1 })
                {
                    c.set(x, 1, z, WOOD_FENCE);
                    c.set(x, 2, z, LANTERN);
                }
            }
        }
        for (int attempt = 0; attempt < c.w * c.d / 12; attempt++)
        {
            int x = 1 + c.random.nextInt(c.w - 1);
            int z = 1 + c.random.nextInt(c.d - 1);
            int drop = 1 + c.random.nextInt(3);
            for (int y = c.h - 1; y >= c.h - drop && y > HEADROOM + 1; y--)
                c.set(x, y, z, COLUMN, Direction.UP);
        }
    }

    /**
     * A hall carved between two levels: a broad flight of salt stairs along one wall up to a gallery over the far end, with a balustrade along its
     * edge and a chandelier over the hall.
     */
    static void stairHall(RoomCanvas c)
    {
        c.rigid = true;
        c.shell(WALL, FLOOR, CEILING);
        Architecture.gridFloor(c, 0);
        int length = c.length();
        int top = Math.min(c.h - 1 - HEADROOM, length - 4);
        if (c.fragment || top < LOWEST_SAFE_TREAD || c.breadth() < 5)
        {
            chandelier(c, length / 2, c.breadth() / 2, 2);
            return;
        }
        c.afterDoors(canvas -> flight(canvas, top));
    }

    private static void flight(RoomCanvas c, int top)
    {
        int length = c.length();
        int breadth = c.breadth();
        for (boolean nearWall : new boolean[] { true, false })
        {
            for (boolean rising : new boolean[] { true, false })
            {
                var steps = straightFlight(length, breadth, top, nearWall, rising);
                if (steps.stream().anyMatch(step -> step.y < LOWEST_SAFE_TREAD && walkwayUV(c, step.u, 1, step.v)))
                    continue;
                lay(c, steps, top, rising, nearWall);
                return;
            }
        }
        chandelier(c, length / 2, breadth / 2, 2);
    }

    private static boolean walkwayUV(RoomCanvas c, int u, int y, int v)
    {
        return c.isWalkway(uToX(c, u, v), y, uToZ(c, u, v));
    }

    private record Step(int u, int v, int y)
    {
    }

    /** Two treads wide, one block of rise to each, from the floor at one end up to the gallery's floor. */
    private static List<Step> straightFlight(int length, int breadth, int top, boolean nearWall, boolean rising)
    {
        var steps = new ArrayList<Step>();
        int[] lanes = nearWall ? new int[] { 1, 2 } : new int[] { breadth - 2, breadth - 1 };
        for (int y = 1; y <= top; y++)
        {
            int u = rising ? y : length - y;
            for (int v : lanes)
                steps.add(new Step(u, v, y));
        }
        return steps;
    }

    /** The gallery's cells beyond the flight's top, the full breadth of the hall. */
    private static List<int[]> upperFloor(RoomCanvas c, int top, boolean rising)
    {
        var cells = new ArrayList<int[]>();
        int length = c.length();
        int from = rising ? top + 1 : 1;
        int to = rising ? length - 1 : length - top - 1;
        for (int u = from; u <= to; u++)
        {
            for (int v = 1; v < c.breadth(); v++)
                cells.add(new int[] { u, v });
        }
        return cells;
    }

    private static void lay(RoomCanvas c, List<Step> steps, int top, boolean rising, boolean nearWall)
    {
        int breadth = c.breadth();
        var up = rising ? c.forward() : c.back();
        for (int[] cell : upperFloor(c, top, rising))
        {
            c.setUV(cell[0], top, cell[1], FLOOR);
            for (int y = top + 1; y <= top + HEADROOM && y < c.h; y++)
                c.setUV(cell[0], y, cell[1], AIR);
        }
        // The balustrade along the gallery's edge, open where the flight arrives
        int edge = rising ? top + 1 : c.length() - top - 1;
        for (int v = 1; v < breadth; v++)
        {
            boolean arrival = nearWall ? v <= 2 : v >= breadth - 2;
            if (!arrival)
                c.setUV(edge, top + 1, v, FENCE);
        }
        for (var step : steps)
        {
            c.setUV(step.u, step.y, step.v, STAIRS, up);
            for (int y = step.y; y <= step.y + HEADROOM && y < c.h; y++)
                c.keepUV(step.u, y, step.v);
            for (int y = step.y + 1; y <= step.y + HEADROOM && y < c.h; y++)
                c.setUV(step.u, y, step.v, AIR);
        }
        for (var step : steps)
            supportUV(c, step.u, step.y, step.v);
        for (int[] cell : upperFloor(c, top, rising))
        {
            if (cell[1] % 3 == 0 && (cell[0] == edge))
                supportUV(c, cell[0], top, cell[1]);
        }
        int lampU = rising ? (top + c.length()) / 2 : (c.length() - top) / 2;
        c.setUV(lampU, top + 1, nearWall ? breadth - 1 : 1, LANTERN);
        chandelier(c, rising ? top / 2 : c.length() - top / 2, breadth / 2 + (nearWall ? 1 : -1), 2);
    }

    /** Carved salt under a tread or the gallery's edge down to the floor, stopping at a walkway or a lower tread's headroom. */
    private static void supportUV(RoomCanvas c, int u, int top, int v)
    {
        for (int y = top - 1; y >= 1; y--)
        {
            if (!c.get(uToX(c, u, v), y, uToZ(c, u, v)).isOpen() || walkwayUV(c, u, y, v) || overStep(c, u, y, v))
                return;
            c.setUV(u, y, v, WALL_TRIM);
        }
    }

    private static boolean overStep(RoomCanvas c, int u, int y, int v)
    {
        for (int below = y - 1; below >= Math.max(1, y - HEADROOM); below--)
        {
            if (c.get(uToX(c, u, v), below, uToZ(c, u, v)) == STAIRS)
                return true;
        }
        return false;
    }

    /**
     * Where the miners took their lamps: shelves of lamps along the walls, more hanging from the roof, a bench and barrels of oil. It lies low, as
     * firedamp likes.
     */
    static void lampRoom(RoomCanvas c)
    {
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 2; u < length - 1; u++)
        {
            c.setUV(u, 1, 1, SLAB);
            if (u % 2 == 0)
                c.setUV(u, 2, 1, LANTERN);
        }
        for (int u = 3; u < length - 1; u += 4)
            c.hangingLantern(c.alongX ? u : breadth / 2, c.alongX ? breadth / 2 : u, 1);
        c.setUV(length - 2, 1, breadth - 1, METAL_CUT);
        c.setUV(length - 3, 1, breadth - 1, ANVIL, c.forward());
        c.setUV(2, 1, breadth - 1, BARREL, Direction.UP);
        c.setUV(3, 1, breadth - 1, BARREL, Direction.UP);
    }

    /** A strongroom behind copper bars, its floor cut in tiles, with the takings in chests at the back. Nobody crosses it. */
    static void strongroom(RoomCanvas c)
    {
        c.shell(WALL_TRIM, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 1; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
                c.setUV(u, 0, v, (u + v) % 2 == 0 ? FLOOR_TRIM : METAL_CUT);
        }
        for (int v = 1; v < breadth; v++)
        {
            if (v != breadth / 2)
            {
                c.setUV(2, 1, v, WINDOW);
                c.setUV(2, 2, v, WINDOW);
            }
        }
        int mid = breadth / 2;
        c.setUV(length - 1, 1, mid - 1, CHEST, c.back());
        c.setUV(length - 1, 1, mid + 1, CHEST, c.back());
        c.setUV(length - 1, 1, mid, METAL_BLOCK);
        c.setUV(length - 1, 2, mid, CANDLE);
        c.set(c.w / 2, c.h - 1, c.d / 2, LANTERN, Direction.DOWN, true);
    }
}
