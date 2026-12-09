package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A breathing vein's breath, as a pure function of its patch and the game time: it rests a while, draws breath for a second, then exhales for three,
 * lifting whatever stands over the patch up to {@link #LIFT_HEIGHT} blocks and holding it there until the breath runs out and lets it fall.
 */
public final class VeinBreath
{
    public enum Phase
    {
        REST,
        INHALE,
        EXHALE
    }

    public static final int MIN_REST_TICKS = 140;
    public static final int REST_SPREAD_TICKS = 81;
    public static final int INHALE_TICKS = 20;
    public static final int EXHALE_TICKS = 60;
    /** How high over the vein's top the breath lifts, in blocks. */
    public static final double LIFT_HEIGHT = 6;
    /** The fastest the breath raises anything, in blocks a tick. */
    public static final double RISE = 0.42;
    /** How sharply the rise slows as it nears the top, so it settles there rather than bobbing. */
    private static final double SETTLE = 0.3;
    /** How much of its sideways drift a lifted creature keeps each tick, so it rises straight rather than sailing off. */
    private static final double DRIFT_KEPT = 0.8;

    private static final long SALT = 0xB4EA_7E11L;

    private VeinBreath()
    {
    }

    public static long seed(BlockPos pos)
    {
        return TempleClock.patchSeed(pos, SALT);
    }

    private static int restTicks(long seed)
    {
        return TempleClock.spread(seed, MIN_REST_TICKS, REST_SPREAD_TICKS);
    }

    public static int period(long seed)
    {
        return restTicks(seed) + INHALE_TICKS + EXHALE_TICKS;
    }

    public static Phase phase(long seed, long gameTime)
    {
        int ticks = TempleClock.ticksInto(seed, gameTime, period(seed)) - restTicks(seed);
        if (ticks < 0)
            return Phase.REST;
        return ticks < INHALE_TICKS ? Phase.INHALE : Phase.EXHALE;
    }

    /**
     * Whether this tick is the first of a phase, when its sound plays.
     */
    public static boolean starts(long seed, long gameTime, Phase phase)
    {
        return phase(seed, gameTime) == phase && phase(seed, gameTime - 1) != phase;
    }

    /**
     * The motion of something {@code height} blocks over the vein's top while the vein exhales: rising fast low down, slowing to hang at the top.
     */
    public static Vec3 lifted(Vec3 motion, double height)
    {
        double rise = Math.clamp((LIFT_HEIGHT - height) * SETTLE, 0, RISE);
        // Never pulled down: at the top it only cancels the fall, and a jump keeps what it had up to the breath's own speed
        return new Vec3(motion.x * DRIFT_KEPT, Math.max(rise, Math.min(motion.y, RISE)), motion.z * DRIFT_KEPT);
    }
}
