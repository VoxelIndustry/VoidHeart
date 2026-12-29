package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Allele;

/**
 * How many Espaliers an overgrowth keeps and how each of their arms fights by its strain's temper, pure so that it is unit tested. Places are told from the
 * foot of the trunk: along the plane it is grown in on x, up on y, and ahead of its flat side on z.
 */
public final class EspalierRules
{
    /** How long after one has grown the next may, and after a try that found no three Changelings or no place, in ticks. */
    static final int RESTS = 6000, AGAIN = 200;
    /** How far apart the three may stand for it, and how long they are waited for, in ticks. */
    static final double GATHERS = 24;
    static final int    GATHERS_TICKS = 600;

    /** How long an arm draws back before its blow, how far into that it settles where that lands, and how long after letting go it does, in ticks. */
    public static final int WIND_UP = 15, SETTLES = 9, LANDS = 4;
    /** How long an arm then lies where it struck, in reach, and how long it takes to lift again. */
    public static final int STAYS = 14, RETURNS = 12;
    /** How long an arm rests after a blow, and the whole tree between two of its arms' blows. */
    static final int ARM_RESTS = 40, SPACED = 18;

    /** How long a beaten arm hangs within a sickle's reach, and with how much of its health its host is lifted again. */
    public static final int   DROOPS = 300;
    public static final float LIFTS_AT = 0.5F;

    /** How often a Nourishing arm mends the other two, in ticks, and by how much. */
    static final int   MENDS_EVERY = 40;
    static final float MENDS = 4;

    /** How far to either side of its flat front something may stand for an arm to reach it, how far off its plane for one to run out along that, and how far. */
    private static final double BESIDE = 1.8, IN_PLANE = 1.2, RUNS_OUT = 4.2;
    /** How far below and over its foot it strikes, and how far over or under where an arm lands that still tells. */
    private static final double UNDER = 1.6, OVER = 3.6, TALL = 1.9;
    /** The nearest and the furthest ahead an arm is brought down, and the furthest aside and the highest. */
    private static final double NEAREST = 1.3, FURTHEST = 2.7, ASIDE = 1.6, HIGHEST = 2.8, LOWEST = 0.15;
    /** How far a blow that sweeps the whole front runs to either side. */
    private static final double SWEEPS = 2.9;

    /**
     * An arm's blow.
     *
     * @param reach how far ahead of the trunk a foe may stand for it
     * @param wide  how far round where it lands it tells
     * @param hurls how hard whoever it strikes is thrown
     */
    public record Blow(float harm, double reach, double wide, double hurls, boolean sweeps)
    {
    }

    private static final Blow THORNED = new Blow(8, 3.4, 1.2, 1.1, true), SNARING = new Blow(5, 7.5, 1.3, 0, false), SOPORIFIC = new Blow(5, 3.4, 1.6, 0.2, false),
            HUNGRY = new Blow(8, 3.4, 1.2, 0, false), NOURISHING = new Blow(4, 3, 1.2, 0.2, false), INERT = new Blow(11, 3.4, 1.5, 0.6, false);

    private EspalierRules()
    {
    }

    /** How many an overgrowth may have standing. */
    public static int most(OvergrowthStage stage)
    {
        return switch (stage)
        {
            case BLOOM, NURSERY -> 0;
            case ORCHARD -> 1;
            case CHOIR -> 2;
            case EDEN -> 3;
        };
    }

    public static Blow blow(Allele temper)
    {
        return switch (temper.kind())
        {
            case THORNED -> THORNED;
            case SNARING -> SNARING;
            case SOPORIFIC -> SOPORIFIC;
            case HUNGRY -> HUNGRY;
            case NOURISHING -> NOURISHING;
            case null, default -> INERT;
        };
    }

    /** What a blow takes from a foe: a Hungry arm devours the nearly dead as its Changelings do. */
    static float harm(Allele temper, float foeHealth, float foeMost)
    {
        float harm = blow(temper).harm;
        return temper == Allele.HUNGRY ? harm * ChangelingRules.blow(temper, foeHealth, foeMost) / ChangelingRules.blow(temper, foeMost, foeMost) : harm;
    }

    /** Whether an arm only mends while there are others for it to mend. */
    static boolean onlyMends(Allele temper, boolean alone)
    {
        return temper == Allele.NOURISHING && !alone;
    }

    /**
     * Whether an arm can draw back at a foe standing so: ahead of its flat side, or along its plane on that arm's own side, as in a gap, wherever a blow there
     * would tell. A Snaring one draws back at whoever is further ahead than it can strike too, since its runners are thrown to their feet.
     */
    public static boolean reaches(Blow blow, int side, double x, double y, double z)
    {
        return y >= -UNDER && y <= OVER && (ahead(blow, x, z) || aside(side, x, z) && tells(blow, aims(blow, side, x, y, z), x, y, z));
    }

    private static boolean ahead(Blow blow, double x, double z)
    {
        return z >= 0.5 && z <= blow.reach && Math.abs(x) <= Math.max(BESIDE, z * 0.5);
    }

    private static boolean aside(int side, double x, double z)
    {
        return side != 0 && Math.abs(z) <= IN_PLANE && x * side > 0 && x * side <= RUNS_OUT;
    }

    /** Where an arm is brought down on a foe standing so. */
    public static EspalierShape.Seat aims(Blow blow, int side, double x, double y, double z)
    {
        double high = Math.clamp(y + 0.1, LOWEST, HIGHEST);
        if (!ahead(blow, x, z) && aside(side, x, z))
            return new EspalierShape.Seat(side * Math.clamp(x * side, 2.2, 3.4), high, 0);
        return new EspalierShape.Seat(Math.clamp(x, -ASIDE, ASIDE), high, Math.clamp(z, NEAREST, FURTHEST));
    }

    /** Whether a blow brought down at a place tells on something standing so by then: whoever stepped away is missed. */
    public static boolean tells(Blow blow, EspalierShape.Seat aim, double x, double y, double z)
    {
        if (y < aim.y() - TALL || y > aim.y() + TALL)
            return false;
        if (blow.sweeps && aim.z() > 0)
            return z >= -0.3 && z <= blow.reach && Math.abs(x) <= SWEEPS;
        double dx = x - aim.x(), dz = z - aim.z();
        return dx * dx + dz * dz <= blow.wide * blow.wide;
    }
}
