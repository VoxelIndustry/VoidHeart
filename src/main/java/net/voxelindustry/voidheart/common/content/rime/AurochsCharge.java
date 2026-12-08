package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Aurochs's charge, worked out without the world. It paws the ground with its head lowered, then runs straight along the heading it took when
 * it started, faster than a sprint. Once its run is spent it brakes on its hooves, which takes a few steps on stone and far longer on ice, where it
 * may slide on into a wall. Striking a wall at speed stuns it; slowing to a stop does not.
 * <p>
 * Its breath glazes the floor in a cone before it, the cells nearest first.
 */
public final class AurochsCharge
{
    /** How far its target may stand for it to charge, in blocks. */
    public static final double MIN_DISTANCE = 5;
    public static final double MAX_DISTANCE = 20;

    /** Ticks it paws the ground before it runs, the tell. */
    public static final int PAW_TICKS = 30;
    /** Blocks a tick at full run, about twice a sprint, and the ticks the run lasts before it brakes. */
    public static final double RUN_SPEED = 0.6;
    public static final int RUN_TICKS = 40;
    /** What of its speed it keeps each tick it brakes, on stone and on ice. */
    public static final double GROUND_GRIP = 0.55;
    public static final double ICE_GRIP = 0.97;
    /** Below this it has stopped. */
    public static final double STOP_SPEED = 0.06;
    /** At this speed or more, striking a wall stuns it. */
    public static final double STUN_SPEED = 0.25;
    public static final int STUN_TICKS = 60;
    /** Ticks after a charge ends before it may paw again. */
    public static final int COOLDOWN_TICKS = 80;

    /** Blocks around the point it struck in which icicles shake loose, and effigies crack open. */
    public static final int ICICLE_SHAKE = 8;
    public static final int EFFIGY_SHAKE = 4;

    /** Its breath: every so often in a fight, the ticks it takes, the tick it glazes on, how far and how wide it reaches and how many cells at most. */
    public static final int BREATH_EVERY = 140;
    public static final int BREATH_TICKS = 20;
    public static final int BREATH_GLAZE = 10;
    public static final int BREATH_REACH = 3;
    public static final double BREATH_HALF_ANGLE = 50;
    public static final int BREATH_MOST = 6;

    public enum Phase
    {
        ROAM,
        PAW,
        RUN,
        BRAKE,
        STUN
    }

    public enum Event
    {
        NONE,
        RUN,
        STOPPED,
        STUNNED,
        RECOVERED
    }

    private Phase phase = Phase.ROAM;
    private int ticks;
    private double speed;
    private float heading;
    private int cooldown;

    public Phase phase()
    {
        return phase;
    }

    public int ticks()
    {
        return ticks;
    }

    public double speed()
    {
        return speed;
    }

    /** The yaw it runs along, taken when it started pawing and held through the run. */
    public float heading()
    {
        return heading;
    }

    public boolean isCharging()
    {
        return phase == Phase.RUN || phase == Phase.BRAKE;
    }

    /** Whether it may start pawing at a target this far off. */
    public boolean canCharge(double distance)
    {
        return phase == Phase.ROAM && cooldown == 0 && distance >= MIN_DISTANCE && distance <= MAX_DISTANCE;
    }

    /** Starts pawing, facing this yaw; it may still turn while it paws. */
    public boolean paw(float yaw)
    {
        if (phase != Phase.ROAM || cooldown > 0)
            return false;
        phase = Phase.PAW;
        ticks = 0;
        heading = yaw;
        return true;
    }

    /** Turns the heading while it paws, so it runs at where its target stands at the end of the tell. */
    public void aim(float yaw)
    {
        if (phase == Phase.PAW)
            heading = yaw;
    }

    /** Stops it where it stands and lets it charge again at once, as an outside hand does, without a stun. */
    public void reset()
    {
        phase = Phase.ROAM;
        ticks = 0;
        speed = 0;
        cooldown = 0;
    }

    /**
     * @param blocked whether it ran into something solid this tick
     * @param onIce   whether it stands on ice
     */
    public Event tick(boolean blocked, boolean onIce)
    {
        ticks++;
        switch (phase)
        {
            case ROAM ->
            {
                if (cooldown > 0)
                    cooldown--;
                return Event.NONE;
            }
            case PAW ->
            {
                if (ticks >= PAW_TICKS)
                {
                    phase = Phase.RUN;
                    ticks = 0;
                    speed = RUN_SPEED;
                    return Event.RUN;
                }
                return Event.NONE;
            }
            case RUN, BRAKE ->
            {
                if (blocked)
                    return strike();
                if (phase == Phase.RUN)
                {
                    if (ticks >= RUN_TICKS)
                    {
                        phase = Phase.BRAKE;
                        ticks = 0;
                    }
                    return Event.NONE;
                }
                speed = brake(speed, onIce);
                if (speed < STOP_SPEED)
                    return end(Event.STOPPED);
                return Event.NONE;
            }
            case STUN ->
            {
                if (ticks >= STUN_TICKS)
                    return end(Event.RECOVERED);
                return Event.NONE;
            }
        }
        return Event.NONE;
    }

    private Event strike()
    {
        if (speed < STUN_SPEED)
            return end(Event.STOPPED);
        phase = Phase.STUN;
        ticks = 0;
        speed = 0;
        return Event.STUNNED;
    }

    private Event end(Event event)
    {
        phase = Phase.ROAM;
        ticks = 0;
        speed = 0;
        cooldown = COOLDOWN_TICKS;
        return event;
    }

    public static double brake(double speed, boolean onIce)
    {
        return speed * (onIce ? ICE_GRIP : GROUND_GRIP);
    }

    /**
     * How far it slides from a speed until it stops, in blocks, on stone or on ice.
     */
    public static double slide(double speed, boolean onIce)
    {
        double distance = 0;
        while (speed >= STOP_SPEED)
        {
            speed = brake(speed, onIce);
            distance += speed;
        }
        return distance;
    }

    /**
     * The floor cells its breath reaches, as {x, z} offsets from the cell it stands in, nearest first: within {@link #BREATH_REACH} and
     * {@link #BREATH_HALF_ANGLE} of its facing, its own cell left out.
     */
    public static List<int[]> breath(float yaw)
    {
        var cells = new ArrayList<int[]>();
        for (int dx = -BREATH_REACH; dx <= BREATH_REACH; dx++)
        {
            for (int dz = -BREATH_REACH; dz <= BREATH_REACH; dz++)
            {
                if (dx == 0 && dz == 0 || dx * dx + dz * dz > BREATH_REACH * BREATH_REACH)
                    continue;
                if (isWithin(yaw, dx, dz, BREATH_HALF_ANGLE))
                    cells.add(new int[] { dx, dz });
            }
        }
        cells.sort(Comparator.comparingInt(cell -> cell[0] * cell[0] + cell[1] * cell[1]));
        return cells;
    }

    /** Whether a point this far off lies within this many degrees of the yaw's facing. */
    public static boolean isWithin(float yaw, double dx, double dz, double halfAngle)
    {
        double radians = Math.toRadians(yaw);
        double ahead = -Math.sin(radians) * dx + Math.cos(radians) * dz;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1e-6)
            return true;
        return ahead / length >= Math.cos(Math.toRadians(halfAngle));
    }

    /** The step along x and z its yaw runs, a block long. */
    public static double[] step(float yaw)
    {
        double radians = Math.toRadians(yaw);
        return new double[] { -Math.sin(radians), Math.cos(radians) };
    }

    /** The yaw facing from a point toward another. */
    public static float yawToward(double dx, double dz)
    {
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
    }
}
