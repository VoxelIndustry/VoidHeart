package net.voxelindustry.voidheart.common.world.underway;

/** What a generated position of the Underway is made of, before blocks are chosen. */
public enum UnderwayMaterial
{
    /** The ground nobody reaches. */
    ROCK,
    AIR,
    /** Concrete that cannot be broken: every wall, floor and ceiling against the rock. */
    SHELL,
    FLOOR,
    PLATFORM,
    BALLAST,
    STEEL,
    COLUMN,
    GRATING,
    STAIRS_NORTH,
    STAIRS_EAST,
    STAIRS_SOUTH,
    STAIRS_WEST,
    TRUNK_RAIL_X,
    TRUNK_RAIL_Z,
    FEEDER_RAIL_X,
    FEEDER_RAIL_Z,
    /** An armoured door a hand can open. */
    DOOR,
    /** A blast gate, which ends a sector. */
    GATE,
    EMBRASURE,
    LAMP,
    EMERGENCY_LAMP,
    RUBBLE,
    WATER,
    VOID,
    /** Armour painted with warning stripes, around what moves. Its band runs upright, or along x or z for the other two. */
    HAZARD,
    HAZARD_X,
    HAZARD_Z,
    /** A steel shutter over a doorway, which only rises on power. */
    SHUTTER,
    /** A tile of a temple's mosaic, whose picture the canvas keeps beside it. */
    MOSAIC,
    /** Where a tile of a mosaic fell, down to the bed it was set in. */
    MOSAIC_BED,
    /** A section's locker against a wall, which way it faces kept beside it as a prop's is. */
    LOCKER,
    /** A supply crate against a wall, facing as a locker does. */
    CRATE,
    /** A door holding back a flooded bay, which way it faces and which way its surge turns kept beside it as a prop's facing is. See {@link UnderwaySurge}. */
    SURGE_DOOR;

    private static final UnderwayMaterial[] VALUES = values();

    public static UnderwayMaterial of(int ordinal)
    {
        return VALUES[ordinal];
    }

    public boolean isHazard()
    {
        return this == HAZARD || this == HAZARD_X || this == HAZARD_Z;
    }

    public static UnderwayMaterial stairs(int climbDirection)
    {
        return VALUES[STAIRS_NORTH.ordinal() + climbDirection];
    }

    /** @return whether a player walks through it */
    public boolean isOpen()
    {
        return this == AIR || this == DOOR || this == SHUTTER || this == SURGE_DOOR || this == WATER || isRail();
    }

    /** @return whether it is something of an armed fort worth opening, which a block entity holds */
    public boolean isCache()
    {
        return this == LOCKER || this == CRATE;
    }

    public boolean isRail()
    {
        return this == TRUNK_RAIL_X || this == TRUNK_RAIL_Z || this == FEEDER_RAIL_X || this == FEEDER_RAIL_Z;
    }
}
