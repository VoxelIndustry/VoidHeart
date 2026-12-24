package net.voxelindustry.voidheart.common.content.palatine.wreck;

/** What the halls' stone swallows once a site is mended: it goes down into the floor over a few seconds, its drawing block taken out at the end. */
public interface Sinks
{
    /** How long one takes to go under. */
    int SINK_TICKS = 160;

    void sinkFrom(long time);

    /** The game time it began to go under, or 0. */
    long sinksFrom();

    /** How far under it has gone, 0 to 1, slowly at first. */
    default float sunk(long time, float partialTicks)
    {
        if (sinksFrom() <= 0)
            return 0;
        float part = Math.clamp((time - sinksFrom() + partialTicks) / SINK_TICKS, 0, 1);
        return part * part;
    }
}
