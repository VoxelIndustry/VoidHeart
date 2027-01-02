package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;

/** What it is of a ground that wears down whoever isn't made for it. */
public enum Footing
{
    WET,
    STEEP,
    COLD,
    HEAT,
    WOODS;

    public static Footing of(Land land, Ground ground)
    {
        if (ground.wet())
            return WET;
        if (ground.steep())
            return STEEP;
        return land == Land.FROZEN ? COLD : land == Land.VOLCANIC ? HEAT : WOODS;
    }
}
