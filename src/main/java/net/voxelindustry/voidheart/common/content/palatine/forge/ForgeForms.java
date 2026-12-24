package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;

/**
 * How the forge master holds what is in his hands at a tick of each thing he does with it, the same for the weapon drawn and the one that strikes: where its
 * grip is, so far out at a bearing and so high, and where its tip points. Bearings are degrees round from straight ahead, to his right above 0. Pure and unit
 * tested.
 */
public final class ForgeForms
{
    /**
     * @param round  the bearing its tip points on, and {@code up} how far over level
     * @param side   the bearing its grip is held out on, {@code reach} how far out and {@code height} how high
     */
    public record Hold(double round, double up, double side, double reach, double height)
    {
        private Hold toward(Hold to, double t)
        {
            return new Hold(round + (to.round - round) * t, up + (to.up - up) * t, side + (to.side - side) * t, reach + (to.reach - reach) * t, height + (to.height - height) * t);
        }
    }

    /** How he comes to a hold from the last: eased, at an even pace, or faster and faster. */
    private enum Pace
    {
        EASE, EVEN, STRIKE;

        private double at(double t)
        {
            return switch (this)
            {
                case EASE -> t * t * (3 - 2 * t);
                case EVEN -> t;
                case STRIKE -> t * t;
            };
        }
    }

    private record Key(double at, Hold hold, Pace pace)
    {
    }

    /** How far to either side of the scythe it still tells. */
    private static final double WIDE = 9;

    // His hammer
    private static final Hold HUNG = new Hold(12, -38, 48, 1.3, 2), RAISED = new Hold(4, 118, 14, 0.9, 4.7), STRUCK = new Hold(0, -4, 6, 1.4, 2.55);
    private static final Hold FLOORED = new Hold(0, -42, 0, 1.7, 2), SLUMPED = new Hold(8, -70, 24, 1.2, 1.7);
    private static final Hold CROSS_RIGHT = new Hold(100, 14, 70, 1.4, 2.8), CROSS_LEFT = new Hold(-80, -6, -30, 1.5, 2.2);
    // The needle
    private static final Hold NEEDLE = new Hold(-6, 28, 40, 1.4, 2.3), DRAWN = new Hold(0, 4, 78, 1.1, 2.7), THRUST = new Hold(0, -3, 6, 2.6, 2.1);
    private static final Hold THREADS = new Hold(-30, 62, 30, 1.2, 2.9), PULLED = new Hold(70, 30, 95, 1.6, 3.6);
    // The scythe
    private static final Hold SCYTHE = new Hold(28, 78, 42, 1.4, 2.2), SCYTHE_RIGHT = new Hold(130, -4, 75, 1.3, 1.9), SCYTHE_LEFT = new Hold(-125, -4, -55, 1.3, 1.9);
    private static final Hold SCYTHE_ROUND = new Hold(130 - 360, -4, 75 - 360, 1.3, 1.9), PLANTED = new Hold(0, 88, 0, 1.6, 2.6);
    // The pike
    private static final Hold PIKE = new Hold(12, 72, 42, 1.4, 2.4), PIKE_BACK = new Hold(4, 22, 100, 1.2, 4.3), PIKE_LET = new Hold(0, -6, 8, 2.2, 3.4);
    // The repeater
    private static final Hold REPEATER = new Hold(-14, 24, 26, 1.3, 2.3), LEVEL = new Hold(0, 0, 14, 1.5, 3), KICKED = new Hold(0, 9, 14, 1.2, 3.1), HAULED = new Hold(0, 48, 14, 1, 3.6);
    // Drawn out of the hearth
    private static final Hold IN_FIRE = new Hold(0, -14, 0, 2.4, 1.6), HELD_UP = new Hold(0, 70, 10, 1.4, 3.6);

    private ForgeForms()
    {
    }

    private static Key key(double at, Hold hold, Pace pace)
    {
        return new Key(at, hold, pace);
    }

    private static Hold through(double tick, Hold from, Key... keys)
    {
        double since = 0;
        for (var key : keys)
        {
            if (tick < key.at)
                return from.toward(key.hold, key.pace.at(Math.clamp((tick - since) / (key.at - since), 0, 1)));
            from = key.hold;
            since = key.at;
        }
        return from;
    }

