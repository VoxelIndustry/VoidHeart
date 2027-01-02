package net.voxelindustry.voidheart.common.content.conquest.factory;

import java.util.Locale;

public enum Lack
{
    ESSENCE,
    STUFF,
    WEAPON,
    ENERGY,
    /** No place is left in the ranks before the kiln, or somebody is still on the way out of it. */
    RANKS;

    public String key()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
