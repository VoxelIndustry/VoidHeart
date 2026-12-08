package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.theatre.StageLift;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * An opera house the void took in pieces: its auditorium with stalls, boxes and a stage over the understage, a marble foyer under a grand stair, a fly
 * tower hung with ropes, a rehearsal stage, the dressing rooms and wardrobe behind, and the royal box with the best of what was left.
 * <p>
 * Every stage stands {@link #DECK} over its understage, so a trap that opens under a player drops them that far, and each has a lift in its understage
 * whose winch raises it flush with the deck, a way back up once found.
 */
final class TheatreRooms
{
    static final String AUDITORIUM = "auditorium";
    static final String GRAND_FOYER = "grand_foyer";
    static final String STAGE = "stage";
    static final String FLY_TOWER = "fly_tower";
    static final String DRESSING_ROOMS = "dressing_rooms";
    static final String WARDROBE = "wardrobe";
    static final String ROYAL_BOX = "royal_box";

    /** How high a stage's deck stands over its understage floor: the fall through a trap. */
    static final int DECK = 6;
    static final int HEADROOM = 3;
    static final int TOP_HEADROOM = 2;
    /** The treads up to this one must keep clear of the doors' walkways, which would cut them away or be blocked by them. */
    private static final int LOWEST_SAFE_TREAD = HEADROOM + 1;
    private static final int LANE = 2;
    /** Depth of a box, from the wall to its parapet. */
    private static final int BOX_DEPTH = 3;
    private static final int BOX_SPACING = 4;
    private static final int TIER_SPACING = 5;
    private static final int PIT_DEPTH = 2;
    private static final int PIT_LENGTH = 3;
    private static final int GALLERY_SPACING = 6;
    private static final int BALCONY_DEPTH = 4;
    /** Traps across and along the stage at the easiest difficulty; harder theatres open more of their deck. */
    private static final int TRAP_ROWS = 2;
    private static final int TRAP_WIDTH = 3;
    private static final int LIFT_SIZE = 2;

    private TheatreRooms()
    {
    }

    // The auditorium -----------------------------------------------------------------------------------------------------

    /**
     * The house: stalls rising toward a sunken orchestra pit, horseshoe tiers of boxes along both walls, a painted ceiling, and beyond the proscenium a
     * stage over its understage, its fly loft hung with ropes. Limelights on the box fronts sweep the stalls, more of them in harder theatres.
     */
    static void auditorium(RoomCanvas c)
    {
        c.rigid = true;
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        int mid = breadth / 2;
        // The pit stands just past the middle, where the walkways meet, so they meet in the stalls
        int stageFront = Math.max(length * 3 / 5, length / 2 + PIT_LENGTH + 1);

        fresco(c, 1, stageFront - 1);
        stalls(c, stageFront - PIT_LENGTH - 2, mid);
        pit(c, stageFront - PIT_LENGTH, stageFront - 1, mid);
        int boxesEnd = stageFront - DECK - 2;
        int lamps = 1 + difficulty(c);
        for (int tier = DECK - 1; tier + HEADROOM + 1 < c.h - 1 && boxesEnd > BOX_SPACING; tier += TIER_SPACING)
            lamps = boxes(c, tier, boxesEnd, lamps);

        stage(c, stageFront, length - 1);
        proscenium(c, stageFront);
        fly(c, stageFront + 2, length - 2);
        if (!c.fragment)
            c.afterDoors(canvas -> stairsToDeck(canvas, stageFront));

        int hub = c.h - 3;
        if (!c.fragment && hub - DECK > 0)
        {
            int u = (stageFront - PIT_LENGTH) / 2;
            chandelier(c, u, hub, mid);
        }
    }

    private static int difficulty(RoomCanvas c)
    {
        return c.blueprint == null ? 1 : Math.max(1, c.blueprint.difficulty());
    }

    /** The painted ceiling between two lengths of the room, framed by a band of plain plaster along the walls. */
    private static void fresco(RoomCanvas c, int fromU, int toU)
    {
        for (int u = fromU; u <= toU; u++)
        {
            for (int v = 1; v < c.breadth(); v++)
                c.setUV(u, c.h, v, FRESCO);
        }
    }

    /** Rows of seats facing the stage, split by a centre aisle and kept off the side lanes, where the stairs to the deck run. */
    private static void stalls(RoomCanvas c, int lastRow, int mid)
    {
        for (int u = 2; u <= lastRow; u += 2)
        {
            for (int v = LANE + 1; v < c.breadth() - LANE; v++)
            {
                if (Math.abs(v - mid) <= 1)
                    continue;
                c.setUV(u, 1, v, SEAT, c.forward());
            }
        }
        c.fillUV(1, 1, mid, lastRow, 1, mid, RUNNER);
    }

    /** The orchestra pit, sunk before the stage, with its stands and an organ at one end. */
    private static void pit(RoomCanvas c, int fromU, int toU, int mid)
    {
        int left = LANE + 1;
        int right = c.breadth() - LANE - 1;
        for (int u = fromU; u <= toU; u++)
        {
            for (int v = left; v <= right; v++)
            {
                c.setUV(u, -PIT_DEPTH, v, BOARDS);
                for (int y = 1 - PIT_DEPTH; y <= 0; y++)
                    c.setUV(u, y, v, AIR);
            }
        }
        for (int v = left + 2; v <= right - 2; v += 2)
        {
            if (Math.abs(v - mid) > 1)
                c.setUV(fromU + 1, 1 - PIT_DEPTH, v, MUSIC_STAND, c.back());
        }
        c.setUV(toU, 1 - PIT_DEPTH, left, ORGAN, c.side());
        c.setUV(toU - 1, 1 - PIT_DEPTH, left, ORGAN_PIPES, c.side());
    }

    /**
     * One tier of boxes along both walls: a floor three deep, a plaster parapet, partitions between boxes and a seat in each. A limelight stands on the
     * parapet of some boxes, facing into the house.
     *
     * @return how many lamps are still to be placed
     */
    private static int boxes(RoomCanvas c, int tier, int lastU, int lamps)
    {
        int breadth = c.breadth();
        for (boolean far : new boolean[] { false, true })
        {
            var into = far ? c.side().getOpposite() : c.side();
            for (int u = 1; u <= lastU; u++)
            {
                for (int depth = 1; depth <= BOX_DEPTH; depth++)
                {
                    int v = far ? breadth - depth : depth;
                    c.setUV(u, tier, v, depth == BOX_DEPTH ? WALL_TRIM : BOARDS);
                    if (u % BOX_SPACING == 0 && depth < BOX_DEPTH)
                    {
                        for (int y = tier + 1; y <= tier + HEADROOM; y++)
                            c.setUV(u, y, v, PANEL);
                    }
                }
                int parapet = far ? breadth - BOX_DEPTH : BOX_DEPTH;
                c.setUV(u, tier + 1, parapet, PANEL);
                if (u % BOX_SPACING == BOX_SPACING / 2)
                {
                    c.setUV(u, tier + 1, far ? breadth - 1 : 1, SEAT, into);
                    if (lamps > 0 && (u / BOX_SPACING + (far ? 1 : 0) + tier) % 2 == 0)
                    {
                        c.setUV(u, tier + 2, parapet, LIMELIGHT, into);
                        lamps--;
                    }
                    else
                        c.setUV(u, tier + 2, parapet, CANDELABRA, into);
                }
            }
        }
        return lamps;
    }

    /**
     * A stage from {@code fromU} to {@code toU}: its deck {@link #DECK} over the understage, a patch of traps in it, a lift at its back corner raised by a
     * winch below, footlights along its edge and scenery at its back.
     */
    static void stage(RoomCanvas c, int fromU, int toU)
    {
        int breadth = c.breadth();
        int mid = breadth / 2;
        int trapFrom = fromU + 2;
        // The lift stands in the side lanes, apart from the traps across the middle, so they may run on past it
        int trapTo = Math.min(toU - 2, trapFrom + TRAP_ROWS + difficulty(c) / 2);
        int liftU = toU - LIFT_SIZE - 1;
        int liftV = LANE;

        for (int u = fromU; u <= toU; u++)
        {
            for (int v = 1; v < breadth; v++)
            {
                for (int y = 1; y < DECK; y++)
                    c.setUV(u, y, v, AIR);
                // A torn-off piece of a stage keeps plain boards: its machinery went with the rest of the theatre
                boolean trap = !c.fragment && u >= trapFrom && u <= trapTo && Math.abs(v - mid) <= TRAP_WIDTH / 2;
                boolean lift = !c.fragment && u >= liftU && u < liftU + LIFT_SIZE && v >= liftV && v < liftV + LIFT_SIZE;
                c.setUV(u, DECK, v, trap ? STAGE_TRAP : lift ? AIR : BOARDS, c.forward());
                if (lift)
                {
                    c.setUV(u, 0, v, STAGE_LIFT);
                    c.setUV(u, -1, v, FLOOR);
                }
                // Posts under the deck, away from the traps' fall and the lift's shaft
                boolean nearLift = u >= liftU - 1 && u <= liftU + LIFT_SIZE && v >= liftV - 1 && v <= liftV + LIFT_SIZE;
                if (u > fromU && u % 4 == 0 && v % 4 == 0 && !trap && !nearLift && !isUnderTrap(u, v, trapFrom, trapTo, mid))
                {
                    for (int y = 1; y < DECK; y++)
                        c.setUV(u, y, v, COLUMN, Direction.UP);
                }
            }
        }

        // The apron facing the house, with a low door into the understage at one side
        for (int v = 1; v < breadth; v++)
        {
            for (int y = 1; y < DECK; y++)
                c.setUV(fromU, y, v, y == DECK - 1 ? WALL_TRIM : PANEL);
        }
        c.setUV(fromU, 1, breadth - LANE - 1, AIR);
        c.setUV(fromU, 2, breadth - LANE - 1, AIR);

        if (!c.fragment)
        {
            keepShaft(c, liftU, liftV);
            c.afterDoors(canvas -> winch(canvas, fromU, toU, liftU, liftV, trapFrom, trapTo, mid));
        }
        for (int v = LANE + 1; v < breadth - LANE; v += 2)
            c.setUV(fromU, DECK + 1, v, FOOTLIGHT, c.back());
        for (int v = 1; v < breadth; v++)
        {
            if (v < liftV + LIFT_SIZE + 1)
                continue;
            c.setUV(toU, DECK + 1, v, SCENERY_FLAT, c.back());
        }
        // What the company left in the understage
        c.setUV(toU, 1, breadth - 2, TRUNK, c.back());
        c.setUV(toU - 1, 1, breadth - 2, TRUNK, c.side().getOpposite());
        c.setUV(fromU + 1, 1, 1, LANTERN);
    }

    /**
     * The lift's winch, on the understage floor within its reach, a block clear of the shaft and kept off the walkways, which would clear it away, and
     * from under the traps. Where there is no such spot the lift is taken out.
     */
    private static void winch(RoomCanvas c, int fromU, int toU, int liftU, int liftV, int trapFrom, int trapTo, int mid)
    {
        for (int ring = 2; ring < StageLift.WINCH_REACH; ring++)
        {
            for (int u = liftU - ring; u <= liftU + LIFT_SIZE - 1 + ring; u++)
            {
                for (int v = liftV - ring; v <= liftV + LIFT_SIZE - 1 + ring; v++)
                {
                    boolean onRing = u == liftU - ring || u == liftU + LIFT_SIZE - 1 + ring || v == liftV - ring || v == liftV + LIFT_SIZE - 1 + ring;
                    if (!onRing || u <= fromU || u > toU || v < 1 || v >= c.breadth() || isUnderTrap(u, v, trapFrom, trapTo, mid))
                        continue;
                    int x = c.alongX ? u : v;
                    int z = c.alongX ? v : u;
                    if (c.isWalkway(x, 1, z) || c.get(x, 1, z) != AIR || !c.get(x, 0, z).isCube())
                        continue;
                    c.setUV(u, 1, v, LIFT_WINCH, c.back());
                    c.keepUV(u, 1, v);
                    c.keepUV(u, 0, v);
                    return;
                }
            }
        }
        // Nowhere to stand a winch: the hole is boarded over and the lift goes, the flights to the deck being the way up
        for (int u = liftU; u < liftU + LIFT_SIZE; u++)
        {
            for (int v = liftV; v < liftV + LIFT_SIZE; v++)
            {
                c.setUV(u, DECK, v, BOARDS, c.forward());
                c.setUV(u, 0, v, FLOOR);
            }
        }
    }

    /**
     * Keeps the lift's machinery from the plan's later passes: its floor, platform and shaft with headroom over the deck, the air beside the shaft,
     * where a stray block would stop it short, and the deck around the hole that it stops flush with.
     */
    private static void keepShaft(RoomCanvas c, int liftU, int liftV)
    {
        for (int u = liftU - 1; u <= liftU + LIFT_SIZE; u++)
        {
            for (int v = liftV - 1; v <= liftV + LIFT_SIZE; v++)
            {
                boolean shaft = u >= liftU && u < liftU + LIFT_SIZE && v >= liftV && v < liftV + LIFT_SIZE;
                for (int y = shaft ? -1 : 1; y <= (shaft ? DECK + TOP_HEADROOM : DECK); y++)
                    c.keepUV(u, y, v);
            }
        }
    }

    /** A chandelier's hub on its chain from the ceiling. */
    static void chandelier(RoomCanvas c, int u, int hub, int v)
    {
        for (int y = hub + 1; y < c.h; y++)
            c.setUV(u, y, v, CHAIN, Direction.UP);
        c.setUV(u, hub, v, CHANDELIER);
    }

    private static boolean isUnderTrap(int u, int v, int trapFrom, int trapTo, int mid)
    {
        return u >= trapFrom - 1 && u <= trapTo + 1 && Math.abs(v - mid) <= TRAP_WIDTH / 2 + 1;
    }

    /** The proscenium arch: pilasters either side, a cornice and plaster above, and the house curtain drawn back to either side. */
    private static void proscenium(RoomCanvas c, int stageFront)
    {
        int breadth = c.breadth();
        int arch = Math.min(c.h - 3, DECK + 9);
        for (int v = 1; v < breadth; v++)
        {
            for (int y = arch; y < c.h; y++)
                c.setUV(stageFront, y, v, y == arch ? WALL_TRIM : WALL);
            // The pilasters stand inside the wings, so the flights up the sides of the house come out onto the deck past them
            boolean side = v == LANE + 1 || v == breadth - LANE - 1;
            if (side)
            {
                for (int y = DECK + 1; y < arch; y++)
                    c.setUV(stageFront, y, v, COLUMN, Direction.UP);
            }
            boolean curtain = Math.abs(v - (LANE + 2)) <= 1 || Math.abs(v - (breadth - LANE - 2)) <= 1;
            boolean wing = v <= LANE || v >= breadth - LANE;
            for (int y = DECK + 1; y < arch; y++)
            {
                if (!wing && (curtain || y == arch - 1))
                    c.setUV(stageFront + 1, y, v, VELVET);
            }
        }
    }

    /** Ropes hanging from the loft over a stage, some ending in sandbags, at spots its random picks. */
    private static void fly(RoomCanvas c, int fromU, int toU)
    {
        int breadth = c.breadth();
        for (int u = fromU; u <= toU; u += 2)
        {
            int v = 2 + c.random.nextInt(Math.max(1, breadth - 3));
            int drop = 2 + c.random.nextInt(4);
            int bottom = Math.max(DECK + HEADROOM + 2, c.h - drop);
            for (int y = c.h - 1; y >= bottom; y--)
                c.setUV(u, y, v, ROPES, c.forward());
            if (c.random.nextBoolean() && bottom - 1 > DECK + HEADROOM)
                c.setUV(u, bottom - 1, v, SANDBAG, c.forward());
        }
    }

    /** Flights up both sides of the house to the deck, each where the doors' walkways leave it room. */
    private static void stairsToDeck(RoomCanvas c, int stageFront)
    {
        for (int lane : new int[] { 1, c.breadth() - LANE })
            flight(c, stageFront - DECK, lane, DECK);
    }

    // The foyer ---------------------------------------------------------------------------------------------------------------

    /**
     * Marble under a painted ceiling, with a rosso border, pilasters along the walls and a grand stair up to a balcony at its far end, where
     * limelights watch the floor below.
     */
    static void grandFoyer(RoomCanvas c)
    {
        c.rigid = true;
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        int mid = breadth / 2;
        int balcony = Math.min(DECK, c.h - HEADROOM - 2);
        int balconyFrom = length - BALCONY_DEPTH;

        for (int u = 1; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
            {
                boolean border = u == 1 || v == 1 || u == length - 1 || v == breadth - 1;
                c.setUV(u, 0, v, border || (u + v) % 6 == 0 ? MARBLE_INLAY : MARBLE);
            }
        }
        fresco(c, 1, length - 1);
        for (int u = 2; u < length - 1; u += 4)
        {
            for (int v : new int[] { 1, breadth - 1 })
            {
                for (int y = 1; y < c.h; y++)
                    c.setUV(u, y, v, y == c.h - 1 ? WALL_TRIM : COLUMN, Direction.UP);
            }
            c.setUV(u + 2, 3, 1, SCONCE, c.side());
            c.setUV(u + 2, 3, breadth - 1, SCONCE, c.side().getOpposite());
        }
        c.fillUV(2, 1, mid, balconyFrom - balcony - 2, 1, mid, RUNNER);

        if (balcony < LOWEST_SAFE_TREAD)
            return;
        for (int u = balconyFrom; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
            {
                c.setUV(u, balcony, v, MARBLE);
                for (int y = 1; y < balcony; y++)
                {
                    if (u == balconyFrom && v % 4 == 0)
                        c.setUV(u, y, v, COLUMN, Direction.UP);
                }
            }
        }
        c.setUV(length - 2, balcony + 1, 2, CANDELABRA, c.back());
        c.setUV(length - 2, balcony + 1, breadth - 2, CANDELABRA, c.back());
        if (c.fragment)
        {
            balconyRail(c, balconyFrom, balcony, new boolean[breadth + 1]);
            return;
        }
        int top = balcony;
        c.afterDoors(canvas ->
        {
            // The grand stair up the middle, or where the walkways leave it no room, a narrower stair up either side
            var arrivals = new boolean[breadth + 1];
            if (flight(canvas, balconyFrom - top, mid - 1, top, 3))
                markArrival(arrivals, mid - 1, 3);
            else
            {
                if (flight(canvas, balconyFrom - top, 2, top, LANE))
                    markArrival(arrivals, 2, LANE);
                if (flight(canvas, balconyFrom - top, breadth - 1 - LANE, top, LANE))
                    markArrival(arrivals, breadth - 1 - LANE, LANE);
            }
            balconyRail(canvas, balconyFrom, top, arrivals);
        });
    }

    private static void markArrival(boolean[] arrivals, int from, int width)
    {
        for (int v = from; v < from + width; v++)
            arrivals[v] = true;
    }

    /** The balcony's rail, open where a stair arrives, with limelights along it watching the floor below. */
    private static void balconyRail(RoomCanvas c, int u, int balcony, boolean[] arrivals)
    {
        int lamps = 1 + difficulty(c) / 2;
        for (int v = 1; v < c.breadth(); v++)
        {
            if (arrivals[v])
                continue;
            boolean lamp = lamps > 0 && v % 4 == 2 && !arrivals[v - 1] && !arrivals[v + 1];
            c.setUV(u, balcony + 1, v, lamp ? LIMELIGHT : FENCE, c.back());
            if (lamp)
                lamps--;
        }
    }

    // The rehearsal stage -----------------------------------------------------------------------------------------------

    /** A smaller stage for rehearsals, its traps and lift like the house's, before a few rows of chairs and the stands of a rehearsal band. */
    static void rehearsalStage(RoomCanvas c)
    {
        c.rigid = true;
        Architecture.walls(c);
        int length = c.length();
        // Room for the flights before the stage and for its traps on it
        int stageFront = Math.max(DECK + 1, Math.min(length / 2, length - 5));
        stage(c, stageFront, length - 1);
        for (int u = 2; u < stageFront - DECK - 1; u += 2)
        {
            for (int v = LANE + 1; v < c.breadth() - LANE; v += 2)
                c.setUV(u, 1, v, c.random.nextInt(3) == 0 ? MUSIC_STAND : SEAT, c.forward());
        }
        fly(c, stageFront + 2, length - 2);
        if (!c.fragment)
            c.afterDoors(canvas -> stairsToDeck(canvas, stageFront));
    }

    // The fly tower ---------------------------------------------------------------------------------------------------------

    /**
     * A tall shaft of pale timber over a stage, galleries up its long walls with their cleats and winches, ropes and sandbags hanging down its middle.
     * A flight climbs to the first gallery.
     */
    static void flyTower(RoomCanvas c)
    {
        c.rigid = true;
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        int first = GALLERY_SPACING;
        for (int y = first; y < c.h - HEADROOM - 1; y += GALLERY_SPACING)
        {
            for (boolean far : new boolean[] { false, true })
            {
                var into = far ? c.side().getOpposite() : c.side();
                for (int u = 1; u < length; u++)
                {
                    for (int depth = 1; depth <= LANE; depth++)
                        c.setUV(u, y, far ? breadth - depth : depth, PLANKS);
                    c.setUV(u, y + 1, far ? breadth - LANE - 1 : LANE + 1, WOOD_FENCE);
                    if (u % 3 == 1)
                        c.setUV(u, y + 2, far ? breadth - 1 : 1, ROPE_CLEAT, into);
                }
                c.setUV(length - 2, y + 1, far ? breadth - 1 : 1, WINCH, into);
            }
        }
        for (int u = 2; u < length - 1; u += 2)
        {
            int v = LANE + 2 + c.random.nextInt(Math.max(1, breadth - 2 * LANE - 3));
            int bottom = Math.max(HEADROOM + 1, c.h - 4 - c.random.nextInt(Math.max(1, c.h / 2)));
            for (int y = c.h - 1; y >= bottom; y--)
                c.setUV(u, y, v, ROPES, c.forward());
            if (c.random.nextBoolean() && bottom - 1 > HEADROOM)
                c.setUV(u, bottom - 1, v, SANDBAG, c.forward());
        }
        for (int u = 1; u < length; u += 4)
            c.setUV(u, 1, breadth / 2, SCENERY_FLAT, c.random.nextBoolean() ? c.side() : c.side().getOpposite());
        c.set(c.w / 2, 1, 1, LANTERN);

        if (!c.fragment && first < c.h - HEADROOM - 1)
        {
            // Up either long wall, from whichever end the walkways leave clear
            int far = breadth - LANE - 2;
            c.afterDoors(canvas ->
            {
                for (int[] at : new int[][] { { length - 1 - first, LANE + 1 }, { length - 1 - first, far }, { 1, LANE + 1 }, { 1, far } })
                {
                    if (flight(canvas, at[0], at[1], first))
                        return;
                }
            });
        }
    }

    // Behind the stage ------------------------------------------------------------------------------------------------------

    /** Dressing tables and their mirrors along one wall, the company's costumes and trunks along the other. */
    static void dressingRooms(RoomCanvas c)
    {
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 2; u < length - 1; u += 3)
        {
            c.setUV(u, 1, 1, DRESSING_TABLE, c.side());
            c.setUV(u, 2, 1, MIRROR, c.side());
            c.setUV(u + 1, 3, 1, SCONCE, c.side());
            var against = c.side().getOpposite();
            var material = switch (c.random.nextInt(3))
            {
                case 0 -> TRUNK;
                case 1 -> DRESS_FORM;
                default -> COSTUME_RACK;
            };
            c.setUV(u, 1, breadth - 1, material, against);
        }
        for (int u = 5; u < length - 1; u += 6)
        {
            for (int v = 1; v <= LANE; v++)
            {
                for (int y = 1; y < Math.min(c.h, HEADROOM + 1); y++)
                    c.setUV(u, y, v, PANEL);
            }
        }
        c.set(c.w / 2, c.h - 1, c.d / 2, LANTERN, Direction.DOWN, true);
    }

    /** Racks of costumes in rows, dress forms between them, trunks and bolts of velvet stacked in the corners. */
    static void wardrobe(RoomCanvas c)
    {
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 2; u < length - 1; u += 3)
        {
            for (int v = 2; v < breadth - 1; v++)
            {
                if (v == breadth / 2)
                    continue;
                c.setUV(u, 1, v, c.random.nextInt(5) == 0 ? DRESS_FORM : COSTUME_RACK, c.forward());
            }
        }
        for (int[] corner : new int[][] { { 1, 1 }, { 1, breadth - 1 }, { length - 1, 1 }, { length - 1, breadth - 1 } })
        {
            int height = 1 + c.random.nextInt(2);
            for (int y = 1; y <= height; y++)
                c.setUV(corner[0], y, corner[1], VELVET);
        }
        c.setUV(length - 2, 1, 1, TRUNK, c.back());
        c.setUV(2, 1, breadth - 1, TRUNK, c.side().getOpposite());
        c.set(c.w / 2, c.h - 1, c.d / 2, LANTERN, Direction.DOWN, true);
    }

    /** The royal box: velvet walls under a gilt cornice, carpet, two seats and the chests of what the house kept best. */
    static void royalBox(RoomCanvas c)
    {
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 1; u < length; u++)
        {
            for (int y = 1; y < c.h; y++)
            {
                var material = y == c.h - 1 ? METAL_CUT : VELVET;
                c.setUV(u, y, 1, material);
                c.setUV(u, y, breadth - 1, material);
            }
            for (int v = 2; v < breadth - 1; v++)
                c.setUV(u, 1, v, RUNNER);
        }
        int mid = breadth / 2;
        c.setUV(length / 2, 1, mid - 1, SEAT, c.forward());
        c.setUV(length / 2, 1, mid + 1, SEAT, c.forward());
        for (int u = 2; u < length - 1; u += 2)
            c.setUV(u, 1, 2, CHEST, c.side());
        c.setUV(length - 2, 1, breadth - 2, CANDELABRA, c.back());
        c.setUV(2, 1, breadth - 2, CANDELABRA, c.forward());
    }

    // Shared ------------------------------------------------------------------------------------------------------------------

    /**
     * A flight of {@code rise} stairs, a stair for each block of rise, climbing along the room's length from {@code fromU} toward its far end, across
     * {@code width} lanes from {@code v}. Its top tread is level with the floor it leads onto, every tread has {@link #HEADROOM} clear over it and the
     * top {@link #TOP_HEADROOM}, all kept from later passes, and its foot must keep clear of the walkways.
     *
     * @return whether it was laid
     */
    static boolean flight(RoomCanvas c, int fromU, int v, int rise)
    {
        return flight(c, fromU, v, rise, LANE);
    }

    private static boolean flight(RoomCanvas c, int fromU, int v, int rise, int width)
    {
        for (int tread = 0; tread <= Math.min(rise, LOWEST_SAFE_TREAD - 1); tread++)
        {
            for (int lane = v; lane < v + width; lane++)
            {
                int u = fromU + tread;
                if (c.isWalkway(c.alongX ? u : lane, 1, c.alongX ? lane : u))
                    return false;
            }
        }
        for (int lane = v; lane < v + width; lane++)
        {
            for (int tread = 1; tread <= rise; tread++)
            {
                int u = fromU + tread - 1;
                c.setUV(u, tread, lane, STAIRS, c.forward());
                c.keepUV(u, tread, lane);
                for (int below = 1; below < tread; below++)
                    c.setUV(u, below, lane, PANEL);
                int headroom = tread == rise ? TOP_HEADROOM : HEADROOM;
                for (int y = tread + 1; y <= tread + headroom && y < c.h; y++)
                {
                    c.setUV(u, y, lane, AIR);
                    c.keepUV(u, y, lane);
                }
            }
        }
        return true;
    }
}
