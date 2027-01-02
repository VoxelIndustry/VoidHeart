package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;

/** How dark one table has gone for its player alone, and the gold far under it: a speck nearing with each world hauled in, then a point that waits. Pure. */
final class TableDark
{
    private static final float  DARK_TICKS   = 40;
    private static final float  GOLD_TICKS   = 30;
    private static final float  NEARS_EASE   = 0.06F;
    /** In blocks under the top. */
    private static final float  WAITS_DEEP   = 6;
    private static final float  SPECK_DEEP   = 34;
    private static final float  A_STEP       = 0.68F;
    private static final float  SPECK_BRIGHT = 0.44F;
    private static final float  STEP_BRIGHT  = 0.08F;
    private static final float  MOST_SPECK   = 0.74F;
    /** How far from its middle toward its nearest side the gold may be seen through the top. */
    private static final double WITHIN       = 0.62;

    private float dark, wasDark;
    private float gold, wasGold;
    private float deep = SPECK_DEEP, wasDeep = SPECK_DEEP;

    /** Told whether the table shows nothing but the worlds adrift and how near the speck is, 0 for none. Returns whether its lights begin to go out. */
    boolean tick(boolean shown, boolean waits, int nearness)
    {
        wasDark = dark;
        wasGold = gold;
        wasDeep = deep;
        boolean darkens = shown && waits;
        dark = Math.clamp(dark + (darkens ? 1 : -1) / DARK_TICKS, 0, 1);
        float toGold = !shown ? 0 : waits ? dark >= 1 ? 1 : gold : nearness > 0 ? speck(nearness) : 0;
        float toDeep = waits ? WAITS_DEEP : nearness > 0 ? deep(nearness) : deep;
        if (gold <= 0)
            deep = wasDeep = toDeep;
        deep += (toDeep - deep) * NEARS_EASE;
        gold += Math.clamp(toGold - gold, -1 / GOLD_TICKS, 1 / GOLD_TICKS);
        return darkens && wasDark == 0;
    }

    static float deep(int nearness)
    {
        return Math.max(WAITS_DEEP * 1.5F, SPECK_DEEP * (float) Math.pow(A_STEP, nearness - 1));
    }

    static float speck(int nearness)
    {
        return Math.min(MOST_SPECK, SPECK_BRIGHT + STEP_BRIGHT * (nearness - 1));
    }

    void quench()
    {
        gold = wasGold = 0;
    }

    boolean out()
    {
        return dark >= 1;
    }

    float dark(float partial)
    {
        return Mth.lerp(partial, wasDark, dark);
    }

    /** Where on the top an eye sees its gold, x, how far off it lies, z and how bright it is. From aside it would lie past the rim, so it is kept within. */
    float[] gold(OculusFootprint footprint, Vec3 eye, float partial)
    {
        double middleX = footprint.width() / 2D, middleZ = footprint.depth() / 2D, down = Mth.lerp(partial, wasDeep, deep), up = Math.max(0.01, eye.y);
        double aside = Math.hypot(eye.x - middleX, eye.z - middleZ), crosses = aside * down / (up + down);
        double held = Math.min(crosses, Math.min(middleX, middleZ) * WITHIN), share = aside < 1e-4 ? 0 : held / aside;
        return new float[] { (float) (middleX + (eye.x - middleX) * share), (float) (up + down), (float) (middleZ + (eye.z - middleZ) * share),
                Mth.lerp(partial, wasGold, gold) };
    }
}
