package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;

/** How the kiln's doors go up and down in three leaves, each picked up by the one under it, and how hot its bed is. Pure and unit tested. */
final class KilnWork
{
    static final int   LEAVES = 3;
    private static final float DROPS = 5, LIFTS = 16, HEATS = 10, COOLS = 90, JOLT = 0.05F;
    /** How much of the last leaf still shows under the lintel once a door is up, in pixels. */
    private static final int   SHOWS = 2;
    private static final float TALL  = (StationGeometry.LINTEL - StationGeometry.HEARTH) / (float) LEAVES;

    private KilnWork()
    {
    }

    static float door(boolean up, float since)
    {
        if (up)
            return PressWork.eased(since / LIFTS);
        float fallen = Math.clamp(since / DROPS, 0, 1);
        return fallen < 1 ? 1 - fallen * fallen : JOLT * Mth.sin(Mth.PI * Math.clamp((since - DROPS) / DROPS, 0, 1));
    }

    /** The bottom of a leaf, the first the lowest, in pixels over the floor the kiln stands on. */
    static float leaf(int leaf, float up)
    {
        float first = Mth.lerp(up, StationGeometry.HEARTH, StationGeometry.LINTEL - SHOWS);
        return Math.max(first, StationGeometry.HEARTH + leaf * TALL);
    }

    static float tall()
    {
        return TALL;
    }

    static float heat(boolean firing, float since)
    {
        float share = Math.clamp(since / (firing ? HEATS : COOLS), 0, 1);
        return firing ? share : (1 - share) * (1 - share);
    }
}
