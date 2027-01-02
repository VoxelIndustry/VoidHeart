package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;

import java.util.ArrayList;
import java.util.List;

/**
 * The rock a land tears up with it as it is hauled, its top layer the first under the ground.
 * @param glows some of the cells along its cracks, each x, z and how deep the rock goes there
 */
record HaulRoots(int[] mesh, List<int[]> glows)
{
    /** As {@code war_land.vsh} has it. */
    static final int TALL = 12;

    private static final int    DEEPEST    = TALL - 1, LEAST = 2, MOST = 9;
    private static final double THINS_FROM = 1.02, THINS_BY = 4, THINNEST = 0.15;
    private static final double GLOWS      = 0.08;

    static HaulRoots of(WarLand land)
    {
        var bend = new HaulBend(land.plan);
        var rock = new Voxels(land.span, TALL);
        var glows = new ArrayList<int[]>();
        for (int z = 0; z < land.span; z++)
            for (int x = 0; x < land.span; x++)
            {
                if (land.top(x, z) < 0)
                    continue;
                int deep = deep(bend, x, z);
                for (int under = 1; under <= deep; under++)
                {
                    double own = WarLand.chance(x, under + 90, z);
                    rock.set(x, TALL - under, z, rgb(0.16 + 0.07 * own, 0.12 + 0.05 * own, 0.21 + 0.08 * own), Voxels.Stuff.GROUND);
                }
                if (WarLand.chance(x, 8, z) < GLOWS && (parts(land, x, z, x + 1, z) || parts(land, x, z, x, z + 1)))
                    glows.add(new int[] { x, z, deep });
            }
        return new HaulRoots(rock.mesh(), glows);
    }

    static int deep(HaulBend bend, int x, int z)
    {
        double away = Math.hypot(x + 0.5 - bend.middleX, z + 0.5 - bend.middleZ) / bend.reach(x + 0.5F - bend.middleX, z + 0.5F - bend.middleZ);
        double ragged = ShoresNoise.smooth(x / 5F, z / 5F, 83) * 0.6 + ShoresNoise.smooth(x / 2F, z / 2F, 84) * 0.4;
        return Math.min(DEEPEST, 1 + (int) (Math.clamp((THINS_FROM - away) * THINS_BY, THINNEST, 1) * (LEAST + MOST * ragged)));
    }

    private static boolean parts(WarLand land, int x, int z, int besideX, int besideZ)
    {
        return land.top(besideX, besideZ) >= 0 && land.plan.owner(besideX, besideZ) != land.plan.owner(x, z);
    }

    private static int rgb(double red, double green, double blue)
    {
        return (int) (red * 255) << 16 | (int) (green * 255) << 8 | (int) (blue * 255);
    }
}
