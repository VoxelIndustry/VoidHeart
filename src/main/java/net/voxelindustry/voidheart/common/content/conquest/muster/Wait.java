package net.voxelindustry.voidheart.common.content.conquest.muster;

import java.util.Locale;

public enum Wait
{
    NOTHING,
    ROLL,
    MOULD,
    ROOM,
    SOLDIERS,
    /** No line near can make one of those it lacks. */
    UNMADE,
    /** Soldiers wait near, but none has a way to it. */
    CUT_OFF,
    FALLING_IN,
    BONE,
    LEAD,
    OFFERING,
    EXPERIENCE,
    ROAD,
    /** Another squad stands in the way out of the ranks. */
    FULL,
    BLOCKED,
    TIGHT,
    UNLOADED,
    AHEAD,
    STRAGGLERS,
    DARK,
    FAR_FULL,
    /** The portal has no room for its largest. */
    LOW,
    TAKEN,
    END;

    public String key()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean lacks()
    {
        return switch (this)
        {
            case NOTHING, SOLDIERS, FALLING_IN, FULL, UNLOADED, AHEAD, STRAGGLERS, FAR_FULL, TAKEN, END -> false;
            default -> true;
        };
    }
}
