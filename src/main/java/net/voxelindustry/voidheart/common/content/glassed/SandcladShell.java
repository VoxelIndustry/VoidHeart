package net.voxelindustry.voidheart.common.content.glassed;

/**
 * The Sandclad's coat of packed sand over its glass skeleton, as plates it sheds and gathers back. Clad, it is slow and armoured and its weight breaks
 * brittle glass; stripped bare, it is fast and lunging but takes double damage, and stays bare until it has gathered its whole coat back, so it must
 * stand a while in sand to recover. Pure, so its rules are unit tested.
 */
public final class SandcladShell
{
    /** Plates of sand in a whole coat: one is shed for every blow that lands. */
    public static final int PLATES = 8;
    /** Plates a heavy landing knocks loose while clad. */
    public static final int LANDING_SHED = 2;
    /** A drop of at least this far, clad, lands heavily: it sheds and is stunned. */
    public static final double HEAVY_DROP = 0.9;
    public static final int STUN_TICKS = 30;

    /** Ticks to gather one plate: fastest under a pouring sandfall, slower in sinking sand, slowest on a dune. */
    public static final int SANDFALL_TICKS = 3;
    public static final int SINKING_TICKS = 6;
    public static final int DUNE_TICKS = 15;

    public static final float BARE_DAMAGE_FACTOR = 2;
    public static final double CLAD_ARMOR = 12;
    public static final double CLAD_SPEED = 0.17;
    public static final double BARE_SPEED = 0.33;

    // The sweep, clad: a wide arc of its arm that throws sand in the face
    public static final double SWEEP_REACH = 3.2;
    public static final double SWEEP_ARC_DEGREES = 120;
    public static final int SWEEP_WINDUP = 12;
    public static final int SWEEP_TICKS = 24;
    public static final int SWEEP_COOLDOWN = 30;
    public static final float SWEEP_DAMAGE = 9;
    public static final int SWEEP_BLIND_TICKS = 30;

    // The lunge, bare: a leap at its foe from a few blocks off
    public static final double LUNGE_MIN = 3;
    public static final double LUNGE_MAX = 7;
    public static final int LUNGE_WINDUP = 6;
    /** Ticks a lunge lasts at most, in the air and landing. */
    public static final int LUNGE_TICKS = 24;
    public static final int LUNGE_COOLDOWN = 50;
    public static final float LUNGE_DAMAGE = 7;
    public static final double LUNGE_SPEED_PER_BLOCK = 0.17;
    public static final double LUNGE_MAX_SPEED = 1.2;
    public static final double LUNGE_LIFT = 0.42;

    /** Where it gathers sand back, by how fast. */
    public enum Source
    {
        NONE(0),
        DUNE(DUNE_TICKS),
        SINKING(SINKING_TICKS),
        SANDFALL(SANDFALL_TICKS);

        public final int ticksPerPlate;

        Source(int ticksPerPlate)
        {
            this.ticksPerPlate = ticksPerPlate;
        }
    }

    private int plates;
    private boolean bare;
    private int gathered;

    public SandcladShell()
    {
        this(PLATES, false);
    }

    public SandcladShell(int plates, boolean bare)
    {
        set(plates, bare);
    }

    /** Sets its coat outright, for loading and commands: no plates is always bare, and a whole coat never is. */
    public void set(int plates, boolean bare)
    {
        this.plates = Math.clamp(plates, 0, PLATES);
        this.bare = this.plates == 0 || bare && this.plates < PLATES;
        gathered = 0;
    }

    public int plates()
    {
        return plates;
    }

    public boolean isBare()
    {
        return bare;
    }

    /** A blow landed: one plate falls, and the last leaves it bare. @return the plates shed */
    public int struck()
    {
        return shed(1);
    }

    /** A drop it fell, clad: a heavy landing knocks plates loose. @return the plates shed, 0 for a light landing or when bare */
    public int landed(double drop)
    {
        if (bare || drop < HEAVY_DROP)
            return 0;
        return shed(LANDING_SHED);
    }

    /** Bare, a blow still knocks off what it has gathered back, and shakes loose the sand still settling. */
    private int shed(int count)
    {
        gathered = 0;
        int shed = Math.min(count, plates);
        plates -= shed;
        if (plates == 0)
            bare = true;
        return shed;
    }

    /**
     * A tick spent touching sand. A plate settles once enough ticks have gathered, and once the coat is whole again it is clad.
     *
     * @return whether a plate settled this tick
     */
    public boolean gather(Source source)
    {
        if (source == Source.NONE || plates >= PLATES)
        {
            gathered = 0;
            return false;
        }
        if (++gathered < source.ticksPerPlate)
            return false;
        gathered = 0;
        plates++;
        if (plates >= PLATES)
            bare = false;
        return true;
    }

    public float damageFactor()
    {
        return bare ? BARE_DAMAGE_FACTOR : 1;
    }

    /** Whether its weight breaks brittle glass under it at once: only clad. */
    public boolean breaksGlass()
    {
        return !bare;
    }

    /** The speed of a lunge at a foe this far off, along the ground. */
    public static double lungeSpeed(double distance)
    {
        return Math.min(LUNGE_MAX_SPEED, distance * LUNGE_SPEED_PER_BLOCK);
    }

    public static boolean canLunge(double distance)
    {
        return distance >= LUNGE_MIN && distance <= LUNGE_MAX;
    }

    /** Whether a foe at this offset from it, while it faces this yaw, is caught by its sweep. */
    public static boolean inSweep(double dx, double dz, float yawDegrees)
    {
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > SWEEP_REACH)
            return false;
        if (distance < 0.5)
            return true;
        double facingX = -Math.sin(Math.toRadians(yawDegrees));
        double facingZ = Math.cos(Math.toRadians(yawDegrees));
        double cos = (dx * facingX + dz * facingZ) / distance;
        return cos >= Math.cos(Math.toRadians(SWEEP_ARC_DEGREES / 2));
    }
}
