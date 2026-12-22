package net.voxelindustry.voidheart.common.content.glebe;

import org.jspecify.annotations.Nullable;

/**
 * What one head of an Armed strain does when it strikes: how far its habit lets it reach, and what its temper does to whoever it finds there. A great
 * plant's strikes harder and further. Bosses take little harm and are never held or devoured. Pure, and unit tested.
 */
public record HeadStrike(Allele habit, Allele temper, boolean great)
{
    /** The strike of a strain's head, or null for a strain that isn't Armed. */
    public static @Nullable HeadStrike of(Genome genome, boolean great)
    {
        if (genome.expressed(Locus.YIELD) != Allele.ARMED)
            return null;
        return new HeadStrike(genome.expressed(Locus.HABIT), genome.expressed(Locus.TEMPER), great);
    }

    private static double baseReach(Allele habit)
    {
        return switch (habit.kind())
        {
            case STALK -> GlebeBalance.STALK_STRIKE_REACH;
            case CREEPER -> GlebeBalance.CREEPER_STRIKE_REACH;
            case CANOPY -> GlebeBalance.CANOPY_STRIKE_REACH;
            case ROOT -> GlebeBalance.ROOT_STRIKE_REACH;
            default -> GlebeBalance.CARPET_STRIKE_REACH;
        };
    }

    /** How far it reaches: a stalk or creeper from its head to the middle of its target, the others from the sides of their cell. */
    public double reach()
    {
        return baseReach(habit) * (great ? GlebeBalance.GREAT_REACH : 1);
    }

    /** How far under its cell it reaches, for a canopy's falling pod. */
    public double drop()
    {
        return habit == Allele.CANOPY ? GlebeBalance.CANOPY_DROP * (great ? GlebeBalance.GREAT_REACH : 1) : 0;
    }

    /** How many ticks after its head lets go it lands on a target this far off. A root's thicket lands on whoever touches it instead. */
    public int landsAfter(double distance)
    {
        return switch (habit.kind())
        {
            case STALK -> Math.clamp((int) Math.ceil(distance / reach() * GlebeBalance.STALK_STRIKE_TICKS), 1, GlebeBalance.STALK_STRIKE_TICKS);
            case CREEPER -> GlebeBalance.CREEPER_STRIKE_TICKS;
            case CANOPY -> GlebeBalance.CANOPY_STRIKE_TICKS;
            case ROOT -> 0;
            default -> GlebeBalance.CARPET_STRIKE_TICKS;
        };
    }

    /** Whether it gives health back to its planter's side rather than harming their foes. */
    public boolean mends()
    {
        return temper == Allele.NOURISHING;
    }

    /** Whether its head seeks its planter's wounded. A root's thicket rises before foes whatever its temper, and mends whoever passes through it. */
    public boolean seeksWounded()
    {
        return mends() && habit != Allele.ROOT;
    }

    /** Whether it strikes everything in its reach at once, as a canopy's pod bursts, rather than one creature. */
    public boolean bursts()
    {
        return habit == Allele.CANOPY;
    }

    /** The health it gives back to an ally. */
    public float mend()
    {
        return mends() ? GlebeBalance.STRIKE_MEND * strength() : 0;
    }

    /** The harm it deals, before armour. */
    public float harm(boolean boss)
    {
        float base = switch (temper.kind())
        {
            case THORNED -> GlebeBalance.STRIKE_THORNED;
            case HUNGRY -> GlebeBalance.STRIKE_HUNGRY;
            case null, default -> 0;
        };
        return base * strength() * (boss ? GlebeBalance.STRIKE_BOSS_SHARE : 1);
    }

    /** How long it roots its target. */
    public int rootTicks(boolean boss)
    {
        return temper == Allele.SNARING && !boss ? Math.round(GlebeBalance.STRIKE_ROOT_TICKS * strength()) : 0;
    }

    /** How long it slows and weakens its target. */
    public int lullTicks()
    {
        return temper == Allele.SOPORIFIC ? Math.round(GlebeBalance.STRIKE_LULL_TICKS * strength()) : 0;
    }

    /** How hard it throws its target back. */
    public double push()
    {
        return temper == Allele.INERT ? GlebeBalance.STRIKE_PUSH * strength() : 0;
    }

    /** Whether a foe left with this much health after the strike is devoured. */
    public boolean devours(float health, float most, boolean boss)
    {
        return temper == Allele.HUNGRY && !boss && health < most * GlebeBalance.DEVOUR_BELOW;
    }

    private float strength()
    {
        return great ? GlebeBalance.GREAT_STRENGTH : 1;
    }
}
