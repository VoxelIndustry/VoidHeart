package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Allele;

/**
 * What a Changeling's strain has it do and how much it takes, pure so that it is unit tested. The host sets its body and its gait, the strain's temper how
 * it fights: Thorned charges, Snaring trails runners, Soporific sheds spores, Hungry devours the nearly dead, Nourishing mends the others and Inert only
 * strikes.
 */
public final class ChangelingRules
{
    /** How much hardier a host is while a strain holds it, as a multiple of its own health. */
    public static final float HARDIER = 3;

    /** The share of its health it kneels under, and the share a blow that would have killed it standing leaves it. */
    public static final float KNEELS_UNDER = 0.25F;
    public static final float SPARED_AT    = 0.15F;
    /** How long it stays down before it gets up again, and with how much of its health. */
    public static final int   KNEELS_TICKS = 300;
    public static final float RISES_AT     = 0.5F;
    /** How long after going down nothing can kill it, so that one flurry doesn't both fell and kill it. */
    public static final int   GRACE_TICKS  = 10;
    /** The share of its own health a host cut free wakes with, and how long the plant takes to wither off it. */
    public static final float WAKES_AT     = 0.5F;
    public static final int   FALL_TICKS   = 40;

    public static final double SIGHT         = 20;
    public static final double LOSES         = 32;
    /** How long it keeps after a foe it no longer sees. */
    public static final int    FORGETS_TICKS = 100;
    /** How near someone spared must be for it to lean toward them. */
    public static final double REGARDS       = 8;

    /** How long its bud draws back before a blow, and how long it rests after one. */
    public static final int    WIND_UP_TICKS = 10;
    public static final int    REST_TICKS    = 20;
    /** How far off its body a foe may stand for it to draw back, and for the blow to land still. */
    public static final double REACH         = 1.2;
    public static final double LANDS         = 1.7;

    public static final double CHARGES_FROM      = 4;
    public static final double CHARGES_TO        = 11;
    public static final int    CHARGE_TICKS      = 16;
    public static final double CHARGE_SPEED      = 0.55;
    public static final int    CHARGE_REST_TICKS = 60;

    private static final float BLOW   = 5;
    private static final float WEAKER = 4;
    private static final float CHARGE = 8;
    /** The share of its health under which a foe is devoured, how much harder that bites, and what a bite gives back of its harm. */
    private static final float DEVOURS_UNDER = 0.25F;
    private static final float DEVOURS       = 2.5F;
    private static final float FEEDS         = 0.5F;

    private static final int RUNNERS_EVERY = 40;
    private static final int SPORES_EVERY  = 60;
    private static final int MENDS_EVERY   = 40;
    public static final double MENDS_REACH = 8;
    public static final float  MENDS       = 3;

    private ChangelingRules()
    {
    }

    public static boolean kneels(float health, float most)
    {
        return health < most * KNEELS_UNDER;
    }

    /** What a blow takes from a foe: the strains that do something else besides strike more weakly. */
    public static float blow(Allele temper, float foeHealth, float foeMost)
    {
        return switch (temper.kind())
        {
            case SNARING, SOPORIFIC, NOURISHING -> WEAKER;
            case HUNGRY -> foeHealth < foeMost * DEVOURS_UNDER ? BLOW * DEVOURS : BLOW;
            case null, default -> BLOW;
        };
    }

    public static float charge()
    {
        return CHARGE;
    }

    /** What the harm of a blow gives back to it. */
    public static float feeds(Allele temper, float harm)
    {
        return temper == Allele.HUNGRY ? harm * FEEDS : 0;
    }

    /** Whether it starts a charge at a foe so far away, once rested. */
    public static boolean charges(Allele temper, double away)
    {
        return temper == Allele.THORNED && away >= CHARGES_FROM && away <= CHARGES_TO;
    }

    /** How often it lets its temper out round it, in ticks, or 0 for one that keeps it to its blows. */
    public static int shedsEvery(Allele temper)
    {
        return switch (temper.kind())
        {
            case SNARING -> RUNNERS_EVERY;
            case SOPORIFIC -> SPORES_EVERY;
            case NOURISHING -> MENDS_EVERY;
            case null, default -> 0;
        };
    }
}
