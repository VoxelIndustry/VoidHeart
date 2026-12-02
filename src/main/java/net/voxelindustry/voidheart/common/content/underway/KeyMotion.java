package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.util.Mth;

/** How a key at work moves, one client tick at a time, shared by the entity and the research's scene. */
public final class KeyMotion
{
    public static final float TURN_DEGREES_SLOW = 2;
    public static final float TURN_DEGREES_FAST = 14;
    public static final float POST_RISE = 1 / 12F;
    public static final float PANE_LIGHT = 1 / 10F;
    public static final float PANE_FADE = 1 / 4F;
    public static final int FLARE_TICKS = 8;

    private KeyMotion()
    {
    }

    public static float turnSpeed(float chargeFraction)
    {
        return Mth.lerp(Mth.clamp(chargeFraction, 0, 1), TURN_DEGREES_SLOW, TURN_DEGREES_FAST);
    }

    public static float rise(float rise, boolean shieldUp)
    {
        return Mth.clamp(rise + (shieldUp ? POST_RISE : -POST_RISE), 0, 1);
    }

    /** A pane only lights on posts that stand all the way up. */
    public static boolean lit(boolean shieldUp, float rise, int panes, int pane)
    {
        return shieldUp && rise == 1 && (panes & 1 << pane) != 0;
    }

    public static float paneLight(float light, boolean lit)
    {
        return Mth.clamp(light + (lit ? PANE_LIGHT : -PANE_FADE), 0, 1);
    }
}
