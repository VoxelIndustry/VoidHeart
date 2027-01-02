package net.voxelindustry.voidheart.common.content.conquest.war;

final class Rank
{
    final Troop troop;
    final int   mustered;
    /** The health of all its bodies, spent a body at a time. */
    double      pool;
    double      hurt;
    double      healed;

    Rank(Troop troop, int count)
    {
        this.troop = troop;
        this.mustered = count;
        this.pool = count * troop.health();
    }

    int count()
    {
        return (int) Math.ceil(pool / troop.health() - 1e-9);
    }

    double wounds()
    {
        return count() * troop.health() - pool;
    }

    void mend(double health)
    {
        pool += Math.min(wounds(), Math.max(0, health));
    }
}
