package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;

/** Where a land's cell 0 lies on a table, in blocks from its footprint's corner, and the blocks a cell spans. It fills the largest whole rectangle there is. */
record LandPlace(float x, float z, float cell)
{
    static final float MARGIN = 0.1F;

    static LandPlace of(OculusFootprint footprint, float lowX, float lowZ, float highX, float highZ)
    {
        var best = new LandPlace(0, 0, 0);
        for (int minX = 0; minX < footprint.width(); minX++)
            for (int minZ = 0; minZ < footprint.depth(); minZ++)
                for (int maxX = minX + 1; maxX <= footprint.width(); maxX++)
                    for (int maxZ = minZ + 1; maxZ <= footprint.depth(); maxZ++)
                    {
                        float cell = Math.min((maxX - minX - 2 * MARGIN) / (highX - lowX), (maxZ - minZ - 2 * MARGIN) / (highZ - lowZ));
                        if (cell > best.cell && whole(footprint, minX, minZ, maxX, maxZ))
                            best = new LandPlace((minX + maxX - (lowX + highX) * cell) / 2, (minZ + maxZ - (lowZ + highZ) * cell) / 2, cell);
                    }
        return best;
    }

    private static boolean whole(OculusFootprint footprint, int minX, int minZ, int maxX, int maxZ)
    {
        for (int x = minX; x < maxX; x++)
            for (int z = minZ; z < maxZ; z++)
                if (!footprint.contains(footprint.minX() + x, footprint.minZ() + z))
                    return false;
        return true;
    }
}
