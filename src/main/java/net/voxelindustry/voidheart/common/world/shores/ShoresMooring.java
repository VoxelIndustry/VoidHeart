package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMob;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusRoster;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobTable;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * One mooring: a pale bollard tower on the strand, a stair climbing inside it to a roofed top, and the great chain running from that top south over the tide
 * and the sea of nothing to a whole piece of a taken world moored there, unworn, its lights still lit and its own creatures in it. The sealed dominion's
 * chain is snapped and holds nothing. Pure.
 */
public final class ShoresMooring
{
    // The tower, from its seaward wall inland, across its width from the chain's middle
    /** How far inland the tower's seaward wall may stand: inland of the tide's reach, and on the strand, behind the wrecks on it where it must. */
    public static final int SOUTH_LEAST  = ShoresTerrain.TIDE + 4;
    public static final int SOUTH_MOST   = ShoresTerrain.STRAND;
    public static final int TOWER_HALF   = 3;
    public static final int TOWER_LENGTH = 11;
    /** The land round the tower levelled with it. */
    public static final int APRON        = 1;
    /** Steps in each of the stair's three flights, and so how high each climbs. */
    public static final int FLIGHT       = 5;
    public static final int FLIGHTS      = 3;
    /** How high over the ground floor its top's floor lies: the chain's start. */
    public static final int RISE         = FLIGHT * FLIGHTS;
    /** How high the posts of the winch house's roof stand over the top's floor, the roof on them. */
    public static final int ROOF         = 4;
    /** The most the land under the tower may rise and fall. */
    private static final int TOWER_RELIEF = 4;
    /** How many of the chain's first cells lie on the tower's top. */
    private static final int LAID        = 3;
    /** Where the top's floor is open over the last flight, inland from the seaward wall, and the bollard beside the flight's head. */
    private static final int STAIRWELL_SOUTH = 4;
    private static final int STAIRWELL_NORTH = 6;
    private static final int BOLLARD         = 3;

    // The chain
    /** How far out over the sea, from the surf, the moored world's edge lies. */
    public static final int OUT_LEAST    = 48;
    public static final int OUT_MOST     = 112;
    /** The steepest the chain's walk runs, in blocks a block, under the half block that would need a jump. */
    public static final double STEEPEST  = 0.45;
    /** How far over the land and the tide's surface the chain's lowest block keeps. */
    public static final int LAND_CLEAR   = 2;
    /** A snapped chain runs this far out past the surf, falling this steeply once over the sea. */
    private static final int    SNAPPED_OUT   = 26;
    private static final double SNAPPED_FALL  = 0.42;
    private static final double SNAPPED_SLACK = 0.12;
    private static final int    SAG_TRIES     = 12;

    // The moored world
    /** Its ground lies this far over the strand's, give or take. */
    private static final int GROUND_LOW  = -3;
    private static final int GROUND_HIGH = 5;
    /** The ground round a hall or corner it brought, out from its walls, ragged past the first of it. */
    private static final int APRON_WIDE  = 4;
    private static final int APRON_SURE  = 2;
    /** Its underside hangs this deep at its edge and this much more under its middle, ragged. */
    private static final int   UNDER_EDGE   = 3;
    private static final int   UNDER_LEAST  = 12;
    private static final int   UNDER_MOST   = 28;
    private static final float UNDER_PER    = 0.85F;
    private static final float UNDER_RAGGED = 6;
    /** Blocks torn loose with it, drifting a little under its underside. */
    private static final int LOOSE_LEAST = 5;
    private static final int LOOSE_MOST  = 9;
    private static final int LOOSE_DROP  = 5;
    /** Room over its ground for what it brought. */
    private static final int ABOVE      = 40;
    /** How deep into a hall or corner its doorway is cut, at most, before it finds the way open. */
    private static final int DOOR_REACH = 16;
    private static final int DOOR_HIGH  = 3;
    public static final int  CHESTS     = 2;

