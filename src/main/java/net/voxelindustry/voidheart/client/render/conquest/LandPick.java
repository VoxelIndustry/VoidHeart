package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import org.jspecify.annotations.Nullable;

/** Finds which territory a look over a land falls on, by the first voxel it meets. */
final class LandPick
{
    private LandPick()
    {
    }

    static int at(WarLand land, Vec3 from, Vec3 way)
    {
        var voxel = voxel(land, from, way);
        return voxel == null ? WorldPlan.OUTSIDE : land.plan.owner(voxel.getX(), voxel.getZ());
    }

    /**
     * @param from in cells from the land's cell 0
     * @param way  which need not be of length 1
     * @return the first voxel in the way, or null where there is none
     */
    static @Nullable Vec3i voxel(WarLand land, Vec3 from, Vec3 way)
    {
        double[] at = { from.x, from.y, from.z };
        double[] by = { way.x, way.y, way.z };
        int[] size = { land.span, land.voxels.tall, land.span };
        double enters = 0;
        double leaves = Double.POSITIVE_INFINITY;
        for (int axis = 0; axis < 3; axis++)
        {
            if (by[axis] == 0)
            {
                if (at[axis] < 0 || at[axis] >= size[axis])
                    return null;
                continue;
            }
            double low = -at[axis] / by[axis];
            double high = (size[axis] - at[axis]) / by[axis];
            enters = Math.max(enters, Math.min(low, high));
            leaves = Math.min(leaves, Math.max(low, high));
        }
        if (enters >= leaves)
            return null;

        var voxel = new int[3];
        var next = new double[3];
        for (int axis = 0; axis < 3; axis++)
        {
            voxel[axis] = Math.clamp((int) Math.floor(at[axis] + by[axis] * enters), 0, size[axis] - 1);
            next[axis] = by[axis] == 0 ? Double.POSITIVE_INFINITY : (voxel[axis] + (by[axis] > 0 ? 1 : 0) - at[axis]) / by[axis];
        }
        while (!land.voxels.filled(voxel[0], voxel[1], voxel[2]))
        {
            int nearest = next[0] <= next[1] && next[0] <= next[2] ? 0 : next[1] <= next[2] ? 1 : 2;
            voxel[nearest] += by[nearest] > 0 ? 1 : -1;
            next[nearest] += 1 / Math.abs(by[nearest]);
            if (voxel[nearest] < 0 || voxel[nearest] >= size[nearest])
                return null;
        }
        return new Vec3i(voxel[0], voxel[1], voxel[2]);
    }
}
