package net.voxelindustry.voidheart.common.invasion;

/**
 * What the Contravoid Cannon may change of a breach, kept to the breach's own package: drawing its sky tear shut.
 */
public final class CannonHooks
{
    private CannonHooks()
    {
    }

    public static void beamTear(Breach breach, int ticks)
    {
        breach.beamTear(ticks);
    }
}
