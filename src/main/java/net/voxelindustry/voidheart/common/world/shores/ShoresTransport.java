package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.SplittableRandom;

/**
 * The wreck of the great air transport the Kernacians brought their armies to the coast in, lying where it came down on the sealed dominion's open east
 * side: a hull 88 long run aground bow inland, its back broken in two, over it the ribs its lift cells hung in, at its sides the engines still on
 * their booms. It lies level in the crater it dug, deep under its bow and open to the sea behind it. Amidships stands the vault that held the weapon it
 * carried, its door open and its cradle empty. Pure.
 * <p>
 * Along the hull {@code s} runs north, inland, from its stern, {@code a} runs east from its keel, and heights {@code h} are up from where feet stand in its
 * hold. The stern half lies thrown {@link #SHEAR} blocks east of the bow's line, which the hull's own {@code a} leaves out.
 */
public final class ShoresTransport implements ShoresStructure
{
    public static final int LENGTH = 88;
    /** How far inland its stern lies. */
    static final int        SOUTH  = 150;
    /** How far east of the sealed dominion's west border its keel lies, and how far the seed moves it either way. */
    private static final int WEST_GAP = 390;
    private static final int SHIFT    = 18;
    private static final long SALT    = 0x7A4A_5B0A7L;

    // The hull's heights: its hold's floor, its upper deck and its roof
    private static final int FLOOR     = -1;
    public static final int  UPPER     = 5;
    private static final int ROOF      = 10;
    private static final int HALF_BEAM = 10;
    private static final int STERN     = 16;
    private static final int BOW       = 66;
    private static final int FRAMES    = 8;

    /** Where its back broke, and how far the stern was thrown aside. */
    public static final int  BREAK     = 37;
    static final int         SHEAR     = 3;
    private static final float BREAK_HALF = 2.5F;

    // What the grid holds: the hull, its engines and what fell off it
    static final int HALF  = 34;
    static final int BACK  = 14;
    static final int AHEAD = 100;
    static final int LOW   = 2;
    static final int HIGH  = 22;
    private static final int WIDTH = 2 * HALF + 1;
    private static final int DEPTH = BACK + AHEAD;

    // The crater: an uneven bowl, deeper than the land rises toward the bow and drawn out behind the stern, banked up round all but its seaward side
    private static final int   CRATER_MIDDLE = 46;
    private static final float CRATER_ACROSS = 40;
    private static final float CRATER_AHEAD  = 58;
    private static final float CRATER_BEHIND = 66;
    private static final float CRATER_FLAT   = 0.55F;
    private static final float CRATER_RIM    = 1.02F;
    private static final float BANK_REACH    = 1.3F;
    private static final float BANK          = 3;
    private static final float RAGGED        = 0.12F;
    /** How deep the hold's floor lies under the land's mean height along the hull. */
    private static final int   SUNK          = 5;

    // The vault, in the hull's own line
    private static final int VAULT_HALF = 5;
    private static final int VAULT_S0   = 14;
    private static final int VAULT_S1   = 24;
    private static final int VAULT_TOP  = 5;
    private static final int VAULT_ROOM = 3;
    private static final int DOOR_TOP   = 2;
    private static final int CRADLE_S   = 19;

    /** Breaches in the hull: along it, across it, up it and how wide. */
    private static final float[][] BREACHES = { { 55, 10, 2, 3.4F }, { 47, -4, 10, 3.6F }, { 27, 3, 10, 3.2F }, { 78, -8, 8, 2.6F }, { 9, 8, 7, 2.4F } };
    /** Engines still on their booms: along the hull, and which side. */
    private static final int[][] ENGINES = { { 21, -1 }, { 21, 1 }, { 60, 1 } };
    private static final int ENGINE_OUT  = 18;
    private static final int ENGINE_UP   = 7;
    private static final int ENGINE_HALF = 5;
    /** The engine torn off the port bow, lying up the crater's side. */
    private static final int TORN_S = 62, TORN_A = -29;

    /** How far round its keel no creature of the void goes. */
    public static final double WARD_RADIUS = 36;
    private static final int   WARD_END    = 8;

