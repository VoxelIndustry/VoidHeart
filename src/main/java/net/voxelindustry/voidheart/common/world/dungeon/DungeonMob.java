package net.voxelindustry.voidheart.common.world.dungeon;

/**
 * The mobs a dungeon can hold, without touching their entity types so that plans stay pure.
 * Clearance is in cells: how far it needs free to each side of its own, and how high.
 */
public enum DungeonMob
{
    VOID_SKELETON(Family.GENERIC, 1, 10, 0, 2, 1, false),
    VOID_GHOUL(Family.GENERIC, 1, 10, 0, 2, 1, false),
    WRAITH(Family.GENERIC, 2, 5, 0, 2, 1, false),
    WRAITH_SCARAB(Family.GENERIC, 2, 4, 0, 1, 2, true),
    // Rare, and a horse needs a clear square to take shape on
    WRAITH_BEAST(Family.GENERIC, 3, 2, 1, 2, 1, false),

    CRAB_SMALL(Family.PEST, 1, 8, 0, 1, 3, true),
    CRAB_MEDIUM(Family.PEST, 1, 8, 0, 1, 1, true),
    CRAB_LARGE(Family.PEST, 1, 3, 1, 2, 1, false),
    BARNACLE(Family.PEST, 1, 5, 0, 1, 1, true),

    FALLEN_NOVICE(Family.FALLEN, 1, 14, 0, 2, 1, false),
    FALLEN_ADEPT(Family.FALLEN, 3, 6, 0, 2, 1, false),
    FALLEN_ELDER(Family.FALLEN, 4, 3, 1, 3, 1, false),

    EYE_MAW(Family.EYE, 1, 5, 0, 1, 6, false, true),
    ARCANE_EYE(Family.EYE, 2, 14, 0, 1, 1, false, true),
    LARGE_EYE_MAW(Family.EYE, 3, 3, 1, 3, 1, false, true),

    // Marionettes make up about half of a Grand Theatre's mobs at every difficulty; Soldiers come as a line of three
    MARIONETTE_SOLDIER(Family.MARIONETTE, 1, 7, 0, 3, 3, false),
    MARIONETTE_DANCER(Family.MARIONETTE, 2, 10, 0, 2, 1, false),
    // Set down on the floor like the rest, it draws itself up to hang once it wakes
    MARIONETTE_JESTER(Family.MARIONETTE, 3, 5, 0, 3, 1, false),

    // Never drawn with the others: only the Palace's hazards set them up, against its walls and columns, facing into the room
    SENTINEL_STATUE(Family.SENTINEL, 1, 0, 0, 2, 1, false),

    // A Foundry's head mob, never drawn with the others: only its hazards stand one by a press, on top of the budget
    FOREMAN(Family.FOREMAN, 1, 0, 1, 3, 1, false),
    // A Palace's head mob, never drawn with the others: only its hazards stand one in a trapped room, on top of the budget
    SENESCHAL(Family.SENESCHAL, 1, 0, 0, 3, 1, false),
    // A Rime Bastion's head mob, never drawn with the others: only its hazards stand one in a wide hall, on top of the budget
    AUROCHS(Family.AUROCHS, 1, 0, 1, 2, 1, false),
    // The Salt Pits' head mob, never drawn with the others: only its hazards stand one in a pocket of firedamp, on top of the budget
    PENITENT(Family.PENITENT, 1, 0, 0, 2, 1, false),
    // The Glassed Wastes' head mob, never drawn with the others: only its dunes stand one on open ground near sand, on top of the budget
    SANDCLAD(Family.SANDCLAD, 1, 0, 0, 3, 1, false),
    // The Geode Reliquary's head mob, never drawn with the others: only its geodes stand one on open floor near clusters, on top of the budget
    PEACOCK(Family.PEACOCK, 1, 0, 1, 3, 1, false),
    // The Grand Theatre's head mob, never drawn with the others: only its theatres stand one in the wardrobe or by the stage, on top of the budget
    UNDERSTUDY(Family.UNDERSTUDY, 1, 0, 0, 3, 1, false),
    // A Cathedral's head mob, a Fallen never drawn with the others: only its hazards stand one among the choir, on top of the budget
    CANTOR(Family.FALLEN, 1, 0, 0, 3, 1, false),
    // The Void Temple's head mob, never drawn with the others: only its hazards set one adrift by its veins and phasing floor, on top of the budget
    UNDERTOW(Family.UNDERTOW, 1, 0, 0, 3, 1, false),
    // The Mycosis Hell's head mob, never drawn with the others: only its hazards stand one where it has room to sow, on top of the budget
    CAP_MOTHER(Family.CAP_MOTHER, 1, 0, 0, 3, 1, false),
    // The Still Depths' head mob, a chain of bells grown from one, never drawn with the others: only its reef sets one adrift high over the floor, on top of the budget
    COLONY(Family.COLONY, 1, 0, 0, 3, 1, false, true),
    // The Windward Monastery's head mob, never drawn with the others: only its hazards set one circling high over its terraces, on top of the budget
    LAMMERGEIER(Family.LAMMERGEIER, 1, 0, 1, 2, 1, false, true);

