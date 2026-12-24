package net.voxelindustry.voidheart.common.content.palatine.forge;

/** Everything the forge master may be at. */
public enum ForgePhase
{
    WORK, TAKE, STRIDE, RETURN, TEMPER, SHATTER,
    LUNGE, UNSEAM, REAP, GATHER, RAISE, THROW, STOMP, PLUNGE, VOLLEY, CINCH,
    SMITE, GRASP, FLURRY, FALTER;

    private static final ForgePhase[] VALUES = values();

    static ForgePhase of(int ordinal)
    {
        return VALUES[Math.clamp(ordinal, 0, VALUES.length - 1)];
    }

    /** Whether he works one of his attacks. */
    public boolean attacks()
    {
        return ordinal() >= LUNGE.ordinal() && this != FALTER;
    }
}
