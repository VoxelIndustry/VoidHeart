package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusAllicium;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresBuild.*;
import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * One of the Unraised's tombs, cut into the escarpment: a flat pale ashlar front facing the sea, a tall lancet door between two blind lancets and a rune band
 * over it, a narrow ledge before it, a vestibule behind and one to three burial chambers, each with a sarcophagus lying head first in a lancet niche. The
 * rock it is cut from stands out of the cliff as a spur flush with its front, so it shows from the strand. A stair climbs to its ledge from the foot of the
 * cliff, or for a tomb high in the cliff comes down to it from the crown, cut along its side. One cluster of allicium hangs from a far corner of one
 * chamber's ceiling. Coordinates across it are u along the coast from its door, v
 * inland of its front and h up from where feet stand in it. Pure.
 */
public final class ShoresTomb
{
    /** Which way its stair reaches it. */
    public enum Approach
    {
        /** Up from the foot of the cliff, straight to its door. */
        FOOT,
        /** Down from the crown over it, along one side. */
        CROWN
    }

    /** Where a chamber opens off the vestibule, and which way its sarcophagus lies. */
    public enum Slot
    {
        BACK(-3, 3, 10, 16, 0, -1),
        WEST(-11, -5, 4, 10, -1, 0),
        EAST(5, 11, 4, 10, 1, 0);

        final int u0, u1, v0, v1;
        /** Which way, in x and z, the sarcophagus's head lies from its foot: into the niche in the chamber's far wall. */
        public final int headX, headZ;

        Slot(int u0, int u1, int v0, int v1, int headX, int headZ)
        {
            this.u0 = u0;
            this.u1 = u1;
            this.v0 = v0;
            this.v1 = v1;
            this.headX = headX;
            this.headZ = headZ;
        }
    }

    /**
     * A burial chamber: its inner box, low and high corners inclusive, in x, y and z, its sarcophagus's head and foot, and the seed of the rune its husk
     * carries.
     */
    public record Chamber(Slot slot, int[] low, int[] high, int[] head, int[] foot, long runeSeed)
    {
        public boolean holds(double x, double y, double z)
        {
            return x >= low[0] && x < high[0] + 1 && y >= low[1] && y < high[1] + 1 && z >= low[2] && z < high[2] + 1;
        }
    }

    /** One column of a stair or its landing: across u0 to u1 at one depth, its top block at y. */
    public record Tread(int u0, int u1, int inland, int y, boolean landing)
    {
    }

    // The front
    static final int        FACADE_HALF  = 4;
    static final int        FACADE_DEPTH = 2;
    public static final int LEDGE        = 3;
    static final int        LEDGE_HALF   = FACADE_HALF + 1;
    static final int        HEIGHT_LEAST = 10;
    static final int        HEIGHT_MOST  = 13;
    /** Where the door's sides spring into its point, and where the rune band runs over it. */
    static final int        DOOR_SPRING  = 5;
    static final int        RUNE_BAND    = DOOR_SPRING + 2;
    static final int        BLIND_U      = 3;
    /** The front's top steps in to a point over the door, this many courses. */
    static final int        CREST        = 3;
    /** The least height a front needs for a small lancet over its rune band. */
    static final int        UPPER_LANCET = 13;
    static final int        BLEED_ONE_IN = 2;

    // Inside
    /** The ceiling's course: rooms are open from the floor to under it. */
    static final int ROOM_TOP     = 5;
    /** Where an inner doorway's and a niche's sides spring into their point. */
    static final int INNER_SPRING = 3;
    static final int VESTIBULE_U  = 3, VESTIBULE_V0 = FACADE_DEPTH, VESTIBULE_V1 = 8;

    // The rock round it
    /** Rock over a room's ceiling, at the least. */
    static final int ROOF      = 2;
    /** How far back the rock stands as high as the front's top. */
    static final int BACKING   = 4;
    /** How fast the spur falls away round the rooms, and how far. */
    static final int SPUR_FALL = 2;
    static final int SPUR_BLEND = 4;

