package net.voxelindustry.voidheart.common.content.palatine.seneschal;

/**
 * A wall of light running out along the floor from whoever holds court and, after a pause, back in: how far out it stands at a time. Pure and unit tested.
 *
 * @param speed how far it goes in a tick
 * @param reach how far out it goes
 * @param pause how long it stands at its furthest
 */
public record LightWave(double speed, double reach, int pause)
{
    /** The court's, along the whole processional. */
    public static final LightWave COURT = new LightWave(1.5, SeneschalBalance.COURT, 24);
    /** The one it raises standing. */
    public static final LightWave STANDING = new LightWave(0.75, 30, 12);

    public int out()
    {
        return (int) Math.ceil(reach / speed);
    }

    public int ticks()
    {
        return out() * 2 + pause;
    }

    public boolean isReturning(double tick)
    {
        return tick >= out() + pause;
    }

    public double radius(double tick)
    {
        if (tick <= out())
            return Math.clamp(tick * speed, 0, reach);
        return isReturning(tick) ? Math.clamp(reach - (tick - out() - pause) * speed, 0, reach) : reach;
    }

    /** When it passes somebody so far out on its way out, and on its way back. */
    public int passes(double far, boolean returning)
    {
        int going = (int) Math.round(Math.min(far, reach) / speed);
        return returning ? ticks() - going : going;
    }
}