    // Its creatures
    /** A dungeon's roster at this depth. */
    private static final int  DIFFICULTY  = 3;
    private static final int  ENTRY_CLEAR = 6;
    /** The tallest creature stood, as high as the room kept over every spot. */
    private static final int  TALLEST     = 3;
    private static final int  APART       = 3;
    private static final int  HOSTILE_LEAST = 5;
    private static final int  HOSTILE_MOST  = 7;
    private static final int  BEASTS_LEAST  = 2;
    private static final int  BEASTS_MOST   = 4;

    /** The vanilla creatures of a piece of overworld land: its night's monsters, and the farmstead's beasts. */
    public enum Beast
    {
        ZOMBIE(4, true, false),
        SKELETON(3, true, false),
        SPIDER(2, true, true),
        CREEPER(1, true, false),
        COW(3, false, false),
        SHEEP(3, false, false),
        PIG(2, false, false),
        CHICKEN(2, false, false);

        public final int     weight;
        public final boolean hostile;
        /** Wider than a block, so it only stands where nothing solid lies round its spot. */
        public final boolean wide;

        Beast(int weight, boolean hostile, boolean wide)
        {
            this.weight = weight;
            this.hostile = hostile;
            this.wide = wide;
        }
    }

    /**
     * Where one of a moored world's creatures stands as its chunk generates.
     *
     * @param mob the ordinal of its {@link DungeonMob}, {@link DaedalusMob} or {@link Beast}, by its world's kind
     */
    public record Stand(ShoresWreck.Kind kind, int mob, int x, int y, int z, float yaw)
    {
    }

    private final int x;
    private final int south;
    private final int base;
    private final MooringChain chain;
    private final @Nullable ShoresWreck world;
    private final List<Stand> stands;

    private ShoresMooring(int x, int south, int base, MooringChain chain, @Nullable ShoresWreck world, List<Stand> stands)
    {
        this.x = x;
        this.south = south;
        this.base = base;
        this.chain = chain;
        this.world = world;
        this.stands = stands;
    }

    /** The chain's middle, which the tower and the world are centred on. */
    public int x()
    {
        return x;
    }

    /** How far inland the tower's seaward wall stands. */
    public int south()
    {
        return south;
    }

    /** The tower's ground floor, the levelled land's top under it. */
    public int base()
    {
        return base;
    }

    /** Where feet stand on the tower's ground floor. */
    public int floor()
    {
        return base + 1;
    }

    /** Where feet stand on the tower's top, and so on the chain's first cell. */
    public int deck()
    {
        return floor() + RISE;
    }

    public MooringChain chain()
    {
        return chain;
    }

    /** The world it holds, or null for the sealed dominion's snapped chain. */
    public @Nullable ShoresWreck world()
    {
        return world;
    }

    public boolean snapped()
    {
        return world == null;
    }

    public List<Stand> stands()
    {
        return stands;
    }

    /** The doorway in the tower's landward wall, its middle, where feet come in on the ground floor. */
    public int[] door()
    {
        return new int[] { x - 2, floor(), -(south + TOWER_LENGTH - 1) };
    }

    /** Whether a column lies in the tower's footprint or the apron levelled round it. */
    public boolean inTowerGround(int bx, int bz)
    {
        int inland = -bz;
        return Math.abs(bx - x) <= TOWER_HALF + APRON && inland >= south - APRON && inland <= south + TOWER_LENGTH - 1 + APRON;
    }

    /** Whether a column lies in the tower's footprint. */
    public boolean inTower(int bx, int bz)
    {
        int inland = -bz;
        return Math.abs(bx - x) <= TOWER_HALF && inland >= south && inland <= south + TOWER_LENGTH - 1;
    }

