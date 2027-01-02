package net.voxelindustry.voidheart.client.render.conquest.portal;

/**
 * What of a landing can ever be seen through one opening. Every way in passes through the opening, so what the hills hide from all of its upper edge they hide
 * for good: the rest of the opening, lying lower, sees less. Pure and unit tested.
 */
final class FarSight
{
    /** The ground's lowest is kept by squares this wide, and what lies between two ways tried is under half of one off either. */
    private static final int   SQUARE = 2;
    private static final float APART  = 1, ALONG = 2, STEP = 2;

    private final float   half, tall;
    private final int     reach, across;
    private final short[] lowest;

    /** @param ground the ground as it is drawn, which no hill's steps may stand under */
    FarSight(float half, float tall, int reach, Ground ground)
    {
        this.half = half;
        this.tall = tall;
        this.reach = reach;
        across = reach * 2 / SQUARE;
        lowest = widened(ground);
    }

    interface Ground
    {
        int height(int x, int z);
    }

    private short[] widened(Ground ground)
    {
        int deep = reach / SQUARE;
        var heights = new short[across * deep];
        for (int back = 0; back < deep; back++)
            for (int right = 0; right < across; right++)
            {
                int height = Short.MAX_VALUE;
                for (int z = 1; z <= SQUARE; z++)
                    for (int x = 0; x < SQUARE; x++)
                        height = Math.min(height, ground.height(right * SQUARE - reach + x, -back * SQUARE - z));
                heights[back * across + right] = (short) height;
            }
        var widened = new short[heights.length];
        for (int back = 0; back < deep; back++)
            for (int right = 0; right < across; right++)
            {
                short height = Short.MAX_VALUE;
                for (int z = Math.max(0, back - 1); z <= Math.min(deep - 1, back + 1); z++)
                    for (int x = Math.max(0, right - 1); x <= Math.min(across - 1, right + 1); x++)
                        height = (short) Math.min(height, heights[z * across + x]);
                widened[back * across + right] = height;
            }
        return widened;
    }

    /** Whether any of a level or upright face lying within these bounds is seen. */
    boolean sees(int looks, boolean flipped, float[] low, float[] high)
    {
        if (looks == FarMesh.LEVEL && !flipped && high[1] >= tall)
            return false;
        if (looks == FarMesh.ACROSS && (flipped ? low[0] <= -half : high[0] >= half))
            return false;
        int wide = Math.max(1, (int) Math.ceil((high[0] - low[0]) / ALONG)), deep = Math.max(1, (int) Math.ceil((high[2] - low[2]) / ALONG));
        for (int x = 0; x <= wide; x++)
            for (int z = 0; z <= deep; z++)
                if (reaches(low[0] + (high[0] - low[0]) * x / wide, high[1], low[2] + (high[2] - low[2]) * z / deep))
                    return true;
        return false;
    }

    private boolean reaches(float x, float y, float z)
    {
        int ways = (int) Math.ceil(half * 2 / APART);
        for (int way = 0; way <= ways; way++)
            if (clear(-half + half * 2 * way / ways, x, y, z))
                return true;
        return false;
    }

    private boolean clear(float from, float x, float y, float z)
    {
        double steps = Math.hypot(x - from, z) / STEP;
        for (int step = 1; step < steps; step++)
        {
            double share = step / steps;
            int right = (int) Math.floor((from + (x - from) * share + reach) / SQUARE), back = (int) Math.floor(-z * share / SQUARE);
            boolean within = right >= 0 && right < across && back >= 0 && back < reach / SQUARE;
            if (within && tall + (y - tall) * share < lowest[back * across + right])
                return false;
        }
        return true;
    }
}
