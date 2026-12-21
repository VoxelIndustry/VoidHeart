package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The hold on a ridge's pass, reading as a customs post: a square tower of pale ashlar on one shoulder of the pass, a low wall across the pass from it
 * toward the other shoulder on the border's line, and an arched gate in the wall on a track of trodden ash running through, a toll box set in the gate's
 * seaward post. A herald watches from the tower's top and four Taken stand at the gate's mouths. It keeps clear of every other work, shifting along the
 * pass and shortening its track where one is near, and is laid only where it finds room. Pure.
 * <p>
 * Inland {@code i} is minus z, as everywhere on the coast.
 */
public final class ShoresHold implements ShoresStructure
{
    /** The track's half-width, and the most and least it runs out either side of the wall. */
    public static final int TRACK_HALF  = 1;
    static final int        TRACK_REACH = 40;
    static final int        TRACK_LEAST = 10;
    /** How tall the wall stands over the land, and how far it runs along the pass from the gate on the side away from the tower. */
    public static final int WALL       = 3;
    static final int        WALL_REACH = 18;
    /** The passage's half-width, its posts' half-depth across the wall, how high it stands clear in its middle, and how tall the posts stand over its floor. */
    public static final int GATE_HALF = 1;
    public static final int POST_HALF = 1;
    public static final int ARCH      = 3;
    public static final int GATE_TOP  = 6;
    /** The tower's width, its height from its lowest ground to its roof, and how far from the passage's middle its near face stands. */
    public static final int TOWER      = 5;
    public static final int TALL       = 12;
    static final int        TOWER_NEAR = 12;
    /** How far out from the wall the Taken stand either side of the gate. */
    static final int        GUARD_OUT  = 3;
    /** How far it keeps from every other work. */
    static final int        CLEAR      = 3;
    /** How far along the pass it may shift to keep clear, nearest first. */
    static final int[]      SHIFTS     = { 0, -4, 4, -8, 8, -12, 12 };
    private static final long SALT = 0x701_1B0AL;

    /** One of the hold's guards at its post, in world coordinates, feet on the floor. */
    public record Guard(int x, int y, int z, float yaw, TakenOrigin origin, boolean secondWeapon, boolean herald)
    {
        public boolean inChunk(int chunkX, int chunkZ)
        {
            return x >> 4 == chunkX && z >> 4 == chunkZ;
        }
    }

    private final int         border;
    private final int         wall;
    private final int         pass;
    private final int         side;
    private final int         floor;
    private final int         west;
    private final int         east;
    private final int[]       track;
    private final int         base;
    private final int         towerLow;
    private final int         wallLow;
    private final int         wallHigh;
    private final int[]       wallLand;
    private final int         postFoot;
    private final List<Guard> guards = new ArrayList<>();

    private ShoresHold(ShoresPlan plan, int border, int pass, int side, int west, int east, SplittableRandom random)
    {
        this.border = border;
        this.wall = ShoresTerrain.WEST + border * VoidShores.DOMINION_WIDTH;
        this.pass = pass;
        this.side = side;
        this.west = west;
        this.east = east;

        // The track follows the land in steps of a block out from the gate, level through it
        int[] raw = new int[east - west + 1];
        for (int x = west; x <= east; x++)
        {
            int sum = 0;
            for (int i = pass - TRACK_HALF; i <= pass + TRACK_HALF; i++)
                sum += land(plan, x, i);
            raw[x - west] = Math.round(sum / (float) (TRACK_HALF * 2 + 1));
        }
        int sum = 0;
        for (int x = wall - POST_HALF; x <= wall + POST_HALF; x++)
            sum += raw[x - west];
        floor = Math.round(sum / (float) (POST_HALF * 2 + 1));
        track = new int[raw.length];
        for (int x = wall - POST_HALF; x <= wall + POST_HALF; x++)
            track[x - west] = floor;
        for (int x = wall + POST_HALF + 1; x <= east; x++)
            track[x - west] = Math.clamp(raw[x - west], track[x - west - 1] - 1, track[x - west - 1] + 1);
        for (int x = wall - POST_HALF - 1; x >= west; x--)
            track[x - west] = Math.clamp(raw[x - west], track[x - west + 1] - 1, track[x - west + 1] + 1);

        towerLow = side > 0 ? pass + TOWER_NEAR : pass - TOWER_NEAR - TOWER + 1;
        int lowest = Integer.MAX_VALUE;
        for (int x = wall - TOWER / 2; x <= wall + TOWER / 2; x++)
        {
            for (int i = towerLow; i < towerLow + TOWER; i++)
                lowest = Math.min(lowest, land(plan, x, i));
        }
        base = lowest;

        int towerward = pass + side * (TOWER_NEAR - 1);
        int away = pass - side * WALL_REACH;
        wallLow = Math.min(towerward, away);
        wallHigh = Math.max(towerward, away);
        wallLand = new int[wallHigh - wallLow + 1];
        for (int i = wallLow; i <= wallHigh; i++)
            wallLand[i - wallLow] = land(plan, wall, i);

        int foot = floor;
        for (int x = wall - POST_HALF; x <= wall + POST_HALF; x++)
        {
            foot = Math.min(foot, land(plan, x, pass - GATE_HALF - 1));
            foot = Math.min(foot, land(plan, x, pass + GATE_HALF + 1));
        }
        postFoot = foot;

        int towerMiddle = towerLow + TOWER / 2;
        guards.add(new Guard(wall, base + TALL + 1, -towerMiddle, side > 0 ? 0 : 180, TakenOrigin.OVERWORLD, false, true));
        for (int across : new int[] { -1, 1 })
        {
            for (int i : new int[] { pass - GATE_HALF - 1, pass + GATE_HALF + 1 })
            {
                int x = wall + across * GUARD_OUT;
                guards.add(new Guard(x, land(plan, x, i) + 1, -i, across < 0 ? 90 : 270, TakenOrigin.draw(random.nextDouble()), random.nextBoolean(), false));
            }
        }
    }