    /** What the tower, the chain and the world put at a block, or {@link ShoresBuild#EMPTY}. */
    public ShoresBuild at(int bx, int by, int bz)
    {
        if (chain.at(bx, by, bz) != null)
            return ShoresBuild.CHAIN;
        if (inTower(bx, bz))
            return tower(bx - x, -bz - south, by);
        if (world != null && world.code(bx, by, bz) != 0)
            return ShoresBuild.MOORED;
        return ShoresBuild.EMPTY;
    }

    /** The heights a column holds the mooring's blocks in, low and high inclusive, or null for none. */
    public int @Nullable [] span(int bx, int bz)
    {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        if (inTower(bx, bz))
        {
            low = base;
            high = deck() + ROOF;
        }
        var chainSpan = chain.span(bx, bz);
        if (chainSpan != null)
        {
            low = Math.min(low, chainSpan[0]);
            high = Math.max(high, chainSpan[1]);
        }
        var worldSpan = world == null ? null : world.span(bx, bz);
        if (worldSpan != null)
        {
            low = Math.min(low, worldSpan[0]);
            high = Math.max(high, worldSpan[1]);
        }
        return low > high ? null : new int[] { low, high };
    }

    /** The tower's blocks, across from the chain's middle and inland from its seaward wall. */
    private ShoresBuild tower(int across, int in, int y)
    {
        int floor = floor();
        int deck = deck();
        boolean wall = Math.abs(across) == TOWER_HALF || in == 0 || in == TOWER_LENGTH - 1;
        if (y == base)
            return wall ? ShoresBuild.ASHLAR : ShoresBuild.FLAGSTONE;
        if (y < base)
            return ShoresBuild.EMPTY;
        if (y < deck)
        {
            if (wall)
                return wallAt(across, in, y, floor);
            return inside(across, in, y, floor, deck);
        }
        // The top: a parapet round it but where the chain runs out, rails round the stairwell, the bollard the chain is made fast to, and a roof on posts
        if (y == deck + ROOF)
            return ShoresBuild.FLAGSTONE;
        boolean corner = Math.abs(across) == TOWER_HALF && (in == 0 || in == TOWER_LENGTH - 1);
        if (corner)
            return ShoresBuild.ASHLAR;
        if (y == deck)
        {
            if (wall && !(in == 0 && Math.abs(across) <= MooringChain.HALF_WIDTH))
                return ShoresBuild.ASHLAR;
            if (across < 0 && in == STAIRWELL_NORTH + 1)
                return ShoresBuild.ASHLAR;
            if (across == 0 && in >= STAIRWELL_SOUTH && in <= STAIRWELL_NORTH)
                return ShoresBuild.ASHLAR;
        }
        if (across == 0 && in == BOLLARD && y <= deck + 1)
            return ShoresBuild.ASHLAR;
        return ShoresBuild.AIR;
    }

    private ShoresBuild wallAt(int across, int in, int y, int floor)
    {
        // The door into the ground floor, under the stair's first flight
        if (in == TOWER_LENGTH - 1 && (across == -2 || across == -1) && y <= floor + 2)
            return ShoresBuild.AIR;
        // Slits to look out of, to the sea from the top flight and along the strand from the middle one
        if (in == 0 && Math.abs(across) == 2 && (y == floor + 11 || y == floor + 12))
            return ShoresBuild.AIR;
        if (Math.abs(across) == TOWER_HALF && in == 5 && (y == floor + 7 || y == floor + 8))
            return ShoresBuild.AIR;
        return ShoresBuild.ASHLAR;
    }

