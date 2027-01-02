package net.voxelindustry.voidheart.common.content.conquest.war;

/** What a world learns to bring against an army that leans on one thing. */
public enum Lesson
{
    FIRE,
    HEXES,
    PICKS,
    SALT,
    NETS,
    PIKES,
    PAVISES;

    boolean answers(Troop troop)
    {
        return switch (this)
        {
            case FIRE -> troop.has(Trait.BURNS_EASILY);
            case HEXES -> troop.magicTaken() > 1;
            case PICKS -> troop.has(Trait.MENDS_ONLY_AT_LANDING) || troop.armour() >= WarBalance.HEAVY_ARMOUR;
            case SALT -> troop.has(Trait.PHASES);
            case NETS -> troop.has(Trait.FLIES);
            case PIKES -> troop.has(Trait.CHARGES);
            case PAVISES -> troop.shoots();
        };
    }
}