    // The stairs
    static final int        CLIMB_LEAST     = 7;
    static final int        CLIMB_MOST      = 12;
    static final int        FOOT_STAIR_HALF = 1;
    public static final int CROWN_STAIR_U0  = 13;
    public static final int CROWN_STAIR_U1  = 15;
    static final int        MOST_STEPS      = 30;

    // The grid
    static final int U_HALF = CROWN_STAIR_U1 + 1;
    static final int V0     = -LEDGE;
    static final int V1     = 18;
    static final int H0     = -2;
    static final int H1     = HEIGHT_MOST + CREST - 1;

    // Reading the cliff
    private static final int SCAN_FROM   = ShoresTerrain.ESCARP_FOOT - 40;
    private static final int SCAN_TO     = ShoresTerrain.ESCARP_TOP + 40;
    private static final int STEEP_RUN   = 6;
    private static final int STEEP_CLIMB = 6;
    private static final int FLAT_CLIMB  = 2;

    private static final long ALLICIUM_SALT = 0xA111_70B5L;

    private final int x;
    private final int front;
    private final int feet;
    private final int height;
    private final Approach approach;
    /** Which side of its door a crown stair runs down, 1 for east. */
    private final int stairSide;
    private final List<Chamber> chambers = new ArrayList<>();
    private final List<Tread> treads = new ArrayList<>();
    private final List<DaedalusAllicium.Bundle> allicium = new ArrayList<>();
    private final byte[] grid = new byte[(2 * U_HALF + 1) * (V1 - V0 + 1) * (H1 - H0 + 1)];
    private final long seed;
    /** The span inland the stairs reach, and across. */
    private int stairNear = Integer.MAX_VALUE, stairFar = Integer.MIN_VALUE;

    private ShoresTomb(int x, int front, int feet, int height, Approach approach, int stairSide, long seed)
    {
        this.x = x;
        this.front = front;
        this.feet = feet;
        this.height = height;
        this.approach = approach;
        this.stairSide = stairSide;
        this.seed = seed;
    }

    /**
     * Lays a tomb into the cliff at a place along the coast, or returns null where the cliff won't take one.
     */
    static @Nullable ShoresTomb lay(ShoresPlan plan, int x, Approach approach, long seed)
    {
        var random = new SplittableRandom(seed);
        int height = random.nextInt(HEIGHT_LEAST, HEIGHT_MOST + 1);
        int foot = NONE;
        int crown = NONE;
        for (int inland = SCAN_FROM; inland < SCAN_TO - STEEP_RUN; inland++)
        {
            int climb = land(plan, x, inland + STEEP_RUN) - land(plan, x, inland);
            if (foot == NONE && climb >= STEEP_CLIMB)
                foot = inland;
            else if (foot != NONE && inland > foot + STEEP_RUN && climb <= FLAT_CLIMB)
            {
                crown = inland;
                break;
            }
        }
        if (foot == NONE || crown == NONE)
            return null;
        int crownTop = NONE;
        for (int inland = crown; inland < crown + 12; inland++)
            crownTop = Math.max(crownTop, land(plan, x, inland));
        int footTop = land(plan, x, foot);

        int feet = approach == Approach.FOOT ? footTop + 1 + random.nextInt(CLIMB_LEAST, CLIMB_MOST + 1) : crownTop - height + 1;
        // A tomb low in the cliff still lies under the crown, with room for its rock over it
        if (feet + ROOM_TOP + ROOF + 2 > crownTop || feet <= footTop + 2)
            return null;
        int ledge = NONE;
        for (int inland = foot; inland < crown + 12; inland++)
        {
            if (land(plan, x, inland) >= feet - 1)
            {
                ledge = inland;
                break;
            }
        }
        if (ledge == NONE)
            return null;
        int stairSide = random.nextBoolean() ? 1 : -1;
        var tomb = new ShoresTomb(x, ledge + LEDGE, feet, height, approach, stairSide, seed);
        if (!tomb.solidUnder(plan))
            return null;
        tomb.pickChambers(random);
        tomb.paint();
        boolean stair = approach == Approach.FOOT ? tomb.layFootStair(plan) : tomb.layCrownStair(plan);
        return stair ? tomb : null;
    }

