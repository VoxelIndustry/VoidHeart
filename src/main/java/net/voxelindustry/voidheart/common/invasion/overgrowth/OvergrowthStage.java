package net.voxelindustry.voidheart.common.invasion.overgrowth;

import java.util.Locale;

/** How far along an overgrowth is, by the kinds it has taken, and how far it reaches then, in blocks. */
public enum OvergrowthStage
{
    BLOOM(0, 24),
    NURSERY(3, 48),
    ORCHARD(6, 72),
    CHOIR(9, 96),
    EDEN(12, 128);

    public final int kinds, reach;

    OvergrowthStage(int kinds, int reach)
    {
        this.kinds = kinds;
        this.reach = reach;
    }

    public static OvergrowthStage of(int kinds)
    {
        var stage = BLOOM;
        for (var next : values())
            if (kinds >= next.kinds)
                stage = next;
        return stage;
    }

    public String key()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
