package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What a cell's temper does to a creature touching it, pure so that it is unit tested. Thorned punishes crossing and Hungry punishes standing, Snaring keeps
 * a foe in either and Soporific covers whoever stands behind it. A ripe cell does more than one only grown. A boss shrugs off most of the harm, and is
 * neither slowed nor dulled.
 */
public record TemperTouch(Allele temper, boolean ripe, boolean boss)
{
    /** The touch of what is no cell, a cloud of spores or a graft on a creature's back: a grown cell's. */
    public static TemperTouch grown(Allele temper, boolean boss)
    {
        return new TemperTouch(temper, false, boss);
    }

    /** What it takes from a foe at each prick as it moves, through armour. */
    public float prick()
    {
        return temper == Allele.THORNED ? harm(ripe ? GlebeBalance.THORN_PRICK_RIPE : GlebeBalance.THORN_PRICK) : 0;
    }

    /** What it takes from a foe at each gnawing, moving or not, through armour. */
    public float gnaw()
    {
        return temper == Allele.HUNGRY && ripe ? harm(GlebeBalance.GNAW) : 0;
    }

    /** The level of slowness it lays on a foe, one or more, or none at zero. */
    public int slowness()
    {
        if (boss)
            return 0;
        return switch (temper.kind())
        {
            case SNARING -> ripe ? 3 : 2;
            case SOPORIFIC -> 1;
            case null, default -> 0;
        };
    }

    public boolean weakens()
    {
        return temper == Allele.SOPORIFIC && !boss;
    }

    /** Whether it dulls a foe's sight. */
    public boolean drowses()
    {
        return temper == Allele.SOPORIFIC && ripe && !boss;
    }

    public boolean starves()
    {
        return temper == Allele.HUNGRY;
    }

    /** Whether it mends the planter's side. */
    public boolean mends()
    {
        return temper == Allele.NOURISHING;
    }

    private float harm(float whole)
    {
        return boss ? whole * GlebeBalance.STRIKE_BOSS_SHARE : whole;
    }
}