    private static int land(ShoresPlan plan, int x, int inland)
    {
        return ShoresTerrain.top(plan, x, -inland);
    }

    /** Whether the land runs on under every column it builds on. */
    private boolean solidUnder(ShoresPlan plan)
    {
        for (int v = V0; v <= V1 + SPUR_BLEND; v++)
        {
            for (int u = -U_HALF; u <= U_HALF; u++)
            {
                if (land(plan, x + u, front + v) == NONE)
                    return false;
            }
        }
        return true;
    }

    private void pickChambers(SplittableRandom random)
    {
        int roll = random.nextInt(10);
        int count = roll < 3 ? 1 : roll < 7 ? 2 : 3;
        var slots = new ArrayList<Slot>();
        slots.add(Slot.BACK);
        if (count == 3)
        {
            slots.add(Slot.WEST);
            slots.add(Slot.EAST);
        }
        else if (count == 2)
            slots.add(random.nextBoolean() ? Slot.WEST : Slot.EAST);
        for (var slot : slots)
        {
            int[] headUV = niche(slot);
            int[] head = world(headUV[0], headUV[1], 0);
            int[] foot = world(headUV[0] - slot.headX, headUV[1] + slot.headZ, 0);
            chambers.add(new Chamber(slot, world(slot.u0, slot.v1, 0), world(slot.u1, slot.v0, ROOM_TOP - 1), head, foot, random.nextLong()));
        }
    }

    /** The u and v of a chamber's niche, in its far wall, where its sarcophagus's head lies. */
    private static int[] niche(Slot slot)
    {
        return switch (slot)
        {
            case BACK -> new int[] { 0, slot.v1 + 1 };
            case WEST -> new int[] { slot.u0 - 1, (slot.v0 + slot.v1) / 2 };
            case EAST -> new int[] { slot.u1 + 1, (slot.v0 + slot.v1) / 2 };
        };
    }

    /** A place in the tomb's u, v and h as x, y and z. */
    private int[] world(int u, int v, int h)
    {
        return new int[] { x + u, feet + h, -(front + v) };
    }

    // ---- Painting

    private int index(int u, int v, int h)
    {
        return (u + U_HALF) + (2 * U_HALF + 1) * ((v - V0) + (V1 - V0 + 1) * (h - H0));
    }

    private void set(int u, int v, int h, ShoresBuild build)
    {
        if (Math.abs(u) > U_HALF || v < V0 || v > V1 || h < H0 || h > H1)
            return;
        grid[index(u, v, h)] = (byte) build.ordinal();
    }

    private ShoresBuild get(int u, int v, int h)
    {
        if (Math.abs(u) > U_HALF || v < V0 || v > V1 || h < H0 || h > H1)
            return EMPTY;
        return ShoresBuild.of(grid[index(u, v, h)]);
    }

    private void box(int u0, int u1, int v0, int v1, int h0, int h1, ShoresBuild build)
    {
        for (int h = h0; h <= h1; h++)
            for (int v = v0; v <= v1; v++)
                for (int u = u0; u <= u1; u++)
                    set(u, v, h, build);
    }

