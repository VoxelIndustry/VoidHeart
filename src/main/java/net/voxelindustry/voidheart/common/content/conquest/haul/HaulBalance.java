package net.voxelindustry.voidheart.common.content.conquest.haul;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;

public final class HaulBalance
{
    public static final int SECONDS = 180;
    /** How long the table still shows what was left where the world hung. */
    public static final int AFTER_SECONDS = 24;

    private HaulBalance()
    {
    }

    /** The Contravoid its chains are thrown with. */
    public static int asks(WorldSize size)
    {
        return switch (size)
        {
            case SMALL -> 10_000;
            case MIDDLING -> 20_000;
            case GRAND -> 40_000;
        };
    }

    /** The Firstlight a world leaves. */
    public static int gives(WorldSize size)
    {
        return switch (size)
        {
            case SMALL -> 4;
            case MIDDLING -> 8;
            case GRAND -> 14;
        };
    }
}