    /** How he goes about with something in his hand, his hammer when it is none of his weapons. */
    public static Hold carried(@Nullable Weapon weapon)
    {
        if (weapon == null)
            return HUNG;
        return switch (weapon)
        {
            case NEEDLE -> NEEDLE;
            case SCYTHE -> SCYTHE;
            case PIKE -> PIKE;
            case REPEATER -> REPEATER;
        };
    }

    /** A blow of his hammer on the anvil, landing at a tick of each round of so many. */
    private static Hold hammer(double tick, int blow, int every)
    {
        double into = tick % every;
        return through(into, STRUCK, key(3, STRUCK, Pace.EVEN), key(blow - 4, RAISED, Pace.EASE), key(blow, STRUCK, Pace.STRIKE), key(every, STRUCK, Pace.EVEN));
    }

    /** How he holds what is in his hand at a tick of what he does. */
    public static Hold hold(ForgePhase phase, @Nullable Weapon weapon, double tick)
    {
        var carried = carried(weapon);
        return switch (phase)
        {
            case WORK -> hammer(tick, WORK_BLOW, WORK_EVERY);
            // Each round of it ends with the blow
            case TEMPER -> tick < TEMPER_FIRST ? through(tick, HUNG, key(TEMPER_FIRST - 4, RAISED, Pace.EASE), key(TEMPER_FIRST, STRUCK, Pace.STRIKE))
                    : hammer(tick - TEMPER_FIRST, TEMPER_EVERY, TEMPER_EVERY);
            case TAKE -> through(tick, carried, key(8, IN_FIRE, Pace.EASE), key(TAKE_DRAWN, IN_FIRE, Pace.EVEN), key(TAKE_DRAWN + 6, HELD_UP, Pace.EASE), key(TAKE_TICKS, carried, Pace.EASE));
            case STRIDE, UNSEAM, STOMP, PLUNGE, CINCH, RETURN, SHATTER, FALTER -> held(phase, weapon, carried, tick);
            case LUNGE -> through(tick % LUNGE_EACH, NEEDLE, key(LUNGE_WINDUP - 4, DRAWN, Pace.EASE), key(LUNGE_WINDUP, DRAWN, Pace.EVEN), key(LUNGE_WINDUP + 3, THRUST, Pace.EVEN),
                    key(LUNGE_WINDUP + LUNGE_TICKS + 1, THRUST, Pace.EVEN), key(LUNGE_EACH, NEEDLE, Pace.EASE));
            case REAP -> through(tick, SCYTHE, key(REAP_WINDUP - 5, SCYTHE_RIGHT, Pace.EASE), key(REAP_WINDUP, SCYTHE_RIGHT, Pace.EVEN), key(REAP_WINDUP + REAP_TICKS, SCYTHE_LEFT, Pace.EVEN),
                    key(REAP_WINDUP + REAP_TICKS + REAP_REST, SCYTHE, Pace.EASE));
            case GATHER -> through(tick, SCYTHE, key(14, SCYTHE_RIGHT, Pace.EASE), key(GATHER_WINDUP, SCYTHE_RIGHT, Pace.EVEN), key(GATHER_WINDUP + GATHER_TICKS, SCYTHE_ROUND, Pace.EVEN),
                    key(GATHER_WINDUP + GATHER_TICKS + GATHER_REST, new Hold(SCYTHE.round - 360, SCYTHE.up, SCYTHE.side - 360, SCYTHE.reach, SCYTHE.height), Pace.EASE));
            case RAISE -> through(tick, SCYTHE, key(RAISE_AT - 3, new Hold(0, 88, 0, 1.6, 3.8), Pace.EASE), key(RAISE_AT, PLANTED, Pace.STRIKE), key(RAISE_AT + 6, PLANTED, Pace.EVEN), key(RAISE_TICKS, SCYTHE, Pace.EASE));
            case THROW -> through(tick, PIKE, key(THROW_WINDUP - 5, PIKE_BACK, Pace.EASE), key(THROW_WINDUP - 2, PIKE_BACK, Pace.EVEN), key(THROW_WINDUP + 1, PIKE_LET, Pace.STRIKE), key(THROW_TICKS, PIKE, Pace.EASE));
            case VOLLEY ->
            {
                double since = tick - VOLLEY_WINDUP;
                yield since < 0 ? through(tick, REPEATER, key(VOLLEY_WINDUP - 4, LEVEL, Pace.EASE)) : through(since % VOLLEY_EVERY, LEVEL, key(1, KICKED, Pace.EVEN), key(VOLLEY_EVERY - 2, LEVEL, Pace.EASE));
            }
            case SMITE -> through(tick, HUNG, key(LEAP_WINDUP, RAISED, Pace.EASE), key(SMITE_LAND - 4, RAISED, Pace.EVEN), key(SMITE_LAND, FLOORED, Pace.STRIKE), key(SMITE_LAND + 12, FLOORED, Pace.EVEN),
                    key(SMITE_TICKS, HUNG, Pace.EASE));
            case GRASP -> HUNG;
            case FLURRY -> flurry(tick);
        };
    }