    private void paint()
    {
        // Every room's walls first, then their insides, so a wall two rooms share is opened only by a doorway
        box(-VESTIBULE_U - 1, VESTIBULE_U + 1, VESTIBULE_V0 - 1, VESTIBULE_V1 + 1, -1, ROOM_TOP, ASHLAR);
        for (var chamber : chambers)
            box(chamber.slot.u0 - 1, chamber.slot.u1 + 1, chamber.slot.v0 - 1, chamber.slot.v1 + 1, -1, ROOM_TOP, ASHLAR);
        box(-VESTIBULE_U, VESTIBULE_U, VESTIBULE_V0, VESTIBULE_V1, 0, ROOM_TOP - 1, AIR);
        box(-VESTIBULE_U, VESTIBULE_U, VESTIBULE_V0, VESTIBULE_V1, -1, -1, FLAGSTONE);
        for (var chamber : chambers)
        {
            var slot = chamber.slot;
            box(slot.u0, slot.u1, slot.v0, slot.v1, 0, ROOM_TOP - 1, AIR);
            box(slot.u0, slot.u1, slot.v0, slot.v1, -1, -1, FLAGSTONE);
            paintChamber(slot);
        }
        // Blind lancets down the vestibule's walls where no chamber opens
        for (int sign = -1; sign <= 1; sign += 2)
        {
            boolean opens = false;
            for (var chamber : chambers)
                opens |= chamber.slot == (sign < 0 ? Slot.WEST : Slot.EAST);
            for (int v = VESTIBULE_V0 + 1; v <= VESTIBULE_V1; v += 2)
            {
                if (!opens || v < Slot.WEST.v0 + 1)
                    lancet(sign * (VESTIBULE_U + 1), v, 0, INNER_SPRING);
            }
        }
        growAllicium();
        paintFront();
        // The ledge before the door, and for a crown stair on along the cliff to its foot
        int far = approach == Approach.CROWN ? CROWN_STAIR_U1 : LEDGE_HALF;
        int west = approach == Approach.CROWN && stairSide < 0 ? -far : -LEDGE_HALF;
        int east = approach == Approach.CROWN && stairSide > 0 ? far : LEDGE_HALF;
        box(west, east, -LEDGE, -1, -1, -1, FLAGSTONE);
    }

    /**
     * A medium or large bundle with one to three small or medium ones round it, hung from the ceiling where two walls away from the door meet: over the
     * head of whoever walks under, and clear of the sarcophagus.
     */
    private void growAllicium()
    {
        var random = new SplittableRandom(seed ^ ALLICIUM_SALT);
        var slot = chambers.get(random.nextInt(chambers.size())).slot;
        boolean second = random.nextBoolean();
        int u = switch (slot)
        {
            case BACK -> second ? slot.u1 : slot.u0;
            case WEST -> slot.u0;
            case EAST -> slot.u1;
        };
        int v = slot == Slot.BACK || second ? slot.v1 : slot.v0;
        // Back into the room from that corner
        int alongU = u == slot.u0 ? 1 : -1;
        int alongV = v == slot.v0 ? 1 : -1;
        hang(u, v, random.nextInt(5) < 2 ? BundleSize.LARGE : BundleSize.MEDIUM);
        int[][] beside = { { alongU, 0 }, { 0, alongV }, { alongU, alongV } };
        int satellites = random.nextInt(1, beside.length + 1);
        for (int index = 0; index < satellites; index++)
            hang(u + beside[index][0], v + beside[index][1], random.nextInt(3) == 0 ? BundleSize.MEDIUM : BundleSize.SMALL);
    }

    private void hang(int u, int v, BundleSize size)
    {
        set(u, v, ROOM_TOP - 1, ALLICIUM);
        int[] at = world(u, v, ROOM_TOP - 1);
        allicium.add(new DaedalusAllicium.Bundle(at[0], at[1], at[2], DaedalusAllicium.DOWN, size));
    }

