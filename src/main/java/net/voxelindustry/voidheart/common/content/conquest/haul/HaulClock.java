package net.voxelindustry.voidheart.common.content.conquest.haul;

/** The seconds a haul has pulled as a client shows them, hurrying or waiting a little for what the server last told, so that nothing stutters. */
public final class HaulClock
{
    private static final float TICKS_A_SECOND = 20;
    /** How many tellings it may stray before it jumps, and how few aren't worth mending. */
    private static final float STRAYS         = 4;
    private static final float CLOSE          = 0.5F;
    private static final float HURRIES        = 0.25F;
    private static final float ALONE          = 2.5F;

    private float now  = Haul.NOT_BEGUN;
    private float was  = Haul.NOT_BEGUN;
    private int   told = Haul.NOT_BEGUN;
    private float rate = 1;

    /** @param pace how many seconds pass in one */
    public void hear(int second, int pace)
    {
        if (second == told)
            return;
        told = second;
        float behind = (second - now) / Math.max(1, pace);
        if (second < 0 || now < 0 || Math.abs(behind) > STRAYS)
            now = was = second;
        else
            rate = Math.abs(behind) <= CLOSE ? 1 : Math.clamp(1 + HURRIES * behind, 0, 2);
    }

    /** @param held whether its chains hold what they have and pull no more */
    public void tick(boolean held, int pace)
    {
        was = now;
        if (now < 0 || held)
            return;
        int seconds = Math.max(1, pace);
        now = Math.max(now, Math.min(now + rate * seconds / TICKS_A_SECOND, told + ALONE * seconds));
    }

    public boolean begun()
    {
        return now >= 0;
    }

    public double now()
    {
        return now;
    }

    public double was()
    {
        return was;
    }

    public double at(float partial)
    {
        return was + (now - was) * partial;
    }
}
