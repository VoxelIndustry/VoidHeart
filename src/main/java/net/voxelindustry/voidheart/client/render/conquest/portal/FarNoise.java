package net.voxelindustry.voidheart.client.render.conquest.portal;

/** Smooth noise of one landing's own, from 0 to 1. */
record FarNoise(long seed)
{
    float grain(int x, int z)
    {
        long mixed = (x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL) + seed * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        mixed ^= mixed >>> 29;
        return (mixed >>> 40) / (float) (1L << 24);
    }

    float at(double x, double z)
    {
        int cellX = (int) Math.floor(x), cellZ = (int) Math.floor(z);
        float inX = eased((float) (x - cellX)), inZ = eased((float) (z - cellZ));
        float near = grain(cellX, cellZ) + (grain(cellX + 1, cellZ) - grain(cellX, cellZ)) * inX;
        float far = grain(cellX, cellZ + 1) + (grain(cellX + 1, cellZ + 1) - grain(cellX, cellZ + 1)) * inX;
        return near + (far - near) * inZ;
    }

    private static float eased(float share)
    {
        return share * share * (3 - 2 * share);
    }
}