    private void paintChamber(Slot slot)
    {
        int[] niche = niche(slot);
        // The doorway in from the vestibule and the niche in the far wall, both lancets three wide
        switch (slot)
        {
            case BACK ->
            {
                pointed(0, slot.v0 - 1, true);
                pointed(niche[0], niche[1], true);
                box(-1, 1, niche[1], niche[1], ROOM_TOP - 1, ROOM_TOP - 1, RUNE);
                for (int v = slot.v0 + 2; v < slot.v1; v += 2)
                {
                    lancet(slot.u0 - 1, v, 0, INNER_SPRING);
                    lancet(slot.u1 + 1, v, 0, INNER_SPRING);
                }
            }
            case WEST, EAST ->
            {
                int middle = (slot.v0 + slot.v1) / 2;
                pointed(slot == Slot.WEST ? -VESTIBULE_U - 1 : VESTIBULE_U + 1, middle, false);
                pointed(niche[0], niche[1], false);
                box(niche[0], niche[0], niche[1] - 1, niche[1] + 1, ROOM_TOP - 1, ROOM_TOP - 1, RUNE);
                int across = (slot.u0 + slot.u1) / 2;
                for (int side = -2; side <= 2; side += 4)
                {
                    lancet(across + side, slot.v0 - 1, 0, INNER_SPRING);
                    lancet(across + side, slot.v1 + 1, 0, INNER_SPRING);
                }
            }
        }
        box(niche[0], niche[0], niche[1], niche[1], -1, -1, FLAGSTONE);
        set(niche[0], niche[1], 0, SARCOPHAGUS);
        set(niche[0] - slot.headX, niche[1] + slot.headZ, 0, SARCOPHAGUS);
    }

    /**
     * A pointed opening three wide through a wall, its sides springing into a point, along u at a depth or along v at a place across.
     */
    private void pointed(int u, int v, boolean acrossU)
    {
        for (int side = -1; side <= 1; side++)
        {
            for (int h = 0; h < INNER_SPRING + 1 - Math.abs(side); h++)
                set(acrossU ? u + side : u, acrossU ? v : v + side, h, AIR);
            set(acrossU ? u + side : u, acrossU ? v : v + side, -1, FLAGSTONE);
        }
    }

    /** A blind lancet laid into a wall: a niche's base, its shaft and its pointed head. */
    private void lancet(int u, int v, int h, int top)
    {
        if (get(u, v, h) != ASHLAR)
            return;
        set(u, v, h, NICHE_BASE);
        for (int up = h + 1; up < top; up++)
            set(u, v, up, NICHE_SHAFT);
        set(u, v, top, NICHE_ARCH);
    }

    private void paintFront()
    {
        box(-FACADE_HALF, FACADE_HALF, 0, FACADE_DEPTH - 1, -1, height - 1, ASHLAR);
        for (int step = 0; step < CREST; step++)
            box(-(CREST - 1 - step), CREST - 1 - step, 0, FACADE_DEPTH - 1, height + step, height + step, ASHLAR);
        // The door, a tall lancet three wide, through to the vestibule
        for (int u = -1; u <= 1; u++)
        {
            for (int v = 0; v < FACADE_DEPTH; v++)
            {
                for (int h = 0; h < DOOR_SPRING + 1 - Math.abs(u); h++)
                    set(u, v, h, AIR);
                set(u, v, -1, FLAGSTONE);
            }
        }
        for (int sign = -1; sign <= 1; sign += 2)
            lancet(sign * BLIND_U, 0, 0, DOOR_SPRING);
        box(-BLIND_U, BLIND_U, 0, 0, RUNE_BAND, RUNE_BAND, RUNE);
        if (height >= UPPER_LANCET)
            lancet(0, 0, RUNE_BAND + 2, RUNE_BAND + 4);
        // Black blood has run down from the band here and there, as far as the stone under it goes
        for (int u = -BLIND_U; u <= BLIND_U; u++)
        {
            if (Math.abs(u) <= 1)
                continue;
            float roll = ShoresNoise.hash(x + u, front, seed + 71);
            if (roll * BLEED_ONE_IN >= 1)
                continue;
            int reach = 1 + (int) (roll * BLEED_ONE_IN * 3);
            int lowest = RUNE_BAND - reach;
            for (int h = RUNE_BAND - 1; h >= lowest && get(u, 0, h) == ASHLAR; h--)
                set(u, 0, h, h == lowest || get(u, 0, h - 1) != ASHLAR ? BLED_END : BLED);
        }
    }

