package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.world.daedalus.DaedalusPendulum.Well;
import org.jspecify.annotations.Nullable;

/**
 * How the Pendulum swings. It hangs on a chain from a winch over the middle of its well and swings across it in one plane, along x or along z. At each
 * end its feet hang just over the walkway there, so its arms lash over the rail; between the ends its chain swings it down through the well like any
 * weight on a chain. A strike goes: it draws back to one end, hangs there a moment with its eye turned toward the other (the tell, while its shadow falls on
 * that walkway), swings across, lashes, and is still for a beat, which is when blows from that walkway reach it. Then it strikes back the other way, or
 * settles to the middle to winch to another walkway or turn to swing across the other way. Pure, so it is unit tested.
 */
public final class PendulumSwing
{
    public static final int ALONG_X = 0;
    public static final int ALONG_Z = 1;

    public static final double WIDTH  = 1.4;
    public static final double HEIGHT = 2.2;
    /** How far over a walkway's surface its feet hang at the ends of its swing, its body sweeping over the rail. */
    public static final double END_LIFT  = 0.4;
    /** How far its middle stops short of the well's edge at an end, so its body keeps out of the rail. */
    public static final double END_INSET = 0.75;
    /** Where the chain hangs from, over the top air block's floor: the foot of the winch's drum. */
    public static final double ANCHOR_UP = 0.25;

    public static final int TELL_TICKS     = 24;
    /** How long through the tell it turns its eye round, then holds it there. */
    public static final int TELL_TURN      = 12;
    /** A swing across takes this long, and a tick more for each block and a half of its reach. */
    public static final int SWING_BASE     = 20;
    public static final double SWING_PER_REACH = 1.4;
    public static final int LASH_TICKS     = 10;
    /** When through the lash its arms cross the walkway. */
    public static final int LASH_HIT       = 4;
    public static final int BEAT_TICKS     = 24;
    public static final int TURN_TICKS     = 20;
    /** How long its winch takes to wind it to the next walkway: a clank a walkway. */
    public static final int WINCH_PER_FLOOR = 40;
    /** How fast it turns on its chain, in degrees a tick. */
    public static final float TURN_RATE    = 15;

    public static final float  DAMAGE          = 16;
    /** How far across the walkway its arms sweep, either side of its plane. */
    public static final double LASH_HALF_WIDTH = 2.5;
    /** How far into the well its lash reaches from the rail. */
    public static final double LASH_INTO_WELL  = 0.5;
    public static final double LASH_HEIGHT     = 3;
    /** The shove its lash gives toward the well, and up, enough to throw one standing at the rail over it. */
    public static final double SHOVE    = 1.0;
    public static final double SHOVE_UP = 0.6;

    private PendulumSwing()
    {
    }

    public enum Phase
    {
        /** Hanging still under its winch. */
        REST,
        /** Drawn back from the middle to an end. */
        RISE,
        /** Hanging at the top of its back-swing, its eye turning toward the end it will strike. */
        TELL,
        SWING,
        LASH,
        /** Still at the end it lashed. */
        BEAT,
        /** Swinging back down to the middle. */
        SETTLE,
        /** Turning on its chain to swing across the other way. */
        TURN,
        /** Wound up or paid down to another walkway. */
        WINCH
    }

    /**
     * Where it is in its swing.
     *
     * @param ticks   ticks into the phase
     * @param axis    {@link #ALONG_X} or {@link #ALONG_Z}, the plane it swings in
     * @param side    +1 or -1: the end it rises to, holds at, swings from or settles from
     * @param floor   the walkway it swings over, an index into the well's floors
     * @param toFloor the walkway it winches to
     */
    public record State(Phase phase, int ticks, int axis, int side, int floor, int toFloor)
    {
        public static State resting(int axis, int floor)
        {
            return new State(Phase.REST, 0, axis, 1, floor, floor);
        }

        State then(Phase phase)
        {
            return new State(phase, 0, axis, side, floor, toFloor);
        }

        State tick()
        {
            return new State(phase, ticks + 1, axis, side, floor, toFloor);
        }

        /** Whether it hangs still at an end, where blows from that walkway reach it. */
        public boolean atEnd()
        {
            return phase == Phase.TELL || phase == Phase.LASH || phase == Phase.BEAT;
        }
    }

    /**
     * A foe in its atrium.
     *
     * @param floor     the walkway nearest it
     * @param onWalkway whether it stands on that walkway, off the well
     * @param sideX     -1 or +1 if it stands beyond the well's edge along x, else 0
     * @param sideZ     the same along z; both at a corner
     */
    public record Foe(int floor, boolean onWalkway, int sideX, int sideZ)
    {
        public int side(int axis)
        {
            return axis == ALONG_X ? sideX : sideZ;
        }
    }

