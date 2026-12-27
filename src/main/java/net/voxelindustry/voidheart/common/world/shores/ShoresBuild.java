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
    CAMP,
    /** A block of the transport wrecked in the sealed dominion or of its crater's floor, which the wreck itself says the block of. */
    TRANSPORT,
    /** A link of a mooring's chain, which the chain itself says the shape of. */
    CHAIN,
    /** A block of a world moored offshore, which the world itself says the block of. */
    MOORED,
    /** The trodden ash of a drove road. */
    TRACK,
    /** A half of a sarcophagus in a tomb's niche, which the tomb itself says the half and facing of. */
    SARCOPHAGUS,
    /** A block of one of a mark's menhirs, which the mark itself says the face and look of. */
    MENHIR,
    /** The dry crust of a tarn's hollow, where the black blood fills it while the Weeping falls. */
    CRUST,
    /** A mark's pale urn, holding a little of its pilgrim's. */
    URN,
    /** A carved piece of one of the Ferryman's barques, the stair into its hold or a stone oar, which the barque itself says the shape and facing of. */
    BARQUE,
    /** A piece of one of the Lamplighter's lamp-posts, its shaft, the shaft's head or its lamp, which the avenue itself says. */
    AVENUE,
    /** A course of one of the Tallyman's stelae or its ledger stone, which the field itself says the piece, face and notches of. */
    STELA,
    /** A block of one of the Almoner's alms tables or a bowl on it, which the shrine itself says the piece and facing of. */
    ALMS,
    /** A step of one of the Thurifer's censer courts' stairs, its censer or the censer's chain, which the court itself says. */
    CENSER,
    /** A step up onto one of the Precentor's bell frames, its bell or its rope, which the frame itself says. */
    BELL,
    /** A border hold's toll box or an upturned stair at its gate's arch, which the hold itself says. */
    HOLD,
    /** A cairn or stake of the atelier's maker's survey, which the survey itself says. */
    SURVEY,
    /** A block of one of the automatons felled in the sealed throne's citadel or on its way, which the citadel itself says the part of. */
    FELLED,
    /** Ashlar cracked where one of them was driven into a wall, which the citadel itself says the place in the cracks of. */
    CRACKED,
    /** A bundle of allicium hung in a tomb's chamber, which the tomb itself says the size of. */
    ALLICIUM,
    /** The dark glass closing a throne hall's lancets. */
    GLASS,
    /** A block of one of the windows by a throne showing its pilgrim, which the citadel itself says the window of. */
    WINDOW;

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