    // ---- The stairs

    /**
     * A stair three wide straight down from the ledge's edge toward the sea, standing on the rock it raises under it while the cliff falls away faster
     * than it, until it comes down to the land at the foot.
     */
    private boolean layFootStair(ShoresPlan plan)
    {
        int y = feet - 1;
        for (int step = 0; step <= MOST_STEPS; step++)
        {
            int inland = front - LEDGE - 1 - step;
            int low = Integer.MAX_VALUE;
            for (int u = -FOOT_STAIR_HALF; u <= FOOT_STAIR_HALF; u++)
                low = Math.min(low, land(plan, x + u, inland));
            if (low >= y)
            {
                addTread(new Tread(-FOOT_STAIR_HALF, FOOT_STAIR_HALF, inland, y, true));
                // The land on past the landing must meet it within a block
                for (int u = -FOOT_STAIR_HALF; u <= FOOT_STAIR_HALF; u++)
                {
                    int beyond = land(plan, x + u, inland - 1);
                    if (beyond == NONE || Math.abs(beyond - y) > 1)
                        return false;
                }
                return true;
            }
            addTread(new Tread(-FOOT_STAIR_HALF, FOOT_STAIR_HALF, inland, y, false));
            y--;
        }
        return false;
    }

    /**
     * A stair three wide cut up from the ledge's end along the tomb's side to the crown, climbing slower than the cliff, until it comes out on the land.
     */
    private boolean layCrownStair(ShoresPlan plan)
    {
        int u0 = stairSide > 0 ? CROWN_STAIR_U0 : -CROWN_STAIR_U1;
        int u1 = stairSide > 0 ? CROWN_STAIR_U1 : -CROWN_STAIR_U0;
        int y = feet;
        for (int step = 0; step <= MOST_STEPS; step++)
        {
            int inland = front + step;
            int high = Integer.MIN_VALUE;
            for (int u = u0; u <= u1; u++)
                high = Math.max(high, land(plan, x + u, inland));
            if (high >= y)
            {
                addTread(new Tread(u0, u1, inland, y, false));
                y++;
                continue;
            }
            // Out on the crown: a landing level with the last tread's top, and the land on past it within a block
            addTread(new Tread(u0, u1, inland, y - 1, true));
            for (int u = u0; u <= u1; u++)
            {
                int beyond = land(plan, x + u, inland + 1);
                if (beyond == NONE || Math.abs(beyond - (y - 1)) > 1)
                    return false;
            }
            return step > 0;
        }
        return false;
    }

    private void addTread(Tread tread)
    {
        treads.add(tread);
        stairNear = Math.min(stairNear, tread.inland);
        stairFar = Math.max(stairFar, tread.inland);
    }

    private @Nullable Tread treadAt(int u, int inland)
    {
        if (inland < stairNear || inland > stairFar)
            return null;
        for (var tread : treads)
        {
            if (tread.inland == inland && u >= tread.u0 && u <= tread.u1)
                return tread;
        }
        return null;
    }

    // ---- The land under it

    /** Whether a column is anything of the tomb's: its rock, its rooms, its ledge or its stair. */
    boolean covers(int x, int z)
    {
        int u = x - this.x;
        int inland = -z;
        if (Math.abs(u) > U_HALF)
            return false;
        int v = inland - front;
        return v >= V0 && v <= V1 + SPUR_BLEND || inland >= stairNear && inland <= stairFar;
    }

    int groundTop(int x, int z, int top)
    {
        int u = x - this.x;
        int inland = -z;
        var tread = treadAt(u, inland);
        if (tread != null)
            return tread.y;
        int v = inland - front;
        if (v < 0)
            return v >= -LEDGE && get(u, v, -1) == FLAGSTONE ? feet - 1 : top;
        int spur = spur(u, v);
        return top == NONE || spur == NONE ? top : Math.max(top, spur);
    }

