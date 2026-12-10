package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * An arc colonnade's cycle, worked out from where its leading collar lies and the game time alone, so every player and every reload agrees on it: its
 * collars rest, charge for two and a half seconds as a warning, then arc across the aisle for a second. Whatever stands in the aisle is struck and
 * slowed, and the arc jumps to metal within {@link #METAL_REACH} blocks of its line. Pure, so it is unit tested.
 */
public final class ArcCycle
{
    public enum Phase implements StringRepresentable
    {
        REST,
        CHARGE,
        ARC;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int REST_MIN = 140;
    public static final int REST_MAX = 260;
    public static final int CHARGE_TICKS = 50;
    public static final int ARC_TICKS = 20;
    /** How much a strike hurts before armour. */
    public static final float DAMAGE = 8;
    public static final int SLOW_TICKS = 40;
    public static final int SLOW_AMPLIFIER = 1;
    /** How long an automaton the arc strikes stands overloaded. */
    public static final int OVERLOAD_TICKS = 40;
    /** How far from its line the arc jumps to metal. */
    public static final double METAL_REACH = 2;

    private static final long SALT = 0xA5C0_C1C1L;

    private final int rest;
    private final int period;
    private final int offset;

    public ArcCycle(long seed)
    {
        long mixed = DaedalusHash.mix(seed);
        rest = REST_MIN + DaedalusHash.pick(mixed, REST_MAX - REST_MIN + 1);
        period = rest + CHARGE_TICKS + ARC_TICKS;
        offset = DaedalusHash.pick(DaedalusHash.mix(mixed), period);
    }

    /** The seed of the pair led by the collar at this block. */
    public static long seed(int x, int y, int z)
    {
        return DaedalusHash.mix(SALT, x, ((long) y << 32) ^ (z & 0xFFFF_FFFFL), SALT);
    }

    public int period()
    {
        return period;
    }

    int cycleTime(long gameTime)
    {
        return (int) Math.floorMod(gameTime + offset, (long) period);
    }

    public Phase phase(long gameTime)
    {
        int t = cycleTime(gameTime);
        if (t < rest)
            return Phase.REST;
        return t < rest + CHARGE_TICKS ? Phase.CHARGE : Phase.ARC;
    }

    /** How far through the charge it is, from 0 as it starts to 1 as it arcs: what the sparks and crackle climb with. */
    public float charge(long gameTime)
    {
        int t = cycleTime(gameTime) - rest;
        return t < 0 ? 0 : Math.min(1, t / (float) CHARGE_TICKS);
    }

    /** Which turn of the cycle this time falls in, so a strike is dealt once a turn even when review starts the next turn's arc early. */
    public long turn(long gameTime)
    {
        return Math.floorDiv(gameTime + offset, (long) period);
    }

    int startOf(Phase phase)
    {
        return switch (phase)
        {
            case REST -> 0;
            case CHARGE -> rest;
            case ARC -> rest + CHARGE_TICKS;
        };
    }

    /** How far to move the clock on for the phase to start at this time: for review, which won't wait out a cycle. */
    public long shiftTo(long gameTime, Phase phase)
    {
        return Math.floorMod(startOf(phase) - cycleTime(gameTime), (long) period);
    }

    // ---------------------------------------------------------------------------------------------
    // Where it strikes
    // ---------------------------------------------------------------------------------------------

    /** Where the arc leaves the first column: the middle of its face toward the second, at the collar's middle. */
    public static Vec3 from(int leadX, int y, int leadZ, boolean alongX)
    {
        double across = DaedalusArcs.COLUMN_WIDTH / 2.0;
        return alongX ? new Vec3(leadX + DaedalusArcs.COLUMN_WIDTH, y + 0.5, leadZ + across) : new Vec3(leadX + across, y + 0.5, leadZ + DaedalusArcs.COLUMN_WIDTH);
    }

    /** Where the arc meets the second column's face. */
    public static Vec3 to(int leadX, int y, int leadZ, boolean alongX)
    {
        var from = from(leadX, y, leadZ, alongX);
        return alongX ? from.add(DaedalusArcs.GAP, 0, 0) : from.add(0, 0, DaedalusArcs.GAP);
    }

    /** The aisle between the columns from the floor to over a standing body's head: whatever is in it is struck. */
    public static AABB aisle(int leadX, int y, int leadZ, boolean alongX)
    {
        int floor = y - DaedalusArcs.COLLAR_HEIGHT;
        double low = floor + 1, high = y + 1.5;
        if (alongX)
            return new AABB(leadX + DaedalusArcs.COLUMN_WIDTH, low, leadZ, leadX + DaedalusArcs.COLUMN_WIDTH + DaedalusArcs.GAP, high, leadZ + DaedalusArcs.COLUMN_WIDTH);
        return new AABB(leadX, low, leadZ + DaedalusArcs.COLUMN_WIDTH, leadX + DaedalusArcs.COLUMN_WIDTH, high, leadZ + DaedalusArcs.COLUMN_WIDTH + DaedalusArcs.GAP);
    }

    /** Everything within reach of the arc's line, for metal to draw it. */
    public static AABB reach(int leadX, int y, int leadZ, boolean alongX)
    {
        var from = from(leadX, y, leadZ, alongX);
        var to = to(leadX, y, leadZ, alongX);
        // Every way, so metal beside a column's face near the line's end is reached too
        return new AABB(from, to).inflate(METAL_REACH);
    }

    /** The point on the arc's line nearest to this one, where a fork to it leaves the line. */
    public static Vec3 nearestOnLine(Vec3 from, Vec3 to, Vec3 point)
    {
        var line = to.subtract(from);
        double along = Math.clamp(point.subtract(from).dot(line) / line.lengthSqr(), 0, 1);
        return from.add(line.scale(along));
    }

    /**
     * Whether the arc strikes something with this box: anything standing in the aisle, and anything metal whose box comes within reach of its line.
     */
    public static boolean strikes(int leadX, int y, int leadZ, boolean alongX, AABB box, boolean metal)
    {
        if (box.intersects(aisle(leadX, y, leadZ, alongX)))
            return true;
        if (!metal || !box.intersects(reach(leadX, y, leadZ, alongX)))
            return false;
        var from = from(leadX, y, leadZ, alongX);
        var to = to(leadX, y, leadZ, alongX);
        var centre = box.getCenter();
        var nearest = nearestOnLine(from, to, centre);
        // Measured to the nearest point of its box, so a broad body is reached as soon as its side is
        double dx = Math.max(0, Math.abs(nearest.x - centre.x) - box.getXsize() / 2);
        double dy = Math.max(0, Math.abs(nearest.y - centre.y) - box.getYsize() / 2);
        double dz = Math.max(0, Math.abs(nearest.z - centre.z) - box.getZsize() / 2);
        return dx * dx + dy * dy + dz * dz <= METAL_REACH * METAL_REACH;
    }
}
