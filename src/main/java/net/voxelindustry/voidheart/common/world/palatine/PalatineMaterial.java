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
    /** A stele's script: columns of lit glyphs climbing it without end. */
    SCRIPT,
    /** The dark a door stands open onto when it leads somewhere far from it: whoever walks into it is there. */
    PASSAGE,
    /** The forge's fire, and the coals it burns on. */
    FIRE,
    COALS,
    STAIR_NORTH,
    STAIR_EAST,
    STAIR_SOUTH,
    STAIR_WEST,
    /** A narrow way's wicket, steel to look at, opening toward the way it faces for whoever carries a warp shard. */
    WICKET_NORTH,
    WICKET_EAST,
    WICKET_SOUTH,
    WICKET_WEST,
    /** The door a narrow way comes out of, steel to look at, opening only from the way it faces. */
    FALSE_NORTH,
    FALSE_EAST,
    FALSE_SOUTH,
    FALSE_WEST,
    /** The halls' stone where the machines broke it: cracked through, and burnt black by a lance. */
    CRACKED,
    SCORCHED,
    /** A strip, glyphs and a stele's script gone dark in a disruption pylon's field. */
    LIGHT_DEAD,
    GLYPH_DEAD,
    /** A machine's riveted plate, the same torn and burnt, the girders under it, the grilles of its vents and the dead glass of its eyes and core. */
    PLATE,
    PLATE_TORN,
    GIRDER,
    GRILLE,
    EYE,
    /** Plate split into treads. */
    WRECK_STAIR_NORTH,
    WRECK_STAIR_EAST,
    WRECK_STAIR_SOUTH,
    WRECK_STAIR_WEST;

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

    /** A tread of split plate climbing the way given. */
    public static PalatineMaterial wreckStair(int dx, int dz)
    {
        if (dx > 0)
            return WRECK_STAIR_EAST;
        if (dx < 0)
            return WRECK_STAIR_WEST;
        return dz > 0 ? WRECK_STAIR_SOUTH : WRECK_STAIR_NORTH;
    }

    /** What is left of it in a disruption pylon's field, where none of the halls' light runs. */
    public PalatineMaterial dead()
    {
        return switch (this)
        {
            case LIGHT -> LIGHT_DEAD;
            case GLYPH, SCRIPT -> GLYPH_DEAD;
            case CARVED -> CARVED_DARK;
            default -> this;
        };
    }

    /** Whether it is only there because machines fought there: broken stone, dead lights and what is left of them. */
    public boolean ruined()
    {
        return ordinal() >= CRACKED.ordinal();
    }

    /** A leaf that opens toward a way one step along {@code dx, dz}: a wicket, or the door the way comes out of. */
    public static PalatineMaterial leaf(boolean wicket, int dx, int dz)
    {
        if (dx > 0)
            return wicket ? WICKET_EAST : FALSE_EAST;
        if (dx < 0)
            return wicket ? WICKET_WEST : FALSE_WEST;
        if (dz > 0)
            return wicket ? WICKET_SOUTH : FALSE_SOUTH;
        return wicket ? WICKET_NORTH : FALSE_NORTH;
    }

    public boolean isLeaf()
    {
        return ordinal() >= WICKET_NORTH.ordinal() && ordinal() <= FALSE_WEST.ordinal();
    }

    public boolean isWicket()
    {
        return ordinal() >= WICKET_NORTH.ordinal() && ordinal() <= WICKET_WEST.ordinal();
    }

    public boolean isAir()
    {
        return this == AIR;
    }

    public boolean isStair()
    {
        return this == STAIR_NORTH || this == STAIR_EAST || this == STAIR_SOUTH || this == STAIR_WEST || ordinal() >= WRECK_STAIR_NORTH.ordinal();
    }

    /** Whether it stops sight. Glass is dark but seen through. */
    public boolean isOpaque()
    {
        return this != AIR && this != GLASS && this != FIRE;
    }

    /** Whether a player can stand on its top. */
    public boolean isGround()
    {
        return this != AIR && this != PASSAGE && this != FIRE;
    }
}
