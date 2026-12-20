package net.voxelindustry.voidheart.common.content.works;

/**
 * The stations an Officiant can serve.
 */
public enum StationKind
{
    ALTAR,
    FORGE,
    TABLE,
    /** A Void Furnace, worked a batch at a time. */
    FURNACE,
    /** An athanor, its Officiant standing under the aspect intake. */
    ATHANOR,
    /** A stonecutter, cutting a batch of one stone at once. */
    STONECUTTER,
    /** A Trellis, its Officiant gathering fruit and sap from the ripe glebe cells within its reach. */
    GLEBE,
    /** A smithing table, upgrading one piece at once and keeping what the piece carries. */
    SMITHING;

    /**
     * @return whether a craft is over once laid out, its result going straight back, as at a crafting table, a stonecutter or a smithing table
     */
    public boolean isInstant()
    {
        return this == TABLE || this == STONECUTTER || this == GLEBE || this == SMITHING;
    }

    /**
     * @return whether the station takes as many crafts of one item as one stack holds at once, as a Void Furnace or a stonecutter does
     */
    public boolean isBatched()
    {
        return this == FURNACE || this == STONECUTTER;
    }
}
