package net.voxelindustry.voidheart.common.content.sin.appetite;

import com.mojang.serialization.Codec;

/**
 * Hungry sap rubbed on a Ravenous tool, by the exhaustion it still pays: the tool eats it before its wielder's hunger, and bites on it even in the hands of
 * one who is starved. Pure, and unit tested.
 */
public record RubbedSap(float left)
{
    public static final Codec<RubbedSap> CODEC = Codec.FLOAT.xmap(RubbedSap::new, RubbedSap::left);
    public static final RubbedSap        NONE  = new RubbedSap(0);

    /** A bottle's worth. Another laid over what is left never adds to it. */
    public static RubbedSap fresh()
    {
        return new RubbedSap(AppetiteBalance.SAP_EXHAUSTION);
    }

    public boolean isGone()
    {
        return left <= 0;
    }

    /** Whether little enough is left to tell its wielder so. */
    public boolean isThin()
    {
        return left < AppetiteBalance.SAP_EXHAUSTION * AppetiteBalance.SAP_THIN;
    }

    /** What is left once it has paid this much, or all it can of it. */
    public RubbedSap paying(float exhaustion)
    {
        return exhaustion >= left ? NONE : new RubbedSap(left - exhaustion);
    }

    /** What it leaves its wielder to pay of this much. */
    public float unpaid(float exhaustion)
    {
        return Math.max(0, exhaustion - left);
    }
}
