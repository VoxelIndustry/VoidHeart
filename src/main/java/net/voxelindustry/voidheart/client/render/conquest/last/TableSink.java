package net.voxelindustry.voidheart.client.render.conquest.last;

import net.minecraft.world.phys.Vec3;

/** The way a view takes from whoever stands at a table, over its middle and straight down to just above its top. Pure and unit tested. */
public final class TableSink
{
    /** How far over the top it ends, where the table hides all else. */
    static final double         CLEAR     = 0.11;
    private static final double HOVERS    = 1.4;
    private static final double OVER_BY   = 0.55;
    private static final double DROPS_FROM = 0.3;

    private TableSink()
    {
    }

    public static Vec3 at(Vec3 eye, Vec3 top, double share)
    {
        double over = LastWay.smooth(share / OVER_BY), drops = Math.pow(Math.clamp((share - DROPS_FROM) / (1 - DROPS_FROM), 0, 1), 2);
        double hover = top.y + HOVERS, high = eye.y + (hover - eye.y) * over;
        return new Vec3(eye.x + (top.x - eye.x) * over, high - (hover - top.y - CLEAR) * drops, eye.z + (top.z - eye.z) * over);
    }

    public static float pitch(float pitch, double share)
    {
        return (float) (pitch + (90 - pitch) * LastWay.smooth(share / OVER_BY));
    }
}