    private final ShoresPlan plan;
    private final int        keel;
    private final int        level;
    private final int[]      grid = new int[WIDTH * DEPTH * (LOW + HIGH)];
    private final int[]      lows  = new int[WIDTH * DEPTH];
    private final int[]      highs = new int[WIDTH * DEPTH];

    ShoresTransport(ShoresPlan plan)
    {
        this.plan = plan;
        keel = VoidShores.dominionWest(ShoresLanding.SEALED) + WEST_GAP + new SplittableRandom(plan.seed() ^ SALT).nextInt(-SHIFT, SHIFT + 1);
        long feet = 0;
        for (int s = 0; s < LENGTH; s++)
        {
            for (int a = -HALF_BEAM; a <= HALF_BEAM; a++)
                feet += ShoresTerrain.top(plan, keel + a, z(s)) + 1;
        }
        level = Math.round(feet / (float) (LENGTH * (2 * HALF_BEAM + 1))) - SUNK;

        layCrater();
        layHull();
        layVault();
        layStairs();
        layFrame();
        layFins();
        layEngines();
        layDebris();
        furnishHold();
        furnishUpperDeck();
        measure();
    }

    /** The height feet stand at in its hold and on the crater's floor. */
    public int level()
    {
        return level;
    }

    /** The x its bow half's keel lies on. */
    public int keel()
    {
        return keel;
    }

    /** The z of a place along the hull. */
    static int z(int s)
    {
        return -(SOUTH + s);
    }

    /** How far aside the hull lies from its keel's line at a place along it. */
    static int shear(int s)
    {
        return s < BREAK ? SHEAR : 0;
    }

    /** The middle of the empty cradle's foot in its vault, in world coordinates. */
    public int[] cradle()
    {
        return new int[] { keel + SHEAR, level, z(CRADLE_S) };
    }

    /** Where a player stands before the vault's open door, facing south into it. */
    public int[] beforeVault()
    {
        return new int[] { keel + SHEAR, level, z(VAULT_S1 + 5) };
    }

    /** Where a player stands on the crater's floor west of the break, facing east into it. */
    public int[] entrance()
    {
        int x = keel - HALF_BEAM - 6;
        return new int[] { x, ShoresTerrain.surface(plan, x, z(BREAK)) + 1, z(BREAK) };
    }

    /** Whether a place lies within the reach no creature of the void enters, at any height. */
    public boolean wards(double x, double z)
    {
        double along = Math.clamp(-z - SOUTH, WARD_END, LENGTH - WARD_END);
        double dx = x - (keel + 0.5);
        double dz = -z - SOUTH - along;
        return dx * dx + dz * dz <= WARD_RADIUS * WARD_RADIUS;
    }

    /** The way straight out of the warded reach from a place in it, as a unit x and z. */
    public double[] wayOut(double x, double z)
    {
        double along = Math.clamp(-z - SOUTH, WARD_END, LENGTH - WARD_END);
        double dx = x - (keel + 0.5);
        double dz = -(-z - SOUTH - along);
        double length = Math.hypot(dx, dz);
        return length < 1.0E-3 ? new double[] { 1, 0 } : new double[] { dx / length, dz / length };
    }

    /** Whether a column lies in the crater or on the bank thrown up round it. */
    public boolean digs(int x, int z)
    {
        return near(x, z) && crater(x, z) < BANK_REACH;
    }

