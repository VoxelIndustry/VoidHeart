package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;

import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * Where each gull of a flock is at a time, from the perch it rested on, the perch it settles on and when it rose. At rest the birds pick over the ground
 * round their perch, each about a place of its own, hopping a little now and then and pecking. Startled, they burst up, wheel high over the perch a
 * while, gather into a loose band, fly to the next perch and come down onto it. Every client works the same flight out from the same few numbers. Pure.
 */
public final class GullFlight
{
    /** Never risen. */
    public static final long NEVER = Long.MIN_VALUE / 4;

    /** How long a flock takes to rise, how long it wheels over its perch, how long it takes to gather into a band after, and to come down at the end. */
    public static final int    RISE   = 30;
    public static final int    WHEEL  = 400;
    public static final int    GATHER = 40;
    public static final int    LAND   = 50;
    /** How fast the band flies between perches, in blocks a tick, and how high over its perch a flock wheels. */
    public static final double SPEED  = 0.45;
    public static final double HEIGHT = 14;
    /** How far round its perch a bird rests at most, and how far about its own place it hops. */
    public static final double REST    = 3;
    static final double        SHUFFLE = 1.2;
    /** How wide the birds wheel, how far apart in height, and how long a lap takes. */
    static final double WHEEL_LEAST  = 5;
    static final double WHEEL_SPREAD = 5;
    static final double WHEEL_RISE   = 3;
    static final int    LAP          = 160;
    /** How far a bird bobs while wheeling, and over how long. */
    static final double BOB          = 0.8;
    static final int    BOB_EVERY    = 90;
    /** How loosely the band keeps together flying, across and in height. */
    static final double BAND         = 3;
    static final double BAND_HIGH    = 1.2;
    /** How far a wheeling bird banks into its turn, in degrees, and how steeply it may climb or dive. */
    static final float  BANK         = 22;
    static final float  STEEPEST     = 35;
    /** A rest's turns: how long each lasts at least, and how much longer at most, the hop starting it and how high it goes, and how long a peck takes. */
    static final int    TURN_LEAST   = 40;
    static final int    TURN_SPREAD  = 60;
    static final int    HOP          = 8;
    static final double HOP_HIGH     = 0.45;
    static final int    PECK         = 14;
    static final double PECKING      = 0.65;
    /** How far a resting bird's heading strays from its last hop's, in degrees. */
    static final float  STRAY        = 60;
    /** The wings: half spread on a hop, beating hard rising, beating and gliding in flight, and how long each beat and spell lasts. */
    static final float  HOP_WINGS    = 35;
    static final float  RISE_WINGS   = 20;
    static final float  RISE_BEAT    = 50;
    static final int    RISE_EVERY   = 5;
    static final float  FLY_WINGS    = 12;
    static final float  FLY_BEAT     = 35;
    static final int    FLY_EVERY    = 9;
    static final int    SPELL        = 70;
    /** How long before it lands a bird raises its wings to settle, and how high. */
    static final int    FLARE        = 15;
    static final float  FLARE_WINGS  = 55;

    private static final long SALT = 0x6A11_F11EL;

    private GullFlight()
    {
    }

    /**
     * A flock's flight: its seed and birds, the perch it rested on and the one it settles on, the same while it never rose, when it rose and when it came
     * to rest on the first.
     */
    public record Flight(long seed, int birds, int fromX, int fromY, int fromZ, int toX, int toY, int toZ, long roseAt, long restSince)
    {
        /** A flock resting on a perch since a time, never risen from it. */
        public static Flight resting(long seed, int birds, int x, int y, int z, long since)
        {
            return new Flight(seed, birds, x, y, z, x, y, z, NEVER, since);
        }

        /** This flock risen from where it rests now, to settle on another perch. */
        public Flight rise(long now, int x, int y, int z)
        {
            return new Flight(seed, birds, toX, toY, toZ, x, y, z, now, landed());
        }

        /** How long it flies from its first perch to its second, once done wheeling. */
        public int travel()
        {
            return Math.max(GATHER + LAND, (int) Math.ceil(Math.hypot(toX - fromX, toZ - fromZ) / SPEED));
        }

        /** When it came, or comes, to rest on its second perch. */
        public long landed()
        {
            return roseAt == NEVER ? restSince : roseAt + RISE + WHEEL + travel();
        }

        /** Whether it rests at a time, on either perch. */
        public boolean resting(double now)
        {
            return now < roseAt || now >= landed();
        }
    }