    public enum Family
    {
        GENERIC,
        PEST,
        FALLEN,
        EYE,
        MARIONETTE,
        SENTINEL,
        FOREMAN,
        SENESCHAL,
        AUROCHS,
        PENITENT,
        SANDCLAD,
        PEACOCK,
        UNDERSTUDY,
        UNDERTOW,
        CAP_MOTHER,
        COLONY,
        LAMMERGEIER;

        public boolean livesIn(DungeonTheme theme)
        {
            return switch (this)
            {
                case GENERIC -> theme != DungeonTheme.DEPTHS;
                case PEST -> theme == DungeonTheme.FOREST || theme == DungeonTheme.MYCOSIS || theme == DungeonTheme.DEPTHS || theme == DungeonTheme.GLASSED;
                case FALLEN -> theme == DungeonTheme.TEMPLE || theme == DungeonTheme.CATHEDRAL || theme == DungeonTheme.RIME || theme == DungeonTheme.MONASTERY;
                case EYE -> theme == DungeonTheme.DEPTHS || theme == DungeonTheme.SALT_PITS || theme == DungeonTheme.GEODE;
                case MARIONETTE -> theme == DungeonTheme.THEATRE;
                case SENTINEL -> theme == DungeonTheme.PALACE;
                case FOREMAN -> theme == DungeonTheme.FOUNDRY;
                case SENESCHAL -> theme == DungeonTheme.PALACE;
                case AUROCHS -> theme == DungeonTheme.RIME;
                case PENITENT -> theme == DungeonTheme.SALT_PITS;
                case SANDCLAD -> theme == DungeonTheme.GLASSED;
                case PEACOCK -> theme == DungeonTheme.GEODE;
                case UNDERSTUDY -> theme == DungeonTheme.THEATRE;
                case UNDERTOW -> theme == DungeonTheme.TEMPLE;
                case CAP_MOTHER -> theme == DungeonTheme.MYCOSIS;
                case COLONY -> theme == DungeonTheme.DEPTHS;
                case LAMMERGEIER -> theme == DungeonTheme.MONASTERY;
            };
        }
    }

    public final Family family;
    public final int minDifficulty;
    public final int weight;
    public final int halfWidth;
    public final int height;
    public final int groupSize;
    public final boolean clings;
    public final boolean flies;

    DungeonMob(Family family, int minDifficulty, int weight, int halfWidth, int height, int groupSize, boolean clings)
    {
        this(family, minDifficulty, weight, halfWidth, height, groupSize, clings, false);
    }

    DungeonMob(Family family, int minDifficulty, int weight, int halfWidth, int height, int groupSize, boolean clings, boolean flies)
    {
        this.family = family;
        this.minDifficulty = minDifficulty;
        this.weight = weight;
        this.halfWidth = halfWidth;
        this.height = height;
        this.groupSize = groupSize;
        this.clings = clings;
        this.flies = flies;
    }
}
