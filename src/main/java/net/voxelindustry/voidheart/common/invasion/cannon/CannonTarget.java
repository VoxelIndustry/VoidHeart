package net.voxelindustry.voidheart.common.invasion.cannon;

import java.util.Locale;

/**
 * What a Contravoid Cannon is set to fire on: a breach's sky tear, its tentacle's valves, or its ribs. Its owner cycles through them.
 */
public enum CannonTarget
{
    TEAR,
    VALVES,
    RIBS;

    private static final CannonTarget[] VALUES = values();

    public CannonTarget next()
    {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    public static CannonTarget byOrdinal(int ordinal)
    {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : TEAR;
    }

    public String key()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