    /**
     * The top of the rock the tomb is cut from at a column inland of its front: as high as the front's top just behind it, over every room with rock to
     * spare, and falling away round them.
     */
    private int spur(int u, int v)
    {
        int best = NONE;
        best = Math.max(best, rise(u, v, -FACADE_HALF, FACADE_HALF, 0, BACKING, feet + height - 1));
        int cover = feet + ROOM_TOP + ROOF;
        best = Math.max(best, rise(u, v, -VESTIBULE_U - 1, VESTIBULE_U + 1, VESTIBULE_V0 - 1, VESTIBULE_V1 + 1, cover));
        for (var chamber : chambers)
            best = Math.max(best, rise(u, v, chamber.slot.u0 - 1, chamber.slot.u1 + 1, chamber.slot.v0 - 1, chamber.slot.v1 + 1, cover));
        return best;
    }

    private static int rise(int u, int v, int u0, int u1, int v0, int v1, int top)
    {
        int away = Math.max(Math.max(u0 - u, u - u1), Math.max(v0 - v, v - v1));
        if (away > SPUR_BLEND)
            return NONE;
        return top - SPUR_FALL * Math.max(0, away);
    }

    ShoresBuild at(int x, int y, int z)
    {
        int u = x - this.x;
        int inland = -z;
        var tread = treadAt(u, inland);
        if (tread != null)
            return y == tread.y ? tread.landing ? FLAGSTONE : STAIR : EMPTY;
        return get(u, inland - front, y - feet);
    }

    int[] builtSpan(int x, int z)
    {
        var tread = treadAt(x - this.x, -z);
        if (tread != null)
            return new int[] { tread.y, tread.y };
        return new int[] { feet + H0, feet + H1 };
    }

    // ---- What it holds

    /** The middle of its front along the coast. */
    public int x()
    {
        return x;
    }

    /** How far inland its front's face stands. */
    public int front()
    {
        return front;
    }

    /** The height feet stand at on its ledge and in its rooms. */
    public int feet()
    {
        return feet;
    }

    public int height()
    {
        return height;
    }

    public Approach approach()
    {
        return approach;
    }

    /** Its cluster of allicium. */
    public List<DaedalusAllicium.Bundle> allicium()
    {
        return List.copyOf(allicium);
    }

    public List<Chamber> chambers()
    {
        return chambers;
    }

    public List<Tread> treads()
    {
        return treads;
    }

    /** Where feet stand on the ledge before its door. */
    public int[] door()
    {
        return world(0, -1, 0);
    }

    /** The lowest tread or landing of its stair, where a climb to it starts or ends. */
    public Tread stairEnd()
    {
        return treads.getLast();
    }

    /**
     * The box its husks keep to, low and high corners in x, y and z, inclusive: every room, the door through its front and its ledge.
     */
    public int[] bounds()
    {
        int west = -VESTIBULE_U, east = VESTIBULE_U, back = VESTIBULE_V1;
        for (var chamber : chambers)
        {
            west = Math.min(west, chamber.slot.u0 - 1);
            east = Math.max(east, chamber.slot.u1 + 1);
            back = Math.max(back, chamber.slot.v1 + 1);
        }
        int[] low = world(Math.min(west, -LEDGE_HALF), back, -1);
        int[] high = world(Math.max(east, LEDGE_HALF), -LEDGE, ROOM_TOP);
        return new int[] { low[0], low[1], low[2], high[0], high[1], high[2] };
    }

    /** The chamber whose sarcophagus has a half at a block, or null. */
    public @Nullable Chamber chamberOf(int x, int y, int z)
    {
        for (var chamber : chambers)
        {
            if (y == chamber.head[1] && (x == chamber.head[0] && z == chamber.head[2] || x == chamber.foot[0] && z == chamber.foot[2]))
                return chamber;
        }
        return null;
    }
}
