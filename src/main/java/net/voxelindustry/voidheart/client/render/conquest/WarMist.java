package net.voxelindustry.voidheart.client.render.conquest;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;

/**
 * The mist that lies over a whole land, low and patchy and never on a town. Its mesh carries whose land each face is over and how soon it clears, so the
 * shader takes it off what the army has scouted.
 */
final class WarMist
{
    private static final double BARE     = 0.40;
    private static final double DEPTH    = 10;
    private static final int    DEEPEST  = 6;
    /** How far round a cell its ground is levelled out, so that the mist lies flat in the hollows and hills stand out of it. */
    private static final int    LEVELLED = 4;
    private static final double THINNEST = 0.24;
    private static final int[]  STEP_X   = { 0, 0, -1, 1 };
    private static final int[]  STEP_Z   = { -1, 1, 0, 0 };

    private final WarLand land;
    private final int[]   deep;

    private WarMist(WarLand land)
    {
        this.land = land;
        this.deep = new int[land.span * land.span];
        for (int z = 0; z < land.span; z++)
        {
            for (int x = 0; x < land.span; x++)
            {
                if (land.plan.owner(x, z) == WorldPlan.OUTSIDE || built(x, z))
                    continue;
                double thick = ShoresNoise.smooth(x / 6F, z / 6F, 21) * 0.55 + ShoresNoise.smooth(x / 2.5F, z / 2.5F, 22) * 0.45;
                int over = (int) Math.round(level(x, z) + (thick - BARE) * DEPTH) - land.top(x, z);
                deep[land.cell(x, z)] = Math.clamp(over, 0, Math.min(DEEPEST, inland(x, z)));
            }
        }
    }

    /** Two ints a vertex as {@link Voxels#mesh}: the place and its face, then the owner, how late it clears, how light it is and how thick. */
    static int[] mesh(WarLand land)
    {
        return new WarMist(land).mesh();
    }

    private double level(int x, int z)
    {
        int sum = 0;
        int count = 0;
        for (int atZ = z - LEVELLED; atZ <= z + LEVELLED; atZ++)
            for (int atX = x - LEVELLED; atX <= x + LEVELLED; atX++)
                if (land.top(atX, atZ) >= 0)
                {
                    sum += land.top(atX, atZ);
                    count++;
                }
        return (double) sum / count;
    }

    /** Cells from the nearest edge of the land, counting none for one right at it. */
    private int inland(int x, int z)
    {
        for (int away = 1; away <= DEEPEST; away++)
            for (int side = 0; side < STEP_X.length; side++)
                if (land.top(x + STEP_X[side] * away, z + STEP_Z[side] * away) < 0)
                    return away - 1;
        return DEEPEST;
    }

    private boolean built(int x, int z)
    {
        var territory = land.plan.territory(land.plan.owner(x, z));
        return Math.hypot(x - territory.x(), z - territory.z()) <= WarLand.roomOf(territory.site());
    }

    private int top(int x, int z)
    {
        int ground = land.top(x, z);
        return ground < 0 ? -1 : ground + deep[land.cell(x, z)];
    }

    private int[] mesh()
    {
        var out = new IntArrayList();
        for (int z = 0; z < land.span; z++)
        {
            for (int x = 0; x < land.span; x++)
            {
                if (land.plan.owner(x, z) == WorldPlan.OUTSIDE || deep[land.cell(x, z)] == 0)
                    continue;
                int bottom = land.top(x, z);
                int top = top(x, z);
                double thick = 1 - Math.pow(1 - THINNEST, (deep[land.cell(x, z)] + 1) / 2D);
                quad(out, x, z, 1, 1, thick, new int[] { x, top, z }, new int[] { x, top, z + 1 }, new int[] { x + 1, top, z + 1 },
                        new int[] { x + 1, top, z });
                for (int side = 0; side < STEP_X.length; side++)
                {
                    int from = Math.max(bottom, top(x + STEP_X[side], z + STEP_Z[side]));
                    if (from >= top)
                        continue;
                    int low = from;
                    switch (side)
                    {
                        case 0 -> quad(out, x, z, 2, 0.85, THINNEST, new int[] { x + 1, low, z }, new int[] { x, low, z }, new int[] { x, top, z },
                                new int[] { x + 1, top, z });
                        case 1 -> quad(out, x, z, 3, 0.94, THINNEST, new int[] { x, low, z + 1 }, new int[] { x + 1, low, z + 1 },
                                new int[] { x + 1, top, z + 1 },
                                new int[] { x, top, z + 1 });
                        case 2 -> quad(out, x, z, 4, 0.92, THINNEST, new int[] { x, low, z }, new int[] { x, low, z + 1 }, new int[] { x, top, z + 1 },
                                new int[] { x, top, z });
                        default -> quad(out, x, z, 5, 0.8, THINNEST, new int[] { x + 1, low, z + 1 }, new int[] { x + 1, low, z }, new int[] { x + 1, top, z },
                                new int[] { x + 1, top, z + 1 });
                    }
                }
            }
        }
        return out.toIntArray();
    }

    private void quad(IntArrayList out, int x, int z, int face, double light, double thick, int[]... corners)
    {
        int late = (int) (WarLand.chance(x, 21, z) * 0.35 * 255 + ShoresNoise.smooth(x / 5F, z / 5F, 23) * 0.65 * 255);
        int kind = land.plan.owner(x, z) | late << 8 | (int) (light * 255) << 16 | (int) (thick * 255) << 24;
        for (var corner : corners)
        {
            out.add(corner[0] | corner[1] << 8 | corner[2] << 16 | face << 24);
            out.add(kind);
        }
    }
}