    /**
     * Inside: three flights climbing south, north, then south again, the first and last up the west lane and the second up the east one, a spine wall
     * between them, landings across the width at each end, and the top's floor open over the last flight.
     */
    private ShoresBuild inside(int across, int in, int y, int floor, int deck)
    {
        boolean west = across < 0;
        boolean south = in <= 2;
        boolean north = in >= TOWER_LENGTH - 3;
        if (y == deck - 1)
        {
            if (west && in >= STAIRWELL_SOUTH && in <= STAIRWELL_NORTH)
                return ShoresBuild.AIR;
            if (west && in == STAIRWELL_SOUTH - 1)
                return ShoresBuild.STAIR_SOUTH;
            return ShoresBuild.FLAGSTONE;
        }
        if (south)
        {
            if (y == floor + FLIGHT - 1)
                return ShoresBuild.FLAGSTONE;
            return y < floor + FLIGHT - 1 ? ShoresBuild.FILL : ShoresBuild.AIR;
        }
        if (north)
            return y == floor + 2 * FLIGHT - 1 ? ShoresBuild.FLAGSTONE : ShoresBuild.AIR;
        if (across == 0)
            return ShoresBuild.ASHLAR;
        // The flights, a step for each block of rise
        int fromSouth = in - 3;
        if (west)
        {
            int first = floor + (4 - fromSouth);
            int last = floor + 2 * FLIGHT + (4 - fromSouth);
            if (y == first || y == last)
                return ShoresBuild.STAIR_SOUTH;
            return y < first ? ShoresBuild.FILL : ShoresBuild.AIR;
        }
        int second = floor + FLIGHT + fromSouth;
        if (y == second)
            return ShoresBuild.STAIR;
        return y < second ? ShoresBuild.FILL : ShoresBuild.AIR;
    }

    // ---- Laying one out ----

    /**
     * Lays a mooring at a column along the strand, or returns null where its tower or chain can't stand.
     *
     * @param kind what world it holds, or null for a snapped chain holding none
     */
    static @Nullable ShoresMooring lay(ShoresPlan plan, int x, int south, ShoresWreck.@Nullable Kind kind, SplittableRandom random)
    {
        long seed = plan.seed();
        int base = towerBase(plan, x, south);
        if (base == NONE)
            return null;
        int deck = base + 1 + RISE;
        float surf = Float.POSITIVE_INFINITY;
        for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH; across++)
            surf = Math.min(surf, ShoresTerrain.shoreline(x + across, seed));
        // Past the southmost land under any of the chain's columns the sea starts
        int seaZ = (int) Math.floor(-surf) + 1;
        int z0 = -(south + LAID - 1);

        if (kind == null)
            return snapped(plan, x, south, base, seaZ);

