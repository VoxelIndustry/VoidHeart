package net.voxelindustry.voidheart.common.content.palatine.mask;

import java.util.Locale;

/** The masks the keepers of the palatine halls leave, one of each kind to everyone who fought it. Their order is saved. */
public enum KeeperMask
{
    PALLBEARER,
    VERGER,
    NIGHTJAR,
    GISANT,
    HANDMAIDEN;

    /** Its keeper's name. */
    public String keeper()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Its item's name. */
    public String id()
    {
        return keeper() + "s_mask";
    }

    int bit()
    {
        return 1 << ordinal();
    }
}