    /**
     * Lays the hold on a ridge border's pass, or null where it finds no room.
     *
     * @param border the dominion east of the border, 1 to 7
     */
    static @Nullable ShoresHold lay(ShoresClear clear, int border)
    {
        var plan = clear.plan();
        var random = new SplittableRandom(plan.seed() ^ SALT ^ border * 0x9E37_79B9_7F4A_7C15L);
        int side = random.nextBoolean() ? 1 : -1;
        int wall = ShoresTerrain.WEST + border * VoidShores.DOMINION_WIDTH;
        for (int shift : SHIFTS)
        {
            int pass = Math.round(ShoresTerrain.PASS_AT) + shift;
            int towerLow = side > 0 ? pass + TOWER_NEAR : pass - TOWER_NEAR - TOWER + 1;
            int towerward = pass + side * (TOWER_NEAR - 1);
            int away = pass - side * WALL_REACH;
            // The tower, the wall and the gate with its guards must all find room
            if (!clear.free(wall - TOWER / 2 - CLEAR, -(towerLow - CLEAR), wall + TOWER / 2 + CLEAR, -(towerLow + TOWER - 1 + CLEAR))
                || !clear.free(wall - CLEAR, -(Math.min(towerward, away) - CLEAR), wall + CLEAR, -(Math.max(towerward, away) + CLEAR))
                || !clear.free(wall - GUARD_OUT - CLEAR, -(pass - GATE_HALF - 1 - CLEAR), wall + GUARD_OUT + CLEAR, -(pass + GATE_HALF + 1 + CLEAR)))
                continue;
            // The track runs out either side as far as it finds room
            int west = wall - GUARD_OUT - 1;
            while (west > wall - TRACK_REACH && clear.free(west - 1 - CLEAR, -(pass - TRACK_HALF - CLEAR), west - 1, -(pass + TRACK_HALF + CLEAR)))
                west--;
            int east = wall + GUARD_OUT + 1;
            while (east < wall + TRACK_REACH && clear.free(east + 1, -(pass - TRACK_HALF - CLEAR), east + 1 + CLEAR, -(pass + TRACK_HALF + CLEAR)))
                east++;
            if (wall - west < TRACK_LEAST || east - wall < TRACK_LEAST)
                continue;
            return new ShoresHold(plan, border, pass, side, west, east, random);
        }
        return null;
    }

    private static int land(ShoresPlan plan, int x, int inland)
    {
        return ShoresTerrain.top(plan, x, -inland);
    }

    /** The dominion east of the border it stands on. */
    public int border()
    {
        return border;
    }

    /** The dominion it answers to when nobody is seen on either side of it: the one east of it, or the one west of the sealed one, which has no army. */
    public int dominion()
    {
        return border == ShoresLanding.SEALED ? border - 1 : border;
    }

    /** The x of the wall's line, the border's. */
    public int wall()
    {
        return wall;
    }

    /** How far inland the middle of its gate's passage lies. */
    public int pass()
    {
        return pass;
    }

    /** Whether its tower stands inland of the gate rather than seaward of it. */
    public boolean towerInland()
    {
        return side > 0;
    }

    /** The passage's floor, the top block feet stand on through the gate. */
    public int floor()
    {
        return floor;
    }

    /** Where its track starts and ends along the coast, inclusive. */
    public int west()
    {
        return west;
    }

    public int east()
    {
        return east;
    }

    /** The top block of its track at an x along it. */
    public int trackAt(int x)
    {
        return track[x - west];
    }

    /** The tower's lowest ground and the inland range of its footprint, low and high inclusive. */
    public int base()
    {
        return base;
    }

    public int[] tower()
    {
        return new int[] { wall - TOWER / 2, towerLow, wall + TOWER / 2, towerLow + TOWER - 1 };
    }

    /** The toll box set in the gate's seaward post, facing into the passage: x, y and z. */
    public int[] tollBox()
    {
        return new int[] { wall, floor + 1, -(pass - GATE_HALF - 1) };
    }

    public List<Guard> guards()
    {
        return guards;
    }