        int out = random.nextInt(OUT_LEAST, OUT_MOST + 1);
        int ground = ShoresTerrain.STRAND_TOP + random.nextInt(GROUND_LOW, GROUND_HIGH + 1);
        int last = lastJoint(z0, seaZ + out - 1);
        int worldNorth = last + 1;
        var chain = sag(plan, x, z0, last, deck, ground + 1, random);
        if (chain == null)
            return null;
        var draft = WreckDrafts.moored(kind, seed, random);
        if (draft == null)
            return null;
        var world = moor(draft, x, worldNorth, ground, random, seed ^ random.nextLong());
        if (world == null)
            return null;
        return new ShoresMooring(x, south, base, chain, world, stand(world, random));
    }

    /** The first cell at or past a z where a link ends, so the chain ends on a whole link. */
    /**
     * A tower whose chain snapped: it runs slack off the top over the land to where the sea starts under it, then falls away into the void, or null where
     * it would touch the land.
     *
     * @param seaZ the first z seaward of the tower with no land under any of the chain's columns
     */
    static @Nullable ShoresMooring snapped(ShoresPlan plan, int x, int south, int base, int seaZ)
    {
        int deck = base + 1 + RISE;
        int z0 = -(south + LAID - 1);
        int last = lastJoint(z0, seaZ + SNAPPED_OUT);
        var halves = new int[last - z0 + 1];
        double feet = deck;
        for (int cell = 0; cell < halves.length; cell++)
        {
            int z = z0 + cell;
            if (cell >= LAID)
                feet -= z < seaZ ? SNAPPED_SLACK : SNAPPED_FALL;
            halves[cell] = (int) Math.round(feet * 2);
        }
        var chain = new MooringChain(x, z0, halves, LAID);
        if (!clears(plan, chain))
            return null;
        return new ShoresMooring(x, south, base, chain, null, List.of());
    }

    private static int lastJoint(int z0, int atLeast)
    {
        int cells = atLeast - z0;
        int over = Math.floorMod(cells, MooringChain.LINK - 1);
        return atLeast + (over == 0 ? 0 : MooringChain.LINK - 1 - over);
    }

    /** The level the tower's ground is laid at, the highest land under it, or {@link ShoresTerrain#NONE} where the land is missing or too rough. */
    static int towerBase(ShoresPlan plan, int x, int south)
    {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int in = south - APRON; in <= south + TOWER_LENGTH - 1 + APRON; in++)
        {
            for (int bx = x - TOWER_HALF - APRON; bx <= x + TOWER_HALF + APRON; bx++)
            {
                int top = ShoresTerrain.top(plan, bx, -in);
                if (top == NONE)
                    return NONE;
                low = Math.min(low, top);
                high = Math.max(high, top);
            }
        }
        return high - low > TOWER_RELIEF ? NONE : high;
    }

    /**
     * Hangs the chain from the tower's top to the world's ground in a sag as deep as the steepest walk and the land and tide under it allow, or null where
     * even a taut chain would touch them.
     */
    private static @Nullable MooringChain sag(ShoresPlan plan, int x, int z0, int last, int deck, int ground, SplittableRandom random)
    {
        int cells = last - z0 + 1;
        int span = cells - 1 - LAID;
        double rise = ground - deck;
        double most = (STEEPEST * span - Math.abs(rise)) / 4;
        if (most < 0)
            return null;
        double sag = most * (0.65 + 0.35 * random.nextDouble());
        for (int attempt = 0; attempt <= SAG_TRIES; attempt++)
        {
            var halves = new int[cells];
            for (int cell = 0; cell < cells; cell++)
            {
                if (cell < LAID)
                {
                    halves[cell] = deck * 2;
                    continue;
                }
                double t = (cell - LAID + 1) / (double) (span + 1);
                double feet = deck + rise * t - 4 * sag * t * (1 - t);
                halves[cell] = (int) Math.round(feet * 2);
            }
            halves[cells - 1] = ground * 2;
            var chain = new MooringChain(x, z0, halves, LAID);
            if (walkable(chain) && clears(plan, chain))
                return chain;
            sag *= (double) (SAG_TRIES - attempt - 1) / (SAG_TRIES - attempt);
        }
        return null;
    }

    /** Whether no step along the chain is more than half a block. */
    static boolean walkable(MooringChain chain)
    {
        for (int cell = 1; cell < chain.cells(); cell++)
        {
            if (Math.abs(chain.halves(cell) - chain.halves(cell - 1)) > 1)
                return false;
        }
        return true;
    }

    /** Whether the chain off the tower keeps clear of the land under it, the wrecks it passes over and the tide's surface over the tide zone. */
    private static boolean clears(ShoresPlan plan, MooringChain chain)
    {
        var wrecks = plan.wrecks(ShoresTerrain.dominionNear(chain.x()));
        for (int cell = LAID; cell < chain.cells(); cell++)
        {
            int z = chain.firstZ() + cell;
            int bottom = chain.bottom(cell);
            for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH; across++)
            {
                int land = ShoresTerrain.top(plan, chain.x() + across, z);
                if (land == NONE)
                    continue;
                var wreck = wrecks.builtSpan(chain.x() + across, z);
                if (wreck != null)
                    land = Math.max(land, wreck[1]);
                int keep = Math.max(land, (int) Math.ceil(ShoresTide.SURFACE)) + LAND_CLEAR;
                if (bottom < keep)
                    return false;
            }
        }
        return true;
    }

    /** Lays a moored world with its north edge at a z, centred on the chain, on its own ground at a height; null where it can't be walked to its chests. */
    private static @Nullable ShoresWreck moor(WreckDrafts.Draft draft, int x, int north, int ground, SplittableRandom random, long seed)
    {
        boolean land = draft.kind() == ShoresWreck.Kind.OVERWORLD;
        int apron = land ? 0 : APRON_WIDE;
        int width = draft.width();
        int depth = draft.depth();
        int footWest = x - width / 2;
        int footNorth = north + apron;
        int ring = apron + 1;
        int minX = footWest - ring;
        int minZ = north;
        int sizeX = width + 2 * ring;
        int sizeZ = depth + apron + ring;
        int halfSmall = Math.min(width, depth) / 2;
        int deepest = Math.clamp(Math.round(UNDER_EDGE + halfSmall * UNDER_PER), UNDER_LEAST, UNDER_MOST);
        int minY = ground - deepest - (int) UNDER_RAGGED - LOOSE_DROP - 2;
        int sizeY = ground + ABOVE - minY + 1;

        var lands = new int[sizeX * sizeZ];
        for (int dz = 0; dz < sizeZ; dz++)
        {
            for (int dx = 0; dx < sizeX; dx++)
            {
                int bx = minX + dx;
                int bz = minZ + dz;
                lands[dz * sizeX + dx] = land || onApron(bx, bz, footWest, footNorth, width, depth, apron, seed) ? ground : NONE;
            }
        }
        var world = new ShoresWreck(draft.kind(), draft.theme(), false, true, minX, minY, minZ, sizeX, sizeY, sizeZ, ring, lands);
        draft.lay(world, footWest, footNorth, random, seed);
        int groundCode = draft.ground();
        for (int dz = 0; dz < sizeZ; dz++)
        {
            for (int dx = 0; dx < sizeX; dx++)
            {
                int bx = minX + dx;
                int bz = minZ + dz;
                if (!land && world.land(bx, bz) != NONE && world.code(bx, ground, bz) == 0)
                    world.set(bx, ground, bz, groundCode);
            }
        }
        // Where the chain comes onto it there is ground, whatever the edge of what it brought did
        for (int bz = north; bz < north + apron + DOOR_HIGH; bz++)
        {
            for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH; across++)
            {
                if (world.code(x + across, ground, bz) == 0)
                    world.set(x + across, ground, bz, groundCode);
            }
        }
        if (!land)
            doorway(world, x, footNorth, ground, groundCode);
        underside(world, draft, footWest, footNorth, width, depth, ground, deepest, seed);
        loose(world, draft, footWest, footNorth, ground, random, seed);
        world.forgetLand();
        world.setEntry(x, ground + 1, north);
        world.placeChests(random, CHESTS, false);
        if (world.chests().size() < CHESTS)
            return null;
        world.seal();
        return world;
    }

    /** Whether a column lies on the ground round a hall or corner: all of it near the walls, raggedly further out. */
    private static boolean onApron(int bx, int bz, int footWest, int footNorth, int width, int depth, int apron, long seed)
    {
        int out = Math.max(Math.max(footWest - bx, bx - (footWest + width - 1)), Math.max(footNorth - bz, bz - (footNorth + depth - 1)));
        if (out <= APRON_SURE)
            return true;
        if (out > apron)
            return false;
        return ShoresNoise.smooth(bx / 4F, bz / 4F, seed + 97) > (out - APRON_SURE) / (float) (apron - APRON_SURE + 1);
    }

    /**
     * Cuts a doorway three wide through what stands between the chain's landing and the inside of a hall or corner, its floor made good, until the way is
     * open two blocks running.
     */
    private static void doorway(ShoresWreck world, int x, int footNorth, int ground, int groundCode)
    {
        int open = 0;
        for (int bz = footNorth; bz < footNorth + DOOR_REACH && open < 2; bz++)
        {
            boolean wasOpen = true;
            for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH; across++)
            {
                int bx = x + across;
                for (int y = ground + 1; y <= ground + DOOR_HIGH; y++)
                {
                    if (world.code(bx, y, bz) != 0 && !world.isStair(world.code(bx, y, bz)))
                    {
                        world.set(bx, y, bz, 0);
                        wasOpen = false;
                    }
                }
                if (world.code(bx, ground, bz) == 0)
                    world.set(bx, ground, bz, groundCode);
            }
            open = wasOpen ? open + 1 : 0;
        }
    }

    /** Hangs the world's underside under its ground, deepest under its middle and ragged, of its own world's layers. */
    private static void underside(ShoresWreck world, WreckDrafts.Draft draft, int footWest, int footNorth, int width, int depth, int ground, int deepest,
                                  long seed)
    {
        float middleX = footWest + (width - 1) / 2F;
        float middleZ = footNorth + (depth - 1) / 2F;
        float reachX = width / 2F + APRON_WIDE;
        float reachZ = depth / 2F + APRON_WIDE;
        for (int bz = world.minZ(); bz <= world.maxZ(); bz++)
        {
            for (int bx = world.minX(); bx <= world.maxX(); bx++)
            {
                if (world.code(bx, ground, bz) == 0)
                    continue;
                float edge = draft.kind() == ShoresWreck.Kind.OVERWORLD
                             ? (float) Math.hypot((bx - middleX) / reachX, (bz - middleZ) / reachZ)
                             : Math.max(Math.abs(bx - middleX) / reachX, Math.abs(bz - middleZ) / reachZ);
                float inward = Math.clamp(1 - edge, 0, 1);
                float ragged = (ShoresNoise.smooth(bx / 5F, bz / 5F, seed + 101) - 0.5F) * 2 * UNDER_RAGGED;
                int hang = Math.max(1, Math.round(UNDER_EDGE + (deepest - UNDER_EDGE) * (float) Math.pow(inward, 0.8) + ragged * inward));
                for (int under = 1; under <= hang && ground - under > world.minY(); under++)
                {
                    int y = ground - under;
                    if (world.code(bx, y, bz) != 0)
                        continue;
                    int stratum = draft.stratum(bx, y, bz, under, footWest, footNorth, seed);
                    if (stratum != 0)
                        world.set(bx, y, bz, stratum);
                }
            }
        }
    }

    /** A few blocks of its layers torn loose with it, drifting just under its underside. */
    private static void loose(ShoresWreck world, WreckDrafts.Draft draft, int footWest, int footNorth, int ground, SplittableRandom random, long seed)
    {
        int count = random.nextInt(LOOSE_LEAST, LOOSE_MOST + 1);
        int placed = 0;
        for (int attempt = 0; attempt < count * 10 && placed < count; attempt++)
        {
            int bx = random.nextInt(world.minX() + 1, world.maxX());
            int bz = random.nextInt(world.minZ() + 1, world.maxZ());
            int lowest = Integer.MAX_VALUE;
            for (int y = ground; y > world.minY(); y--)
            {
                if (world.code(bx, y, bz) != 0)
                    lowest = y;
            }
            if (lowest == Integer.MAX_VALUE)
                continue;
            int y = lowest - 2 - random.nextInt(LOOSE_DROP);
            if (y <= world.minY())
                continue;
            int stratum = draft.stratum(bx, y, bz, ground - y, footWest, footNorth, seed);
            if (stratum == 0)
                continue;
            world.set(bx, y, bz, stratum);
            placed++;
        }
    }

    /** Stands the world's creatures where they can be walked to, away from its landing and from each other. */
    private static List<Stand> stand(ShoresWreck world, SplittableRandom random)
    {
        var reach = world.reach();
        int[] entry = world.entry();
        var spots = new ArrayList<int[]>();
        for (int y = world.minY() + 1; y < world.maxY() - 2; y++)
        {
            for (int bz = world.minZ(); bz <= world.maxZ(); bz++)
            {
                for (int bx = world.minX(); bx <= world.maxX(); bx++)
                {
                    if (!world.reached(reach, bx, y, bz) || world.solidAt(bx, y + 2, bz))
                        continue;
                    if (Math.abs(bx - entry[0]) + Math.abs(bz - entry[2]) < ENTRY_CLEAR)
                        continue;
                    spots.add(new int[] { bx, y, bz });
                }
            }
        }
        Collections.shuffle(spots, new java.util.Random(random.nextLong()));
        var stands = new ArrayList<Stand>();
        var kind = world.kind();
        int hostiles = random.nextInt(HOSTILE_LEAST, HOSTILE_MOST + 1);
        int beasts = kind == ShoresWreck.Kind.OVERWORLD ? random.nextInt(BEASTS_LEAST, BEASTS_MOST + 1) : 0;
        var dungeon = kind == ShoresWreck.Kind.DUNGEON ? DungeonMobTable.roster(DungeonTheme.values()[world.theme()], DIFFICULTY).stream()
                .filter(mob -> mob.weight > 0 && mob.halfWidth == 0 && mob.height <= TALLEST && !mob.flies && mob != DungeonMob.BARNACLE).toList() : List.<DungeonMob>of();
        var roster = kind == ShoresWreck.Kind.DAEDALUS ? DaedalusRoster.of(DaedalusTheme.values()[world.theme()]) : null;
        int family = 0;
        for (var spot : spots)
        {
            if (hostiles == 0 && beasts == 0)
                break;
            boolean crowded = false;
            for (var other : stands)
                crowded |= Math.max(Math.abs(other.x() - spot[0]), Math.abs(other.z() - spot[2])) < APART;
            if (crowded)
                continue;
            int mob;
            if (kind == ShoresWreck.Kind.DUNGEON)
            {
                if (dungeon.isEmpty())
                    break;
                mob = pickDungeon(dungeon, random).ordinal();
                hostiles--;
            }
            else if (kind == ShoresWreck.Kind.DAEDALUS)
            {
                var picked = roster.pick(random, stands.isEmpty() ? 0 : family / (double) stands.size(),
                        candidate -> candidate.placing == DaedalusMob.Placing.FLOOR && candidate.halfWidth == 0 && candidate.height <= TALLEST);
                if (picked == null)
                    break;
                if (roster.isFamily(picked))
                    family++;
                mob = picked.ordinal();
                hostiles--;
            }
            else
            {
                boolean hostile = hostiles > 0 && (beasts == 0 || random.nextBoolean());
                mob = pickBeast(hostile, roomy(world, spot), random).ordinal();
                if (hostile)
                    hostiles--;
                else
                    beasts--;
            }
            stands.add(new Stand(kind, mob, spot[0], spot[1], spot[2], random.nextInt(4) * 90F));
        }
        return Collections.unmodifiableList(stands);
    }

    private static DungeonMob pickDungeon(List<DungeonMob> roster, SplittableRandom random)
    {
        int roll = random.nextInt(roster.stream().mapToInt(mob -> mob.weight).sum());
        for (var mob : roster)
        {
            roll -= mob.weight;
            if (roll < 0)
                return mob;
        }
        return roster.getFirst();
    }

    /** Whether nothing solid stands round a spot at its height, so a creature wider than a block standing in its middle is clear of every wall. */
    private static boolean roomy(ShoresWreck world, int[] spot)
    {
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (world.solidAt(spot[0] + dx, spot[1], spot[2] + dz))
                    return false;
            }
        }
        return true;
    }

    private static Beast pickBeast(boolean hostile, boolean roomy, SplittableRandom random)
    {
        var beasts = java.util.Arrays.stream(Beast.values()).filter(beast -> beast.hostile == hostile && (roomy || !beast.wide)).toList();
        int roll = random.nextInt(beasts.stream().mapToInt(beast -> beast.weight).sum());
        for (var beast : beasts)
        {
            roll -= beast.weight;
            if (roll < 0)
                return beast;
        }
        return beasts.getFirst();
    }
}