    /**
     * A bird's place and bearing: where its feet are, its yaw (0 toward +z) and pitch (down positive) and roll (its right wing down positive), in
     * degrees, how far its wings are raised from level, whether they are folded along its back instead, how far its head is down pecking, and whether it
     * stands on the ground.
     */
    public record Pose(double x, double y, double z, float yaw, float pitch, float roll, float wings, boolean folded, float peck, boolean grounded)
    {
    }

    /**
     * Where a bird of a flock is at a time.
     *
     * @param ground the height a bird's feet stand at on a column, or {@link ShoresTerrain#NONE} where it isn't known, when the perch's own is taken
     */
    public static Pose at(Flight flight, int bird, double now, IntBinaryOperator ground)
    {
        if (now < flight.roseAt())
            return resting(flight, false, bird, now - flight.restSince(), ground);
        long landed = flight.landed();
        if (now >= landed)
            return resting(flight, true, bird, now - landed, ground);
        double age = now - flight.roseAt();
        double[] here = flying(flight, bird, age, ground);
        double[] before = flying(flight, bird, Math.max(0, age - 0.5), ground);
        double[] after = flying(flight, bird, age + 0.5, ground);
        double dx = after[0] - before[0], dy = after[1] - before[1], dz = after[2] - before[2];
        double flat = Math.hypot(dx, dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = Math.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.max(flat, 1e-4))), -STEEPEST, STEEPEST);
        // Banking into the turn while it wheels, levelling out as it gathers
        double travelling = age - RISE - WHEEL;
        float bank = age < RISE ? (float) (age / RISE) : travelling < 0 ? 1 : (float) Math.max(0, 1 - travelling / GATHER);
        return new Pose(here[0], here[1], here[2], yaw, pitch, BANK * bank, wings(flight, bird, age), false, 0, false);
    }

    /** A bird resting on one of its flock's perches, a time after it settled there. */
    private static Pose resting(Flight flight, boolean second, int bird, double age, IntBinaryOperator ground)
    {
        long seed = flight.seed();
        int length = TURN_LEAST + (int) (unit(seed, bird, 4) * TURN_SPREAD);
        double t = age + unit(seed, bird, 5) * length;
        long turn = (long) Math.floor(t / length);
        double within = t - turn * length;
        double[] spot = spot(flight, second, bird, turn, ground);
        double[] last = spot(flight, second, bird, turn - 1, ground);
        float hopYaw = (float) Math.toDegrees(Math.atan2(-(spot[0] - last[0]), spot[2] - last[2]));
        if (within < HOP && turn != 0)
        {
            double share = within / HOP;
            double y = last[1] + (spot[1] - last[1]) * share + HOP_HIGH * 4 * share * (1 - share);
            return new Pose(last[0] + (spot[0] - last[0]) * share, y, last[2] + (spot[2] - last[2]) * share, hopYaw, 0, 0, HOP_WINGS, false, 0, false);
        }
        long bits = DaedalusHash.mix(seed, bird, turn, SALT);
        float yaw = hopYaw + (float) ((unit(bits) - 0.5) * STRAY);
        float peck = 0;
        if (unit(DaedalusHash.mix(bits)) < PECKING)
            peck = (float) Math.clamp(Math.sin(2 * Math.PI * (within - HOP) / PECK) * 1.5 - 0.5, 0, 1);
        return new Pose(spot[0], spot[1], spot[2], yaw, 0, 0, 0, true, peck, true);
    }

    /** Where a bird stands for one turn of its rest on a perch: about a place of its own round it, on the ground there. */
    private static double[] spot(Flight flight, boolean second, int bird, long turn, IntBinaryOperator ground)
    {
        long seed = flight.seed();
        int perchX = second ? flight.toX() : flight.fromX(), perchY = second ? flight.toY() : flight.fromY(), perchZ = second ? flight.toZ() : flight.fromZ();
        double angle = 2 * Math.PI * unit(seed, bird, 1);
        double reach = (REST - SHUFFLE) * Math.sqrt(unit(seed, bird, 2));
        long bits = DaedalusHash.mix(seed, bird, turn, SALT ^ 0x5A);
        double x = perchX + 0.5 + Math.cos(angle) * reach + SHUFFLE * (2 * unit(bits) - 1);
        double z = perchZ + 0.5 + Math.sin(angle) * reach + SHUFFLE * (2 * unit(DaedalusHash.mix(bits)) - 1);
        int feet = ground.applyAsInt((int) Math.floor(x), (int) Math.floor(z));
        return new double[] { x, feet == NONE ? perchY : feet, z };
    }

    /** Where a bird is a time after its flock rose. */
    private static double[] flying(Flight flight, int bird, double age, IntBinaryOperator ground)
    {
        if (age < RISE)
        {
            var start = resting(flight, false, bird, flight.roseAt() - flight.restSince(), ground);
            double[] top = wheeling(flight, bird, 0);
            double share = age / RISE;
            double across = share * share;
            double up = 1 - (1 - share) * (1 - share);
            return new double[] { start.x() + (top[0] - start.x()) * across, start.y() + (top[1] - start.y()) * up, start.z() + (top[2] - start.z()) * across };
        }
        if (age < RISE + WHEEL)
            return wheeling(flight, bird, age - RISE);
        double travelling = age - RISE - WHEEL;
        int travel = flight.travel();
        double[] at = band(flight, bird, travelling, travel);
        if (travelling < GATHER)
            at = lerp(wheeling(flight, bird, travelling + WHEEL), at, smooth(travelling / GATHER));
        if (travelling > travel - LAND)
        {
            var down = resting(flight, true, bird, 0, ground);
            at = lerp(at, new double[] { down.x(), down.y(), down.z() }, smooth((travelling - (travel - LAND)) / LAND));
        }
        return at;
    }

    /** Where a bird wheels over its flock's first perch, a time into the wheel. */
    private static double[] wheeling(Flight flight, int bird, double age)
    {
        long seed = flight.seed();
        double radius = WHEEL_LEAST + unit(seed, bird, 6) * WHEEL_SPREAD;
        double angle = 2 * Math.PI * (unit(seed, bird, 7) + age / LAP * (0.85 + 0.3 * unit(seed, bird, 8)));
        double y = flight.fromY() + HEIGHT + (unit(seed, bird, 9) - 0.5) * 2 * WHEEL_RISE + BOB * Math.sin(2 * Math.PI * (age / BOB_EVERY + unit(seed, bird, 10)));
        return new double[] { flight.fromX() + 0.5 + Math.cos(angle) * radius, y, flight.fromZ() + 0.5 + Math.sin(angle) * radius };
    }

    /** Where a bird flies in its flock's band, a time into the flight between perches. */
    private static double[] band(Flight flight, int bird, double age, int travel)
    {
        long seed = flight.seed();
        double share = smooth(Math.clamp(age / travel, 0, 1));
        double x = flight.fromX() + (flight.toX() - flight.fromX()) * share + 0.5 + (unit(seed, bird, 11) - 0.5) * 2 * BAND;
        double y = flight.fromY() + (flight.toY() - flight.fromY()) * share + HEIGHT + (unit(seed, bird, 12) - 0.5) * 2 * BAND_HIGH;
        double z = flight.fromZ() + (flight.toZ() - flight.fromZ()) * share + 0.5 + (unit(seed, bird, 13) - 0.5) * 2 * BAND;
        return new double[] { x, y, z };
    }

    /** How far a flying bird's wings are raised a time after its flock rose: beating hard as it rises, then beating in spells and gliding between. */
    private static float wings(Flight flight, int bird, double age)
    {
        long seed = flight.seed();
        double phase = 2 * Math.PI * unit(seed, bird, 14);
        if (age < RISE)
            return RISE_WINGS + RISE_BEAT * (float) Math.sin(2 * Math.PI * age / RISE_EVERY + phase);
        double left = flight.landed() - flight.roseAt() - age;
        if (left < FLARE)
            return FLARE_WINGS * (float) smooth(1 - left / FLARE);
        double spell = Math.sin(2 * Math.PI * (age / SPELL + unit(seed, bird, 15)));
        float beating = (float) Math.clamp((spell + 0.2) * 3, 0, 1);
        return FLY_WINGS + FLY_BEAT * beating * (float) Math.sin(2 * Math.PI * age / FLY_EVERY + phase);
    }

    private static double[] lerp(double[] from, double[] to, double share)
    {
        return new double[] { from[0] + (to[0] - from[0]) * share, from[1] + (to[1] - from[1]) * share, from[2] + (to[2] - from[2]) * share };
    }

    private static double smooth(double share)
    {
        double clamped = Math.clamp(share, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    private static double unit(long seed, int bird, int salt)
    {
        return unit(DaedalusHash.mix(seed, bird, salt, SALT));
    }

    private static double unit(long bits)
    {
        return (bits >>> 11) * 0x1.0p-53;
    }
}
