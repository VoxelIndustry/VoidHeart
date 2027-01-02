package net.voxelindustry.voidheart.common.content.conquest.war;

public enum Role
{
    VANGUARD,
    GARRISON,
    RAIDER,
    SIEGE,
    ESCORT,
    SCOUT;

    boolean takesLand()
    {
        return this == VANGUARD || this == SIEGE;
    }
}
