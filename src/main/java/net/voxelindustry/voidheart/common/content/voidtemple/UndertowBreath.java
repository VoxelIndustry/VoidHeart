package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.world.phys.Vec3;

/**
 * The Undertow's breath, as a pure function of how far into it it is: it rests with its shards adrift, draws breath for two seconds, pulling everything
 * near toward it as its shards close over its core, then breathes out, throwing everything near it outward and leaving its core open, the only time a blow
 * lands on it.
 */
public final class UndertowBreath
{
    public enum Phase
    {
        REST,
        IN,
        OUT
    }

    public static final int REST_TICKS = 60;
    public static final int IN_TICKS = 40;
    public static final int OUT_TICKS = 40;
    public static final int PERIOD = REST_TICKS + IN_TICKS + OUT_TICKS;

    /** How far its in-breath pulls, in blocks. */
    public static final double PULL_REACH = 10;
    /** What the pull adds to motion each tick, beside it and at the edge of its reach. */
    public static final double PULL_NEAR = 0.09;
    public static final double PULL_FAR = 0.02;
    /** How far its out-breath throws, and how hard: sideways beside it and at the edge, and up. */
    public static final double THROW_REACH = 6;
    public static final double THROW_NEAR = 1.4;
    public static final double THROW_FAR = 0.55;
    public static final double THROW_LIFT = 0.45;
    /** How near the throw also hurts. */
    public static final double THROW_HURT_REACH = 3;
    /** Sneaking halves both. */
    public static final double SNEAK_SHARE = 0.5;
    /** How sharply an arrow in flight turns toward it on the in-breath, a share of its heading a tick. */
    public static final double ARROW_TURN = 0.18;

    private UndertowBreath()
    {
    }

    public static Phase phaseAt(int tick)
    {
        int at = Math.floorMod(tick, PERIOD);
        if (at < REST_TICKS)
            return Phase.REST;
        return at < REST_TICKS + IN_TICKS ? Phase.IN : Phase.OUT;
    }

    /** How far through its phase it is, from 0 to 1. */
    public static float progress(int tick)
    {
        int at = Math.floorMod(tick, PERIOD);
        return switch (phaseAt(at))
        {
            case REST -> at / (float) REST_TICKS;
            case IN -> (at - REST_TICKS) / (float) IN_TICKS;
            case OUT -> (at - REST_TICKS - IN_TICKS) / (float) OUT_TICKS;
        };
    }

    /** The first tick of its in-breath. */
    public static int inhaleAt()
    {
        return REST_TICKS;
    }

    /** The first tick of its out-breath, when it throws. */
    public static int exhaleAt()
    {
        return REST_TICKS + IN_TICKS;
    }

    public static boolean throwsAt(int tick)
    {
        return Math.floorMod(tick, PERIOD) == exhaleAt();
    }

    /** Whether its core is open, so a blow lands. */
    public static boolean open(int tick)
    {
        return phaseAt(tick) == Phase.OUT;
    }

    /** How much its pull adds to the motion of something {@code distance} blocks off, or 0 beyond its reach. */
    public static double pull(double distance, boolean sneaking)
    {
        if (distance >= PULL_REACH)
            return 0;
        double strength = PULL_NEAR + (PULL_FAR - PULL_NEAR) * Math.max(0, distance) / PULL_REACH;
        return sneaking ? strength * SNEAK_SHARE : strength;
    }

    /**
     * The motion its pull gives something at {@code offset} from its core: toward the core, never past it, so nothing is flung through it and out the far
     * side.
     */
    public static Vec3 pulled(Vec3 motion, Vec3 offset, boolean sneaking)
    {
        double distance = offset.length();
        double strength = Math.min(pull(distance, sneaking), distance * 0.5);
        if (strength <= 0)
            return motion;
        return motion.subtract(offset.scale(strength / distance));
    }

    /** How hard its out-breath throws something {@code distance} blocks off, sideways, or 0 beyond its reach. */
    public static double throwStrength(double distance, boolean sneaking)
    {
        if (distance >= THROW_REACH)
            return 0;
        double strength = THROW_NEAR + (THROW_FAR - THROW_NEAR) * Math.max(0, distance) / THROW_REACH;
        return sneaking ? strength * SNEAK_SHARE : strength;
    }

    /**
     * The motion its throw gives something at {@code offset} from its core: straight away from it across the floor and a little up. Something right on
     * the core is thrown along {@code fallback}.
     */
    public static Vec3 thrown(Vec3 motion, Vec3 offset, boolean sneaking, Vec3 fallback)
    {
        double strength = throwStrength(offset.length(), sneaking);
        if (strength <= 0)
            return motion;
        var across = new Vec3(offset.x, 0, offset.z);
        if (across.lengthSqr() < 1e-4)
            across = new Vec3(fallback.x, 0, fallback.z);
        if (across.lengthSqr() < 1e-4)
            across = new Vec3(1, 0, 0);
        var away = across.normalize().scale(strength);
        double lift = sneaking ? THROW_LIFT * SNEAK_SHARE : THROW_LIFT;
        return new Vec3(away.x, Math.max(motion.y, 0) + lift, away.z);
    }

    /** An arrow's motion turned toward the core, keeping its speed. */
    public static Vec3 curved(Vec3 motion, Vec3 toCore)
    {
        double speed = motion.length();
        if (speed < 1e-4 || toCore.lengthSqr() < 1e-4)
            return motion;
        var heading = motion.scale(1 / speed).lerp(toCore.normalize(), ARROW_TURN);
        if (heading.lengthSqr() < 1e-6)
            return motion;
        return heading.normalize().scale(speed);
    }
}