    /** Its place: where its feet hang. */
    public record Pose(double x, double feetY, double z)
    {
    }

    /** Where a foe stands in the well's terms: the walkway nearest its feet, and the sides of the well it stands beyond. */
    public static Foe foeAt(Well well, double x, double y, double z)
    {
        int nearest = 0;
        double best = Double.MAX_VALUE;
        for (int floor = 0; floor < well.floors().size(); floor++)
        {
            double off = Math.abs(y - (well.floors().get(floor) + 1));
            if (off < best)
            {
                best = off;
                nearest = floor;
            }
        }
        int sideX = x < well.minX() ? -1 : x >= well.maxX() + 1 ? 1 : 0;
        int sideZ = z < well.minZ() ? -1 : z >= well.maxZ() + 1 ? 1 : 0;
        boolean onWalkway = best < 1.5 && (sideX != 0 || sideZ != 0) && well.holds(x, y, z);
        return new Foe(nearest, onWalkway, sideX, sideZ);
    }

    public static int duration(State state, Well well)
    {
        return switch (state.phase())
        {
            case REST -> Integer.MAX_VALUE;
            case RISE, SETTLE -> swingTicks(well, state.axis()) / 2 + 4;
            case TELL -> TELL_TICKS;
            case SWING -> swingTicks(well, state.axis());
            case LASH -> LASH_TICKS;
            case BEAT -> BEAT_TICKS;
            case TURN -> TURN_TICKS;
            case WINCH -> WINCH_PER_FLOOR * Math.max(1, Math.abs(state.toFloor() - state.floor()));
        };
    }

    static int swingTicks(Well well, int axis)
    {
        return SWING_BASE + (int) Math.round(reach(well, axis) * SWING_PER_REACH);
    }

    /**
     * Its state a tick on, as a foe stands now (or none does). Still, it goes after a foe at once; otherwise a phase only gives way to the next once it
     * is over.
     */
    public static State step(State state, Well well, @Nullable Foe foe)
    {
        if (state.phase() == Phase.REST)
            return approach(state, foe);
        var next = state.tick();
        if (next.ticks() < duration(state, well))
            return next;
        return switch (state.phase())
        {
            case RISE -> state.then(Phase.TELL);
            case TELL -> state.then(Phase.SWING);
            case SWING -> new State(Phase.LASH, 0, state.axis(), -state.side(), state.floor(), state.toFloor());
            case LASH -> state.then(Phase.BEAT);
            // Back across while its foe stands on a walkway of this plane at this height, lashing each end in turn
            case BEAT -> foe != null && foe.onWalkway() && foe.floor() == state.floor() && foe.side(state.axis()) != 0 ? state.then(Phase.TELL) : state.then(Phase.SETTLE);
            case SETTLE -> approach(State.resting(state.axis(), state.floor()), foe);
            case TURN -> approach(State.resting(1 - state.axis(), state.floor()), foe);
            case WINCH -> approach(State.resting(state.axis(), state.toFloor()), foe);
            case REST -> state;
        };
    }

    /** From the middle of its well, what it does about a foe: winch to its walkway, turn to its plane, or draw back to the end across from it. */
    static State approach(State resting, @Nullable Foe foe)
    {
        if (foe == null)
            return resting;
        if (foe.floor() != resting.floor())
            return new State(Phase.WINCH, 0, resting.axis(), resting.side(), resting.floor(), foe.floor());
        if (!foe.onWalkway())
            return resting;
        if (foe.side(resting.axis()) == 0)
            return resting.then(Phase.TURN);
        return new State(Phase.RISE, 0, resting.axis(), -foe.side(resting.axis()), resting.floor(), resting.floor());
    }

    /** Where it hangs, ticks and a part into its state. */
    public static Pose pose(State state, Well well, double progress)
    {
        int axis = state.axis();
        double feet;
        double along;
        int duration = duration(state, well);
        double t = state.phase() == Phase.REST ? 0 : Math.clamp(progress / duration, 0, 1);
        switch (state.phase())
        {
            case RISE ->
            {
                double[] at = at(well, axis, state.floor(), state.side() * Math.sin(Math.PI / 2 * t));
                along = at[0];
                feet = at[1];
            }
            case TELL, LASH, BEAT ->
            {
                double[] at = at(well, axis, state.floor(), state.side());
                along = at[0];
                feet = at[1];
            }
            case SWING ->
            {
                double[] at = at(well, axis, state.floor(), state.side() * Math.cos(Math.PI * t));
                along = at[0];
                feet = at[1];
            }
            case SETTLE ->
            {
                double[] at = at(well, axis, state.floor(), state.side() * Math.cos(Math.PI / 2 * t));
                along = at[0];
                feet = at[1];
            }
            case TURN ->
            {
                along = 0;
                feet = lerp(smooth(t), restFeet(well, axis, state.floor()), restFeet(well, 1 - axis, state.floor()));
            }
            case WINCH ->
            {
                along = 0;
                feet = lerp(smooth(t), restFeet(well, axis, state.floor()), restFeet(well, axis, state.toFloor()));
            }
            default ->
            {
                along = 0;
                feet = restFeet(well, axis, state.floor());
            }
        }
        double x = well.centreX() + (axis == ALONG_X ? along : 0);
        double z = well.centreZ() + (axis == ALONG_Z ? along : 0);
        return new Pose(x, feet, z);
    }

