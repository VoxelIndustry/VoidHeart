package net.voxelindustry.voidheart.common.content.shores.army;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.Locale;

/**
 * The world a Taken was taken from, which it still wears: the overworld's leather and iron, the Daedalus' steel plate, or a dungeon theme's own stuff with
 * its sin metal for a weapon. Its look is a texture of its own and the weapon it carries. Pure, so the muster's plan can pick them without a world.
 */
public enum TakenOrigin
{
    OVERWORLD(Weapon.AXE, Weapon.PITCHFORK, 7),
    DAEDALUS(Weapon.BLADE, Weapon.BLADE, 4),
    CATHEDRAL(Weapon.GLAIVE, Weapon.BLADE, 1),
    FOUNDRY(Weapon.GLAIVE, Weapon.AXE, 1),
    PALACE(Weapon.BLADE, Weapon.GLAIVE, 1),
    TEMPLE(Weapon.GLAIVE, Weapon.BLADE, 1),
    FOREST(Weapon.AXE, Weapon.GLAIVE, 1),
    MYCOSIS(Weapon.GLAIVE, Weapon.AXE, 1),
    DEPTHS(Weapon.PITCHFORK, Weapon.GLAIVE, 1),
    RIME(Weapon.AXE, Weapon.BLADE, 1),
    GLASSED(Weapon.BLADE, Weapon.GLAIVE, 1),
    SALT_PITS(Weapon.PITCHFORK, Weapon.AXE, 1),
    GEODE(Weapon.GLAIVE, Weapon.BLADE, 1),
    THEATRE(Weapon.BLADE, Weapon.GLAIVE, 1),
    MONASTERY(Weapon.GLAIVE, Weapon.PITCHFORK, 1);

    /** What a Taken carries, one of two for its origin. */
    public enum Weapon
    {
        AXE,
        PITCHFORK,
        BLADE,
        GLAIVE
    }

    private static final TakenOrigin[] VALUES = values();
    private static final int TOTAL_WEIGHT;

    static
    {
        int total = 0;
        for (var origin : VALUES)
            total += origin.weight;
        TOTAL_WEIGHT = total;
    }

    private final Weapon first;
    private final Weapon second;
    /** How often it is drawn, against the others' weights. */
    private final int    weight;

    TakenOrigin(Weapon first, Weapon second, int weight)
    {
        this.first = first;
        this.second = second;
        this.weight = weight;
    }

    public Weapon weapon(boolean second)
    {
        return second ? this.second : first;
    }

    public String id()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public static TakenOrigin byIndex(int index)
    {
        return VALUES[Math.floorMod(index, VALUES.length)];
    }

    /** The world a wreck was torn from: the overworld, the Daedalus, or the dungeon theme its hall was cut from. */
    public static TakenOrigin ofWreck(net.voxelindustry.voidheart.common.world.shores.ShoresWreck wreck)
    {
        return switch (wreck.kind())
        {
            case OVERWORLD -> OVERWORLD;
            case DAEDALUS -> DAEDALUS;
            case DUNGEON -> ofTheme(DungeonTheme.values()[wreck.theme()]);
        };
    }

    private static TakenOrigin ofTheme(DungeonTheme theme)
    {
        return switch (theme)
        {
            case CATHEDRAL -> CATHEDRAL;
            case FOUNDRY -> FOUNDRY;
            case PALACE -> PALACE;
            case TEMPLE -> TEMPLE;
            case FOREST -> FOREST;
            case MYCOSIS -> MYCOSIS;
            case DEPTHS -> DEPTHS;
            case RIME -> RIME;
            case GLASSED -> GLASSED;
            case SALT_PITS -> SALT_PITS;
            case GEODE -> GEODE;
            case THEATRE -> THEATRE;
            case MONASTERY -> MONASTERY;
        };
    }

    /**
     * An origin drawn by weight: about three Taken in ten were taken from overworlds, a sixth from the Daedalus and the rest from the dungeons' worlds.
     *
     * @param roll a share in [0, 1)
     */
    public static TakenOrigin draw(double roll)
    {
        int pick = (int) (Math.clamp(roll, 0, 0.999_999) * TOTAL_WEIGHT);
        for (var origin : VALUES)
        {
            pick -= origin.weight;
            if (pick < 0)
                return origin;
        }
        return VALUES[VALUES.length - 1];
    }
}
