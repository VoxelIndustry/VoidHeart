package net.voxelindustry.voidheart.common.content.conquest.world;

import java.util.Set;

public enum People
{
    FEUDAL(0.18, 3, Set.of()),
    WILDS(0.24, 0, Set.of(Strength.HIGH_WALLS)),
    MACHINES(0.07, 5, Set.of(Strength.HEALERS, Strength.HIGH_WALLS)),
    HOLY(0.18, 2, Set.of(Strength.HEALERS)),
    GIANTS(0.16, 0, Set.of(Strength.HIGH_WALLS, Strength.GREAT_NUMBERS));

    private final double        settledShare;
    private final int           middlingCities;
    private final Set<Strength> never;

    People(double settledShare, int middlingCities, Set<Strength> never)
    {
        this.settledShare = settledShare;
        this.middlingCities = middlingCities;
        this.never = never;
    }

    /** Whether this strength would add anything to what they already do. */
    public boolean mayHave(Strength strength)
    {
        return !never.contains(strength);
    }

    public int settlements(WorldSize size)
    {
        return (int) Math.round(settledShare * size.territories);
    }

    public int cities(WorldSize size)
    {
        return (int) Math.round((double) middlingCities * size.territories / WorldSize.MIDDLING.territories);
    }

    public boolean builds()
    {
        return this != WILDS && this != GIANTS;
    }
}
