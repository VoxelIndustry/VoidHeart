package net.voxelindustry.voidheart.common.content.shatterforge;

import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;

/**
 * Which Shatter Forge a block is: one raised before the rework, which keeps its old frame and runs as it always did, the forge on conduit columns,
 * or the Stellar Shatter Forge it is upgraded into.
 */
public enum ForgeTier
{
    OLD(ForgeFrame.OLD, 0, false),
    GRAVEN(ForgeFrame.GRAVEN, 2, true),
    STELLAR(ForgeFrame.GRAVEN, 3, true);

    private final ForgeFrame frame;
    private final int        maxOverclock;
    private final boolean    drawsPower;

    ForgeTier(ForgeFrame frame, int maxOverclock, boolean drawsPower)
    {
        this.frame = frame;
        this.maxOverclock = maxOverclock;
        this.drawsPower = drawsPower;
    }

    public ForgeFrame frame()
    {
        return frame;
    }

    /**
     * @return the highest step of {@link ForgeOverclock} it can be set to
     */
    public int maxOverclock()
    {
        return maxOverclock;
    }

    /**
     * An old forge keeps forging what draws power without it, as it did before.
     */
    public boolean drawsPower()
    {
        return drawsPower;
    }
}
