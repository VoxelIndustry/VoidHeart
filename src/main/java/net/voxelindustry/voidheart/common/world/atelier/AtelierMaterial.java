package net.voxelindustry.voidheart.common.world.atelier;

/** What the atelier is built of, before blocks are chosen. Plans store the ordinal in a byte. */
public enum AtelierMaterial
{
    AIR,
    SHELL,
    ASHLAR,
    FLAGS,
    PLATE,
    STAR_FLOOR,
    /** The steam line under the star chart, which shows where a tile breaks. */
    STEAM_BED,
    PANEL,
    PIER,
    RIB,
    COFFER,
    /** The moulding that runs round the hall where its walls meet the dome. */
    CORNICE,
    RAILING,
    BAND,
    DOOR,
    /** A smaller door of tubes, shut on the hall during the fight and on the vault until the Mess falls. */
    TUBE_GATE,
    LOCK,
    PLINTH,
    /** Hidden in the dome's crown: what the Great Orrery is drawn from. */
    ORRERY_ANCHOR,
    /** The grass of the study's garden beds, where asphodels grow. */
    SOIL,
    /** The window over the vault's reward, set into its back wall. */
    WINDOW,
    /** The hollow behind that window, which an unseen light fills. */
    WINDOW_HOLLOW,
    STAIRS_NORTH,
    STAIRS_EAST,
    STAIRS_SOUTH,
    STAIRS_WEST;

    private static final AtelierMaterial[] VALUES = values();

    public static AtelierMaterial of(int ordinal)
    {
        return VALUES[ordinal];
    }

    public static AtelierMaterial stairs(int climbDirection)
    {
        return VALUES[STAIRS_NORTH.ordinal() + climbDirection];
    }

    public boolean isStairs()
    {
        return ordinal() >= STAIRS_NORTH.ordinal();
    }

    public int climbDirection()
    {
        return ordinal() - STAIRS_NORTH.ordinal();
    }
}
