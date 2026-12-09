package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * A cistern intake's cycle, worked out from where it lies and the game time alone, so every player and every reload agrees on it: it rests, stirs for two
 * seconds as a warning, then draws. While it draws, whatever swims within {@link #REACH} blocks of its grate is pulled toward it and down, harder the
 * nearer it is, and held against the grate once there. A strong swimmer gets away from the edge of the draw, never from over the grate. Pure, so it is
 * unit tested.
 */
public final class IntakeCycle
{
    public enum Phase implements StringRepresentable
    {
        REST,
        STIR,
        DRAW;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int REST_MIN = 300;
    public static final int REST_MAX = 500;
    public static final int STIR_TICKS = 40;
    public static final int DRAW_MIN = 120;
    public static final int DRAW_MAX = 160;
    /** How far from the middle of the grate, across, the draw reaches. */
    public static final double REACH = 4;
    /** How high over the grate the draw reaches: the whole depth of a flooded room. */
    public static final double DEPTH = 10;
    /** How close over the grate something is held, unable to rise. */
    public static final double HOLD = 1.5;
    /** The pull across at the grate, added to the motion each tick. Water's drag holds the speed it gives to about five times this. */
    static final double PULL = 0.05;
    /** The pull down at the grate, enough to beat a swimmer's climb. */
    static final double SINK = 0.07;
    /** How near the middle the pull across eases off, so what it brings in settles over the grate rather than swinging across it. */
    private static final double SETTLE = 1;
    /** How fast something held against the grate is kept from rising. */
    private static final double HELD_SINK = -0.02;

    private static final long SALT = 0x1A7A_CE5EL;

    private final int rest;
    private final int period;
    private final int offset;

    public IntakeCycle(long seed)
    {
        long mixed = DaedalusHash.mix(seed);
        rest = REST_MIN + DaedalusHash.pick(mixed, REST_MAX - REST_MIN + 1);
        mixed = DaedalusHash.mix(mixed);
        int draw = DRAW_MIN + DaedalusHash.pick(mixed, DRAW_MAX - DRAW_MIN + 1);
        period = rest + STIR_TICKS + draw;
        offset = DaedalusHash.pick(DaedalusHash.mix(mixed), period);
    }

    /** The seed of the intake at this block, so one moved by a player keeps its own time. */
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
        return t < rest + STIR_TICKS ? Phase.STIR : Phase.DRAW;
    }

    int startOf(Phase phase)
    {
        return switch (phase)
        {
            case REST -> 0;
            case STIR -> rest;
            case DRAW -> rest + STIR_TICKS;
        };
    }

    /** How far to move the clock on for the phase to start at this time: for review, which won't wait out a cycle. */
    public long shiftTo(long gameTime, Phase phase)
    {
        return Math.floorMod(startOf(phase) - cycleTime(gameTime), (long) period);
    }

    /**
     * The motion of something swimming while the intake draws, from where it is against the middle of the grate's top: pulled in and down, harder the
     * nearer it is, and kept from rising once it is held against the grate. Out of reach, the motion is returned as it was.
     *
     * @param dx     how far it is from the middle of the grate along x
     * @param height how high it is over the grate's top
     * @param dz     how far it is from the middle of the grate along z
     */
    public static Vec3 drawn(Vec3 motion, double dx, double height, double dz)
    {
        double across = Math.sqrt(dx * dx + dz * dz);
        if (across >= REACH || height < -0.5 || height > DEPTH)
            return motion;
        double strength = 1 - across / REACH;
        // Within a block of the middle the pull shrinks with the distance, so it brings things to rest over the grate
        double scale = PULL * strength / Math.max(across, SETTLE);
        double x = motion.x - dx * scale;
        double z = motion.z - dz * scale;
        double y = motion.y - SINK * strength;
        if (height < HOLD && across < SETTLE)
            y = Math.min(y, HELD_SINK);
        return new Vec3(x, y, z);
    }
}
