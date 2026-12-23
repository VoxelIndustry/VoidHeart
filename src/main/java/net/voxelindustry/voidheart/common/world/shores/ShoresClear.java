package net.voxelindustry.voidheart.common.world.shores;

import java.util.List;
import java.util.function.IntFunction;

/**
 * Where a layer laid after the others may stand: the columns nothing laid before it builds on, levels or keeps about itself. Pure.
 */
final class ShoresClear
{
    private final ShoresPlan                            plan;
    private final IntFunction<List<ShoresStructure>> before;

    /**
     * @param before what is laid before, by the dominion whose columns it answers for
     */
    ShoresClear(ShoresPlan plan, IntFunction<List<ShoresStructure>> before)
    {
        this.plan = plan;
        this.before = before;
    }

    ShoresPlan plan()
    {
        return plan;
    }

    /** Whether nothing laid before builds on a column or levels it. */
    boolean free(int x, int z)
    {
        int top = ShoresTerrain.top(plan, x, z);
        for (var structure : before.apply(ShoresTerrain.dominionNear(x)))
        {
            if (structure.builtSpan(x, z) != null || kept(structure, x, z))
                return false;
            int levelled = structure.groundTop(x, z, top);
            if (levelled != top)
                return false;
        }
        return true;
    }

    /** Whether nothing laid before builds on a column or keeps it, though it may level it. */
    boolean unbuilt(int x, int z)
    {
        for (var structure : before.apply(ShoresTerrain.dominionNear(x)))
        {
            if (structure.builtSpan(x, z) != null || kept(structure, x, z))
                return false;
        }
        return true;
    }

    /**
     * Whether something laid before keeps a column it may neither build on nor level, for its ground to read as its own: a wreck's box, a mark's reach, the
     * camp's pad and the blend round it, or the wrecked transport's crater.
     */
    private static boolean kept(ShoresStructure structure, int x, int z)
    {
        return switch (structure)
        {
            case ShoresWrecks wrecks -> wrecks.wreckAt(x, z) != null;
            case ShoresMarks marks -> marks.at(x, z) != null;
            case ShoresCamp camp -> x >= camp.west() - ShoresCamp.BLEND && x < camp.west() + ShoresCamp.WIDTH + ShoresCamp.BLEND
                                    && -z >= ShoresCamp.SOUTH - ShoresCamp.BLEND && -z < ShoresCamp.SOUTH + ShoresCamp.DEPTH + ShoresCamp.BLEND;
            case ShoresTransport transport -> transport.digs(x, z);
            default -> false;
        };
    }

    /** A column's top once what was laid before has levelled it, or {@link ShoresTerrain#NONE} over the void. */
    int ground(int x, int z)
    {
        int top = ShoresTerrain.top(plan, x, z);
        for (var structure : before.apply(ShoresTerrain.dominionNear(x)))
            top = structure.groundTop(x, z, top);
        return top;
    }

    /** Whether every column of a box is free, its corners in either order. */
    boolean free(int x0, int z0, int x1, int z1)
    {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
        {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
            {
                if (!free(x, z))
                    return false;
            }
        }
        return true;
    }
}