    /**
     * The way it would face, as a compass direction, or -1 to keep its own: toward the end it strikes as it draws back, tells and swings, out over the
     * walkway it lashes, and round to its new plane as it turns.
     */
    public static int facing(State state)
    {
        int ahead = direction(state.axis(), -state.side());
        return switch (state.phase())
        {
            case RISE, TELL, SWING -> ahead;
            case LASH, BEAT -> direction(state.axis(), state.side());
            case TURN -> direction(1 - state.axis(), state.side());
            default -> -1;
        };
    }

    /** The compass direction along an axis toward a side. */
    public static int direction(int axis, int side)
    {
        if (axis == ALONG_X)
            return side > 0 ? Compass.EAST : Compass.WEST;
        return side > 0 ? Compass.SOUTH : Compass.NORTH;
    }

    /**
     * Where its feet are at a part of its swing's angle, from -1 at the low end to 1 at the high end: their offset from the well's middle along its
     * axis, and their height.
     */
    static double[] at(Well well, int axis, int floor, double fraction)
    {
        double angle = fraction * maxAngle(well, axis, floor);
        double length = chain(well, axis, floor);
        return new double[] { length * Math.sin(angle), anchorY(well) - length * Math.cos(angle) - HEIGHT };
    }

    public static double anchorY(Well well)
    {
        return well.topAir() + ANCHOR_UP;
    }

    /** How far from the well's middle its middle reaches at an end. */
    public static double reach(Well well, int axis)
    {
        return well.half(axis) - END_INSET;
    }

    /** The height of its feet at an end of its swing over a walkway. */
    public static double endFeet(Well well, int floor)
    {
        return well.floors().get(floor) + 1 + END_LIFT;
    }

    /** How far its chain is paid out to swing over a walkway, from the winch to the top of its body. */
    static double chain(Well well, int axis, int floor)
    {
        return Math.hypot(reach(well, axis), drop(well, floor));
    }

    private static double drop(Well well, int floor)
    {
        return anchorY(well) - (endFeet(well, floor) + HEIGHT);
    }

    private static double maxAngle(Well well, int axis, int floor)
    {
        return Math.atan2(reach(well, axis), drop(well, floor));
    }

    /** Where its feet hang at rest under its winch, swung over a walkway in a plane: the bottom of its arc. */
    public static double restFeet(Well well, int axis, int floor)
    {
        return anchorY(well) - chain(well, axis, floor) - HEIGHT;
    }

    /** The lowest its feet go swinging over a walkway in either plane. */
    public static double lowestFeet(Well well, int floor)
    {
        return Math.min(restFeet(well, ALONG_X, floor), restFeet(well, ALONG_Z, floor));
    }

    /**
     * What its arms sweep lashing an end: the walkway there from the well's edge to its wall, a little into the well, either side of its plane.
     *
     * @return the box's lowest x, y and z, then its highest
     */
    public static double[] lashZone(Well well, int axis, int side, int floor)
    {
        double edge = well.centre(axis) + side * well.half(axis);
        double near = edge - side * LASH_INTO_WELL;
        double far = edge + side * well.ring();
        double across = well.centre(1 - axis);
        double minAlong = Math.min(near, far), maxAlong = Math.max(near, far);
        double minY = well.floors().get(floor) + 1;
        double maxY = minY + LASH_HEIGHT;
        if (axis == ALONG_X)
            return new double[] { minAlong, minY, across - LASH_HALF_WIDTH, maxAlong, maxY, across + LASH_HALF_WIDTH };
        return new double[] { across - LASH_HALF_WIDTH, minY, minAlong, across + LASH_HALF_WIDTH, maxY, maxAlong };
    }

    /** Whether a box lies in the lash's sweep. */
    public static boolean inLash(double[] zone, double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
    {
        return maxX > zone[0] && minX < zone[3] && maxY > zone[1] && minY < zone[4] && maxZ > zone[2] && minZ < zone[5];
    }

    /** The shove a lash at an end gives: across the walkway toward the well, then up. */
    public static double[] shove(int axis, int side)
    {
        return axis == ALONG_X ? new double[] { -side * SHOVE, SHOVE_UP, 0 } : new double[] { 0, SHOVE_UP, -side * SHOVE };
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double from, double to)
    {
        return from + (to - from) * t;
    }
}
