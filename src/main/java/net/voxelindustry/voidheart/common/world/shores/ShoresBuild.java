package net.voxelindustry.voidheart.common.world.shores;

/**
 * What the pilgrims built on the coast is made of, before the chunk writer turns it into blocks. Plans store the ordinal in a byte.
 */
public enum ShoresBuild
{
    /** Leaves the land as it is. */
    EMPTY,
    AIR,
    /** Rock under a built floor, where nobody sees it. */
    FILL,
    ASHLAR,
    /** Ashlar black blood has run down from a rune over it. */
    BLED,
    /** The lowest stone the black blood reaches, where its run ends. */
    BLED_END,
    RUNE,
    FLAGSTONE,
    /** A stair climbing north, inland. */
    STAIR,
    /** A stair climbing south, toward the sea. */
    STAIR_SOUTH,
    NICHE_BASE,
    NICHE_SHAFT,
    NICHE_ARCH,
    /** The crucible on a kiln's hearth, where captives are made Taken. */
    KILN,
    /** A block of a wreck, which the wreck itself says the block of. */
    WRECK,
    /** One of the Lamplighter's lamps, lit, on the stand its hall raises for it. */
    LAMP,
    /** One of the Tallyman's tally stones, lit, on the stand its hall raises for it. */
    TALLY,
    /** The grille across the Precentor's gatehouse and the sealed throne's, down until someone who may pass comes to it. */
    GRILLE,
    /** The foot of the apparatus the sealed pilgrim hangs bound in, set on its throne's seat, which draws the rest. */
    APPARATUS,
    LECTERN,
    RELIEF,
    /** A block of the sealed dominion's camp, which the camp itself says the block of. */
    CAMP;

    private static final ShoresBuild[] VALUES = values();

    public static ShoresBuild of(int ordinal)
    {
        return VALUES[ordinal];
    }

    public boolean solid()
    {
        return this != EMPTY && this != AIR;
    }
}
