package net.voxelindustry.voidheart.common.world.palatine;

/**
 * What a plan writes in each block, before the chunk writer turns it into block states. Stairs name the way they climb.
 */
public enum PalatineMaterial
{
    AIR,
    /** The dark stone of piers, walls and vaults, laid as ashlar. */
    STONE,
    /** The walking slab of a floor, terrace or bridge, its top a field of black mosaic. */
    DECK,
    GLASS,
    /** A strip of Night's green light set in stone. */
    LIGHT,
    /** Polished green stone, for inlays at the mouths and seats. */
    GREEN,
    /** An empty socket where a shard of Night sat. */
    SOCKET,
    /** The black glass shell of a conduit's tubes. */
    CONDUIT,
    /** Mosaic of dark slate, for a floor's borders and figures. */
    MOSAIC_SLATE,
    /** Mosaic of green, for a floor's borders and figures. */
    MOSAIC_GREEN,
    /** Stone carved with a raised band outlined by lit grooves, which joins the bands of its neighbours. */
    CARVED,
    /** Stone carved with one of the halls' glyphs, lit, in a frieze or a column. */
    GLYPH,
    /** Reeded stone, for pilasters, columns and the gorge of a cornice. */
    REEDED,
    /** Dark living metal, for jambs, rings and trims. */
    METAL,
    /** Stone carved with the same raised bands, its grooves dark: the light has not reached them. Joins lit bands as it joins its own. */
    CARVED_DARK,
    /** A fallen shard's black crystal, starred: what is left of a shard of the seat's power too large to carry. */
    SHARD,
    STAIR_NORTH,
    STAIR_EAST,
    STAIR_SOUTH,
    STAIR_WEST;

    private static final PalatineMaterial[] VALUES = values();

    public static PalatineMaterial of(int ordinal)
    {
        return VALUES[ordinal];
    }

    public static PalatineMaterial stair(int dx, int dz)
    {
        if (dx > 0)
            return STAIR_EAST;
        if (dx < 0)
            return STAIR_WEST;
        return dz > 0 ? STAIR_SOUTH : STAIR_NORTH;
    }

    public boolean isAir()
    {
        return this == AIR;
    }

    public boolean isStair()
    {
        return this == STAIR_NORTH || this == STAIR_EAST || this == STAIR_SOUTH || this == STAIR_WEST;
    }

    /** Whether it stops sight. Glass is dark but seen through. */
    public boolean isOpaque()
    {
        return this != AIR && this != GLASS;
    }

    /** Whether a player can stand on its top. */
    public boolean isGround()
    {
        return this != AIR;
    }
}