    /** Whether a point lies in the gate's passage or its mouths, where walking through it means crossing the wall. */
    public boolean atGate(double x, double z)
    {
        double inland = -z;
        return Math.abs(x - (wall + 0.5)) <= GUARD_OUT + 1 && inland >= pass - GATE_HALF - 0.5 && inland < pass + GATE_HALF + 1.5;
    }

    private boolean inTower(int x, int i)
    {
        return Math.abs(x - wall) <= TOWER / 2 && i >= towerLow && i < towerLow + TOWER;
    }

    private boolean inGate(int x, int i)
    {
        return Math.abs(x - wall) <= POST_HALF && Math.abs(i - pass) <= GATE_HALF + 1;
    }

    private boolean onTrack(int x, int i)
    {
        return x >= west && x <= east && Math.abs(i - pass) <= TRACK_HALF;
    }

    private boolean onWall(int x, int i)
    {
        return x == wall && i >= wallLow && i <= wallHigh && Math.abs(i - pass) > GATE_HALF + 1 && !inTower(x, i);
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        int i = -z;
        if (top == ShoresTerrain.NONE || !onTrack(x, i))
            return top;
        return track[x - west];
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        int i = -z;
        if (inTower(x, i))
            return tower(x, y, i, land);
        if (inGate(x, i))
            return gate(x, y, i, land);
        if (onTrack(x, i))
            return y == track[x - west] ? ShoresBuild.TRACK : ShoresBuild.EMPTY;
        if (onWall(x, i))
            return y > land && y <= land + WALL ? ShoresBuild.ASHLAR : ShoresBuild.EMPTY;
        return ShoresBuild.EMPTY;
    }

    private ShoresBuild tower(int x, int y, int i, int land)
    {
        int roof = base + TALL;
        if (y <= land || y > roof + 1)
            return ShoresBuild.EMPTY;
        int u = x - (wall - TOWER / 2);
        int v = i - towerLow;
        boolean edgeU = u == 0 || u == TOWER - 1;
        boolean edgeV = v == 0 || v == TOWER - 1;
        if (y == roof + 1)
        {
            // Merlons at the corners and the middle of each side, crenels between
            boolean merlon = edgeU && v % 2 == 0 || edgeV && u % 2 == 0;
            return merlon ? ShoresBuild.ASHLAR : ShoresBuild.EMPTY;
        }
        if (y == roof)
            return edgeU || edgeV ? ShoresBuild.ASHLAR : ShoresBuild.FLAGSTONE;
        // A rune cut in the middle of each face under the parapet
        if (y == roof - 2 && (edgeU && v == TOWER / 2 || edgeV && u == TOWER / 2))
            return ShoresBuild.RUNE;
        return ShoresBuild.ASHLAR;
    }

    private ShoresBuild gate(int x, int y, int i, int land)
    {
        int across = Math.abs(i - pass);
        if (across == GATE_HALF + 1)
        {
            // A post either side of the passage, the toll box in the seaward one's foot
            if (y <= land || y > floor + GATE_TOP)
                return ShoresBuild.EMPTY;
            if (y == floor + 1 && x == wall && i == pass - GATE_HALF - 1)
                return ShoresBuild.HOLD;
            return ShoresBuild.ASHLAR;
        }
        if (y == floor)
            return ShoresBuild.TRACK;
        if (y < floor)
            return ShoresBuild.EMPTY;
        if (y < floor + ARCH)
            return ShoresBuild.AIR;
        // The arch: upturned stairs at its shoulders, a lintel over them with a rune in its middle on either face
        if (y == floor + ARCH)
            return across == GATE_HALF ? ShoresBuild.HOLD : ShoresBuild.AIR;
        if (y < floor + GATE_TOP)
            return y == floor + ARCH + 1 && across == 0 && x != wall ? ShoresBuild.RUNE : ShoresBuild.ASHLAR;
        return ShoresBuild.EMPTY;
    }

    /** What a {@link ShoresBuild#HOLD} block is: the toll box, or the upturned stair at the arch's shoulder on the seaward side or the inland one. */
    public enum Piece
    {
        TOLL_BOX,
        SHOULDER_SEAWARD,
        SHOULDER_INLAND
    }

    public Piece pieceAt(int x, int y, int z)
    {
        int i = -z;
        if (y == floor + 1)
            return Piece.TOLL_BOX;
        return i < pass ? Piece.SHOULDER_SEAWARD : Piece.SHOULDER_INLAND;
    }

    @Override
    public int @Nullable [] builtSpan(int x, int z)
    {
        int i = -z;
        if (inTower(x, i))
            return new int[] { base + 1, base + TALL + 1 };
        if (inGate(x, i))
            return Math.abs(i - pass) == GATE_HALF + 1 ? new int[] { postFoot + 1, floor + GATE_TOP } : new int[] { floor, floor + GATE_TOP - 1 };
        if (onTrack(x, i))
            return new int[] { track[x - west], track[x - west] };
        if (onWall(x, i))
        {
            int land = wallLand[i - wallLow];
            return new int[] { land + 1, land + WALL };
        }
        return null;
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }
}
