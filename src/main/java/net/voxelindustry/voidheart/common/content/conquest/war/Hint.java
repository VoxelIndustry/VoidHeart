package net.voxelindustry.voidheart.common.content.conquest.war;

import org.jspecify.annotations.Nullable;

/** The one thing a war's account says might have gone better. Each is true of every war, and {@code HintSweep} measures which helps the army that is told it. */
public enum Hint
{
    TAKERS,
    GARRISON,
    ESCORT,
    NUMBERS,
    WALLS,
    FLIERS,
    FIRE,
    SORCERY,
    ARMOUR,
    AMBUSH,
    WARDS,
    GREAT_BLOWS,
    SWIM,
    CLIMB,
    HARDY,
    WOODS,
    MIX;

    static Hint against(Undoing undoing, @Nullable Footing footing)
    {
        return switch (undoing)
        {
            case NUMBERS -> NUMBERS;
            case WALLS -> WALLS;
            case FLIERS -> FLIERS;
            case FIRE -> FIRE;
            case SORCERY -> SORCERY;
            case ARMOUR -> ARMOUR;
            case AMBUSH -> AMBUSH;
            case WARDS -> WARDS;
            case CRUSHED_FEW_BY_FEW -> GREAT_BLOWS;
            case LEARNED -> MIX;
            case GROUND -> footing == null ? WOODS : switch (footing)
            {
                case WET -> SWIM;
                case STEEP -> CLIMB;
                case COLD, HEAT -> HARDY;
                case WOODS -> WOODS;
            };
        };
    }
}
