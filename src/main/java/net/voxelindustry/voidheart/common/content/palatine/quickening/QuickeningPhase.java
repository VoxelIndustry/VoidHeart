package net.voxelindustry.voidheart.common.content.palatine.quickening;

public enum QuickeningPhase
{
    /** Shut in its crystal until somebody comes near. */
    SLEEP,
    /** Hanging over the dais, growing. */
    HANG,
    /** Its crystal open after a limb was cut away, the only time it can be hurt. */
    GAPE,
    /** Whole. */
    FINISHED;

    private static final QuickeningPhase[] VALUES = values();

    static QuickeningPhase of(int ordinal)
    {
        return VALUES[Math.clamp(ordinal, 0, VALUES.length - 1)];
    }
}
