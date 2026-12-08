package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

public enum DungeonTheme implements StringRepresentable
{
    CATHEDRAL(0, "cathedral"),
    FOUNDRY(1, "foundry"),
    PALACE(2, "palace"),
    TEMPLE(3, "temple"),
    FOREST(4, "forest"),
    MYCOSIS(5, "mycosis"),
    DEPTHS(6, "depths", DungeonSize.MEDIUM),
    RIME(7, "rime"),
    GLASSED(8, "glassed", DungeonSize.MEDIUM),
    SALT_PITS(9, "salt_pits"),
    GEODE(10, "geode"),
    THEATRE(11, "theatre", DungeonSize.MEDIUM),
    MONASTERY(12, "monastery");

    private final int id;
    private final String name;
    private final DungeonSize smallest;

    DungeonTheme(int id, String name)
    {
        this(id, name, DungeonSize.SMALL);
    }

    // The id is part of where a dungeon lies in the world, so it can never change once released
    DungeonTheme(int id, String name, DungeonSize smallest)
    {
        this.id = id;
        this.name = name;
        this.smallest = smallest;
    }

    public int id()
    {
        return id;
    }

    /**
     * Whether its dungeons are always floating ruins, never buried, like monasteries on pillars adrift in cloud.
     */
    public boolean floatsOnly()
    {
        return this == MONASTERY;
    }

    /**
     * Whether every dungeon of this theme is buried, never floating: a mine is sunk into the void's rock, and a reliquary is a city sealed in the rock
     * its geodes split.
     */
    public boolean isAlwaysBuried()
    {
        return this == SALT_PITS || this == GEODE;
    }

    public boolean comesIn(DungeonSize size)
    {
        return size.ordinal() >= smallest.ordinal();
    }

    public static @Nullable DungeonTheme byId(int id)
    {
        for (var theme : values())
        {
            if (theme.id == id)
                return theme;
        }
        return null;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