    private static Hold held(ForgePhase phase, @Nullable Weapon weapon, Hold carried, double tick)
    {
        if (phase == ForgePhase.UNSEAM)
            return through(tick, NEEDLE, key(10, THREADS, Pace.EASE), key(UNSEAM_TICKS - 6, new Hold(10, 50, 50, 1.3, 3.2), Pace.EVEN), key(UNSEAM_TICKS, PULLED, Pace.STRIKE));
        if (phase == ForgePhase.CINCH)
            return through(tick, REPEATER, key(CINCH_AT, LEVEL, Pace.EASE), key(CINCH_AT + 5, HAULED, Pace.STRIKE), key(CINCH_TICKS - 10, HAULED, Pace.EVEN), key(CINCH_TICKS, REPEATER, Pace.EASE));
        if (phase == ForgePhase.SHATTER || phase == ForgePhase.FALTER)
            return through(tick, carried, key(8, SLUMPED, Pace.EASE));
        return carried;
    }

    private static Hold flurry(double tick)
    {
        int blow = (int) (tick / FLURRY_EACH);
        if (blow >= FLURRY_BLOWS)
            return through(tick - FLURRY_BLOWS * FLURRY_EACH, FLOORED, key(FLURRY_REST, HUNG, Pace.EASE));
        // Across from his right, back from his left, then down
        var back = blow == 0 ? CROSS_RIGHT : blow == 1 ? CROSS_LEFT : RAISED;
        var over = blow == 0 ? CROSS_LEFT : blow == 1 ? CROSS_RIGHT : FLOORED;
        var before = blow == 0 ? HUNG : back;
        return through(tick % FLURRY_EACH, blow == 2 ? CROSS_RIGHT : before, key(FLURRY_BLOW - 4, back, Pace.EASE), key(FLURRY_BLOW - 2, back, Pace.EVEN), key(FLURRY_BLOW + 1, over, Pace.EVEN));
    }

    /** Whether the scythe goes over somebody so far round from ahead, in the tick up to this one of one sweep or of the full circle. */
    public static boolean reaps(ForgePhase phase, int tick, double round)
    {
        int windup = phase == ForgePhase.GATHER ? GATHER_WINDUP : REAP_WINDUP, ticks = phase == ForgePhase.GATHER ? GATHER_TICKS : REAP_TICKS;
        if (tick <= windup || tick > windup + ticks)
            return false;
        var to = phase == ForgePhase.GATHER ? SCYTHE_ROUND : SCYTHE_LEFT;
        double before = SCYTHE_RIGHT.toward(to, (double) (tick - 1 - windup) / ticks).round + WIDE, after = SCYTHE_RIGHT.toward(to, (double) (tick - windup) / ticks).round - WIDE;
        for (int turn = -1; turn <= 1; turn++)
        {
            double at = round + turn * 360;
            if (at <= before && at >= after)
                return true;
        }
        return false;
    }

    /** How far out his unfinished arm is flung at a tick of the grasp, 0 folded to 1 all its length. */
    public static double grasp(double tick)
    {
        if (tick < GRASP_WINDUP)
            return 0;
        if (tick < GRASP_WINDUP + GRASP_TICKS)
            return (tick - GRASP_WINDUP) / GRASP_TICKS;
        double t = Math.clamp((tick - GRASP_WINDUP - GRASP_TICKS) / (GRASP_REST - 4), 0, 1);
        return 1 - t * t * (3 - 2 * t);
    }

    /** How high over the way between its ends he is at a share of a leap. */
    public static double leap(double t)
    {
        t = Math.clamp(t, 0, 1);
        return LEAP_HIGH * 4 * t * (1 - t);
    }
}