    /** The code of the block it puts at a place, read with {@link TransportBlock}, or 0 where it leaves the land as it is. */
    public int code(int x, int y, int z)
    {
        int a = x - keel;
        int s = -z - SOUTH;
        int h = y - level;
        return inside(a, s, h) ? grid[index(a, s, h)] : 0;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        if (top == ShoresTerrain.NONE || !near(x, z))
            return top;
        int s = -z - SOUTH;
        if (underHull(x - keel, s))
            return level - 1;
        float out = crater(x, z);
        if (out >= BANK_REACH)
            return top;
        float along = along(s);
        float bank = BANK * ShoresNoise.ramp(-0.7F, -0.1F, along) * ShoresNoise.ramp(0.8F, 1, out) * (1 - ShoresNoise.ramp(1.04F, BANK_REACH, out));
        float rough = ShoresNoise.smooth(x / 6F, z / 6F, plan.seed() + 61) * 1.4F - 0.3F;
        float dug = ShoresNoise.ramp(CRATER_FLAT, CRATER_RIM, out);
        float floor = level - 1 + rough;
        return Math.round(floor + (top + bank - floor) * dug);
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        return code(x, y, z) == 0 ? ShoresBuild.EMPTY : ShoresBuild.TRANSPORT;
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        int a = x - keel;
        int s = -z - SOUTH;
        if (Math.abs(a) <= HALF && s >= -BACK && s < AHEAD)
        {
            int column = column(a, s);
            if (highs[column] >= lows[column])
                return new int[] { level + lows[column], level + highs[column] };
        }
        // Nothing grows back in the crater, though nothing is built on most of it
        return near(x, z) && crater(x, z) < 1 ? new int[] { level, level } : null;
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    private boolean near(int x, int z)
    {
        int s = -z - SOUTH - CRATER_MIDDLE;
        float reach = BANK_REACH + RAGGED;
        return Math.abs(x - keel) <= CRATER_ACROSS * reach && s <= CRATER_AHEAD * reach && -s <= CRATER_BEHIND * reach;
    }

    private static float along(int s)
    {
        return (s - CRATER_MIDDLE) / (s > CRATER_MIDDLE ? CRATER_AHEAD : CRATER_BEHIND);
    }

    /** How far out of the crater's middle a column lies, 1 on its rim, its edge ragged. */
    private float crater(int x, int z)
    {
        float across = (x - keel) / CRATER_ACROSS;
        return (float) Math.hypot(across, along(-z - SOUTH)) + (ShoresNoise.smooth(x / 13F, z / 13F, plan.seed() + 67) - 0.5F) * 2 * RAGGED;
    }

    private static boolean inside(int a, int s, int h)
    {
        return Math.abs(a) <= HALF && s >= -BACK && s < AHEAD && h >= -LOW && h < HIGH;
    }

    private static int column(int a, int s)
    {
        return (s + BACK) * WIDTH + a + HALF;
    }

    private static int index(int a, int s, int h)
    {
        return (h + LOW) * DEPTH * WIDTH + column(a, s);
    }

    /** How far the hull reaches either side of its own keel at a height, or -1 where it doesn't. */
    static int half(int s, int h)
    {
        if (h < FLOOR || h > ROOF)
            return -1;
        // Its stern sweeps up, its prow rakes back down to its keel and its bridge's roof slopes back
        float t = s;
        if (h < 4)
            t += s < BREAK ? -(4 - h) * 1.2F : 4 - h;
        else if (h > 8 && s > BREAK)
            t += (h - 8) * 1.5F;
        if (t < 0 || t >= LENGTH)
            return -1;
        float half = HALF_BEAM;
        if (t < STERN)
            half = HALF_BEAM / 2F * (1 + (float) Math.sin(Math.PI / 2 * t / STERN));
        else if (t > BOW)
        {
            float run = (t - BOW) / (LENGTH - BOW);
            half = HALF_BEAM * (float) Math.sqrt(1 - run * run);
        }
        half -= h == FLOOR || h == ROOF ? 2 : h == 0 || h == ROOF - 1 ? 1 : 0;
        return half < 1 ? -1 : Math.round(half);
    }

    private static boolean inHull(int a, int s, int h)
    {
        return Math.abs(a) <= half(s, h);
    }

    /** Whether the hull hangs over a column of the grid at any height. */
    private static boolean underHull(int a, int s)
    {
        for (int h = FLOOR; h <= 1; h++)
        {
            if (inHull(a - shear(s), s, h))
                return true;
        }
        return false;
    }

    private static boolean isShell(int a, int s, int h)
    {
        return h == FLOOR || !inHull(Math.abs(a) + 1, s, h) || !inHull(a, s - 1, h) || !inHull(a, s + 1, h) || !inHull(a, s, h + 1);
    }

    /** Whether a place of the hull's own line was torn out of it, at its break or in a breach. */
    private boolean torn(int a, int s, int h, float margin)
    {
        float wander = (ShoresNoise.smooth(a / 3F + 40, h / 3F + 40, plan.seed() + 71) - 0.5F) * 5;
        if (Math.abs(s - BREAK + 0.5F - wander) < BREAK_HALF + margin)
            return true;
        for (var breach : BREACHES)
        {
            double far = Math.sqrt(square(s - breach[0]) + square(a - breach[1]) + square(h - breach[2]));
            if (far + (ShoresNoise.hash(a * 31 + h, s, plan.seed() + 73) - 0.5F) * 1.4F < breach[3] + margin)
                return true;
        }
        return false;
    }

    private static float square(float value)
    {
        return value * value;
    }

    private void lay(int a, int s, int h, int code)
    {
        if (inside(a, s, h))
            grid[index(a, s, h)] = code;
    }

    /** Lays a block in the hull's own line. */
    private void layIn(int a, int s, int h, int code)
    {
        lay(a + shear(s), s, h, code);
    }

    private int plate(int a, int s, int h)
    {
        boolean burnt = torn(a, s, h, 1.8F) || ShoresNoise.smooth(s / 5F + a / 9F, h / 4F + a / 7F, plan.seed() + 79) > 0.74F;
        return (burnt ? TransportBlock.SCORCHED : TransportBlock.HULL).code();
    }

    /** The crater's floor and sides, fused to black glass in streaks and bared to rock in others. */
    private void layCrater()
    {
        for (int s = -BACK; s < AHEAD; s++)
        {
            for (int a = -HALF; a <= HALF; a++)
            {
                int x = keel + a, z = z(s);
                if (underHull(a, s) || crater(x, z) > 0.95F)
                    continue;
                float streak = ShoresNoise.smooth(x / 5F, z / 11F, plan.seed() + 83);
                var ground = streak > 0.68F ? TransportBlock.SLAG : streak < 0.24F ? TransportBlock.ROCK : null;
                if (ground != null)
                    lay(a, s, groundAt(a, s), ground.code());
            }
        }
    }

    /** The height of a column's top block from the hold's floor. */
    private int groundAt(int a, int s)
    {
        int x = keel + a, z = z(s);
        return groundTop(x, z, ShoresTerrain.top(plan, x, z)) - level;
    }

    private void layHull()
    {
        for (int s = 0; s < LENGTH; s++)
        {
            for (int h = FLOOR; h <= ROOF; h++)
            {
                int half = half(s, h);
                for (int a = -half; a <= half; a++)
                {
                    if (h != FLOOR && torn(a, s, h, 0))
                        continue;
                    if (isShell(a, s, h))
                        layIn(a, s, h, h == 8 && s >= BOW + 11 && isWall(a, s, h) || h == 7 && s >= BOW + 11 && isWall(a, s, h) ? window(a, s, h) : plate(a, s, h));
                    else if (h == UPPER)
                        layIn(a, s, h, TransportBlock.DECK.code());
                    else if (s % FRAMES == 3 && Math.abs(a) == half - 1)
                        layIn(a, s, h, plate(a, s, h));
                }
            }
            // Its roof's edge is rounded off
            int roof = half(s, ROOF);
            for (int side = -1; roof > 0 && side <= 1; side += 2)
            {
                int a = side * (roof + 1);
                if (inHull(a, s, ROOF - 1) && !torn(a, s, ROOF, 0))
                    layIn(a, s, ROOF, TransportBlock.HULL_STAIRS.code(side < 0 ? Compass.EAST : Compass.WEST));
            }
        }
        bulkhead(69, 0, UPPER - 1);
        bulkhead(68, UPPER + 1, ROOF - 1);
        bulkhead(76, UPPER + 1, ROOF - 1);
    }

    private static boolean isWall(int a, int s, int h)
    {
        return !inHull(Math.abs(a) + 1, s, h) || !inHull(a, s + 1, h);
    }

    /** The bridge's windows, a pane left here and there between their mullions. */
    private int window(int a, int s, int h)
    {
        if ((Math.abs(a) + s) % 4 == 0)
            return TransportBlock.HULL.code();
        return ShoresNoise.hash(a, s, plan.seed() + 89) < 0.45F ? TransportBlock.WINDOW.code() : 0;
    }

    /** A wall across the hull with a doorway three wide and three high in its middle. */
    private void bulkhead(int s, int low, int high)
    {
        for (int h = low; h <= high; h++)
        {
            int half = half(s, h);
            for (int a = -half; a <= half; a++)
            {
                if (!isShell(a, s, h) && (Math.abs(a) > 1 || h > low + 2))
                    layIn(a, s, h, TransportBlock.HULL.code());
            }
        }
    }

    private void layVault()
    {
        for (int s = VAULT_S0; s <= VAULT_S1; s++)
        {
            for (int a = -VAULT_HALF; a <= VAULT_HALF; a++)
            {
                for (int h = -LOW; h <= VAULT_TOP; h++)
                {
                    boolean room = Math.abs(a) <= VAULT_ROOM && s >= VAULT_S0 + 2 && s <= VAULT_S1 - 2 && h >= 0 && h <= VAULT_ROOM;
                    boolean door = Math.abs(a) <= 1 && s > VAULT_S1 - 2 && h >= 0 && h <= DOOR_TOP;
                    boolean corner = Math.abs(a) == VAULT_HALF && (s == VAULT_S0 || s == VAULT_S1);
                    boolean frame = s == VAULT_S1 && h >= 0 && h <= DOOR_TOP + 1 && Math.abs(a) <= 2;
                    layIn(a, s, h, room || door ? 0 : (corner || frame ? TransportBlock.VAULT_TRIM : TransportBlock.VAULT).code());
                }
            }
        }
        putIn(AtelierProp.WEAPON_CRADLE_EMPTY, -1, CRADLE_S + 1, 0, Compass.NORTH);
        // Its door stands swung out into the hold, hinged beside its way in
        putIn(AtelierProp.VAULT_DOOR, 2, VAULT_S1 + 3, 0, Compass.WEST);
    }

    /** The two stairs between its decks, two wide: one up toward the bow in the troops' hold, one up toward the stern before the vault. */
    private void layStairs()
    {
        for (int step = 0; step <= UPPER; step++)
        {
            for (int a = -7; a <= -6; a++)
            {
                flight(a, 60 + step, step, Compass.NORTH);
                flight(a, 33 - step, step, Compass.SOUTH);
            }
        }
    }

    private void flight(int a, int s, int step, int facing)
    {
        layIn(a, s, step, TransportBlock.DECK_STAIRS.code(facing));
        for (int h = 0; h < step; h++)
            layIn(a, s, h, TransportBlock.DECK.code());
        // Three blocks clear over every tread but the top one, which its deck's room already clears
        for (int h = step + 1; h <= step + 3; h++)
            layIn(a, s, h, 0);
    }

    /** The ribs over its roof that its lift cells hung in, some snapped short, with the spars and the canvas still left between them. */
    private void layFrame()
    {
        for (int s = 12; s <= 80; s++)
        {
            int half = half(s, ROOF - 1);
            int rise = Math.round(half);
            boolean rib = s % FRAMES == 4;
            for (int a = -half; a <= half; a++)
            {
                for (int h = ROOF + 1; h <= ROOF + rise; h++)
                {
                    if (!inFrame(a, h, half, rise) || inFrame(Math.abs(a) + 1, h, half, rise) && inFrame(a, h + 1, half, rise))
                        continue;
                    if (Math.abs(s - BREAK) < 4 || snapped(s, a, h))
                        continue;
                    if (rib)
                        layIn(a, s, h, plate(a, s, h));
                    else if ((a == 0 || Math.abs(a) == half - 2) && ShoresNoise.smooth(s / 7F, a, plan.seed() + 97) > 0.36F)
                        layIn(a, s, h, TransportBlock.SPAR.code());
                    else if (ShoresNoise.smooth(s / 5F, (a + h) / 5F + 9, plan.seed() + 101) > 0.63F)
                        layIn(a, s, h, TransportBlock.CANVAS.code());
                }
            }
        }
    }

    private static boolean inFrame(int a, int h, int half, int rise)
    {
        return square(a / (half + 0.4F)) + square((h - ROOF) / (rise + 0.4F)) <= 1;
    }

    /** Whether the frame was broken off at a place: over the breaches and along its starboard bow. */
    private static boolean snapped(int s, int a, int h)
    {
        if (s >= 50 && s <= 62)
            return a > 1 && h > ROOF + 4;
        if (s > 26 && s < BREAK)
            return a < 3 || h > ROOF + 6;
        return s > 72 && a < 0 && h > ROOF + 3;
    }

    private void layFins()
    {
        for (int s = 0; s <= 9; s++)
        {
            for (int h = ROOF + 1; h <= Math.min(HIGH - 1, ROOF + 10 - s); h++)
                layIn(0, s, h, plate(0, s, h));
            int out = 13 - s / 2;
            for (int a = half(s, 8) + 1; s >= 1 && s <= 8 && a <= out; a++)
            {
                layIn(a, s, 8, plate(a, s, 8));
                // The port tailplane is snapped short
                if (a <= out - 3 - (s & 1))
                    layIn(-a, s, 8, plate(-a, s, 8));
            }
        }
    }

    private void layEngines()
    {
        for (var engine : ENGINES)
        {
            int s = engine[0], side = engine[1];
            for (int out = half(s, ENGINE_UP) + 1; out <= ENGINE_OUT - 2; out++)
            {
                for (int along = s; along <= s + 1; along++)
                    layIn(side * out, along, ENGINE_UP, plate(side * out, along, ENGINE_UP));
            }
            engine(side * ENGINE_OUT + shear(s), s, ENGINE_UP);
            boolean broken = side < 0;
            put(broken ? AtelierProp.AIRSCREW_BROKEN : AtelierProp.AIRSCREW, side * ENGINE_OUT + shear(s) - 2, s + ENGINE_HALF + 1, ENGINE_UP - 2, Compass.NORTH);
        }
        // The stump of the boom the port bow's engine was torn off, and that engine half sunk in the crater's side
        for (int out = half(60, ENGINE_UP) + 1; out <= 12; out++)
            layIn(-out, 60, ENGINE_UP, TransportBlock.SCORCHED.code());
        engine(TORN_A, TORN_S, groundAt(TORN_A, TORN_S) + 1);
    }

    /** An engine's casing lying along the hull, five blocks through with its corners cut, at a place in the grid. */
    private void engine(int a, int s, int h)
    {
        for (int along = -ENGINE_HALF; along <= ENGINE_HALF; along++)
        {
            int reach = Math.abs(along) == ENGINE_HALF ? 1 : 2;
            for (int da = -reach; da <= reach; da++)
            {
                for (int dh = -reach; dh <= reach; dh++)
                {
                    if (Math.abs(da) == 2 && Math.abs(dh) == 2)
                        continue;
                    lay(a + da, s + along, h + dh, along % 4 == 0 || a == TORN_A && ((da + dh + along) & 3) == 0 ? TransportBlock.SCORCHED.code() : TransportBlock.HULL.code());
                }
            }
        }
    }

    /** Plates off its hull lying over the crater's floor, thickest by the break, the way into which they leave clear. */
    private void layDebris()
    {
        var random = new SplittableRandom(plan.seed() ^ SALT + 1);
        for (int piece = 0; piece < 26; piece++)
        {
            boolean byBreak = piece < 12;
            int s = byBreak ? BREAK + random.nextInt(-9, 10) : random.nextInt(-6, 74);
            int a = (random.nextBoolean() ? 1 : -1) * random.nextInt(13, byBreak ? 24 : HALF - 4);
            int blocks = random.nextInt(2, 6);
            for (int block = 0; block < blocks; block++)
            {
                int x = a + random.nextInt(-1, 2), along = s + random.nextInt(-1, 2);
                if (underHull(x, along) || Math.abs(along - BREAK) < 3 || crater(keel + x, z(along)) > 0.9F)
                    continue;
                int h = groundAt(x, along) + 1;
                if (inside(x, along, h) && grid[index(x, along, h)] == 0)
                    lay(x, along, h, block % 3 == 2 ? TransportBlock.HULL_STAIRS.code(random.nextInt(4)) : TransportBlock.SCORCHED.code());
            }
        }
    }

    /**
     * Stands a prop with its footprint's north-west corner at a place of the grid.
     */
    private void put(AtelierProp prop, int a, int s, int h, int facing)
    {
        for (var piece : prop.pieces())
        {
            int[] at = prop.turned(piece.x(), piece.z(), facing);
            stand(a + at[0], s - at[1], h + piece.y(), TransportBlock.of(prop, piece.index(), facing));
        }
    }

    private void putIn(AtelierProp prop, int a, int s, int h, int facing)
    {
        put(prop, a + shear(s), s, h, facing);
    }

    private void putIn(UnderwayProp prop, int a, int s, int h, int facing)
    {
        stand(a + shear(s), s, h, TransportBlock.of(prop, facing));
    }

    private void stand(int a, int s, int h, int code)
    {
        if (grid[index(a, s, h)] != 0)
            throw new IllegalStateException("Two things laid at " + a + " " + s + " " + h + " in the transport");
        grid[index(a, s, h)] = code;
    }

    /** The troops' benches, their racks and the cradles their automatons rode in, the stores in its bow, and its boiler room behind the vault. */
    private void furnishHold()
    {
        for (int s : new int[] { 45, 46, 48, 49, 53, 54, 56, 57 })
            putIn(UnderwayProp.BENCH, -8, s, 0, Compass.EAST);
        for (int s : new int[] { 45, 46, 48, 49, 62, 64, 65 })
            putIn(UnderwayProp.BENCH, 8, s, 0, Compass.WEST);
        putIn(AtelierProp.ARM_RACK_SWORDS, -8, 47, 0, Compass.EAST);
        putIn(AtelierProp.ARM_RACK_ARBALESTS, -8, 55, 0, Compass.EAST);
        putIn(AtelierProp.ARM_RACK_HAMMERS, 8, 47, 0, Compass.WEST);
        putIn(AtelierProp.ARM_RACK_SWORDS, 8, 63, 0, Compass.WEST);
        putIn(AtelierProp.DRAGOON_CRADLE_FRAME, 2, 47, 0, Compass.NORTH);
        putIn(AtelierProp.DRAGOON_CRADLE_LIMBED, -3, 53, 0, Compass.NORTH);
        putIn(AtelierProp.DRAGOON_CRADLE_FRAME, 2, 59, 0, Compass.NORTH);
        putIn(UnderwayProp.CRATE_STACK, 5, 66, 0, Compass.WEST);
        putIn(UnderwayProp.CRATE_OPEN, 4, 66, 0, Compass.SOUTH);
        putIn(UnderwayProp.BROKEN_CRATE, 4, 53, 0, Compass.EAST);
        putIn(UnderwayProp.LITTER, -2, 44, 0, Compass.EAST);
        putIn(UnderwayProp.LITTER, 1, 63, 0, Compass.NORTH);

        putIn(UnderwayProp.CELL_CASES, 5, 71, 0, Compass.WEST);
        putIn(UnderwayProp.CELL_RACK, 5, 72, 0, Compass.WEST);
        putIn(UnderwayProp.DRUMS, -5, 71, 0, Compass.EAST);
        putIn(UnderwayProp.DRUM, -5, 72, 0, Compass.EAST);
        putIn(UnderwayProp.CRATE_STACK, -4, 74, 0, Compass.EAST);
        putIn(UnderwayProp.CRATE, 0, 77, 0, Compass.SOUTH);
        putIn(UnderwayProp.CABLE_REEL, 2, 76, 0, Compass.SOUTH);

        putIn(AtelierProp.GREAT_BOILER, -1, 10, 0, Compass.NORTH);
        putIn(UnderwayProp.PUMP, 4, 11, 0, Compass.WEST);
        putIn(UnderwayProp.DYNAMO, -4, 11, 0, Compass.EAST);
        putIn(UnderwayProp.CANISTERS, -4, 10, 0, Compass.EAST);

        putIn(UnderwayProp.CRATE, 7, 26, 0, Compass.WEST);
        putIn(UnderwayProp.CRATE_STACK, 7, 27, 0, Compass.WEST);
        putIn(UnderwayProp.LITTER, -2, 28, 0, Compass.WEST);
    }

    /** The crew's bunks, the chart room and the bridge over the troops' hold, and the engineers' deck over the vault. */
    private void furnishUpperDeck()
    {
        int h = UPPER + 1;
        for (int s : new int[] { 45, 47, 54, 56, 62 })
            putIn(s % 3 == 0 ? UnderwayProp.BUNK : UnderwayProp.BUNK_BARE, -8, s, h, Compass.EAST);
        for (int s : new int[] { 45, 47, 62, 64 })
            putIn(s % 2 == 0 ? UnderwayProp.BUNK : UnderwayProp.BUNK_BARE, 8, s, h, Compass.WEST);
        putIn(UnderwayProp.LOCKER_OPEN, -8, 46, h, Compass.EAST);
        putIn(UnderwayProp.LOCKER, -8, 55, h, Compass.EAST);
        putIn(UnderwayProp.LOCKER_OPEN, 8, 46, h, Compass.WEST);
        putIn(UnderwayProp.LOCKER, 8, 63, h, Compass.WEST);
        putIn(UnderwayProp.TABLE, 2, 53, h, Compass.NORTH);
        putIn(UnderwayProp.TABLE, 2, 54, h, Compass.NORTH);
        putIn(UnderwayProp.STOOL, 3, 53, h, Compass.WEST);
        putIn(UnderwayProp.CHAIR_FALLEN, 1, 55, h, Compass.EAST);
        putIn(UnderwayProp.KIT_BAG, -7, 57, h, Compass.EAST);
        putIn(UnderwayProp.LITTER, 0, 59, h, Compass.EAST);

        putIn(AtelierProp.STAR_CHART_TABLE, -1, 72, h, Compass.SOUTH);
        putIn(AtelierProp.CHART_CABINET, -7, 71, h, Compass.EAST);
        putIn(UnderwayProp.MAP_TABLE, 6, 72, h, Compass.WEST);
        putIn(UnderwayProp.FILING_CABINET, 7, 70, h, Compass.WEST);
        putIn(UnderwayProp.LITTER, 3, 70, h, Compass.NORTH);

        for (int a = -2; a <= 2; a++)
            putIn(a == 0 ? UnderwayProp.LEVER_FRAME : UnderwayProp.CONSOLE, a, 85, h, Compass.SOUTH);
        putIn(AtelierProp.HIGH_CHAIR, 0, 82, h, Compass.NORTH);
        putIn(UnderwayProp.CONSOLE, 5, 82, h, Compass.WEST);
        putIn(UnderwayProp.CONSOLE, -5, 82, h, Compass.EAST);
        putIn(UnderwayProp.LITTER, 3, 79, h, Compass.EAST);

        for (int s : new int[] { 13, 14, 16, 17, 21, 22 })
        {
            putIn(UnderwayProp.AIR_TANK, -7, s, h, Compass.EAST);
            putIn(UnderwayProp.TANK, 7, s, h, Compass.WEST);
        }
        putIn(UnderwayProp.SWITCHBOARD, 0, 8, h, Compass.NORTH);
        putIn(UnderwayProp.SWITCHGEAR, 1, 8, h, Compass.NORTH);
        putIn(UnderwayProp.SWITCHGEAR, -1, 8, h, Compass.NORTH);
        putIn(UnderwayProp.WORKBENCH, 2, 17, h, Compass.WEST);
    }

    private void measure()
    {
        for (int s = -BACK; s < AHEAD; s++)
        {
            for (int a = -HALF; a <= HALF; a++)
            {
                int column = column(a, s);
                lows[column] = HIGH;
                highs[column] = -LOW - 1;
                for (int h = -LOW; h < HIGH; h++)
                {
                    if (grid[index(a, s, h)] == 0)
                        continue;
                    lows[column] = Math.min(lows[column], h);
                    highs[column] = h;
                }
            }
        }
    }
}
