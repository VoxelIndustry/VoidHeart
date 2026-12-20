package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * A snapped mooring's tower on the last islet at one of the coast's frayed ends, as a landmark: on the islet farthest out that a tower fits on, near its
 * seaward edge, its chain running slack off the top over the islet and hanging away into the void past it. It keeps clear of everything else and is laid
 * only where it finds room. Pure.
 * <p>
 * Inland is minus z, as everywhere on the coast.
 */
public final class ShoresIsletTower implements ShoresStructure
{
    /** The most the chain runs over its islet before the void opens under it. */
    public static final int OVER_LAND = 20;
    /** How far inland the land past the ends may reach, its back torn and held out behind the citadels. */
    private static final int BACK    = ShoresTerrain.DEPTH + 80;
    private static final int REACH   = ShoresMooring.TOWER_HALF + ShoresMooring.APRON;

    private final boolean       west;
    private final ShoresMooring mooring;

    private ShoresIsletTower(boolean west, ShoresMooring mooring)
    {
        this.west = west;
        this.mooring = mooring;
    }

    /**
     * Finds the last islet off one end a tower fits on and raises one there, or null where none fits.
     *
     * @param clear what was laid before it, by dominion
     */
    static @Nullable ShoresIsletTower lay(ShoresClear clear, boolean west)
    {
        var plan = clear.plan();
        // The fray's land read once: its columns from the end outward, with a margin for the tower's width
        int first = west ? ShoresTerrain.WEST - ShoresTerrain.FRAY - REACH : ShoresTerrain.EAST - REACH;
        int width = ShoresTerrain.FRAY + 2 * REACH;
        int[][] tops = new int[width][BACK + 1];
        for (int column = 0; column < width; column++)
        {
            for (int inland = 0; inland <= BACK; inland++)
                tops[column][inland] = ShoresTerrain.top(plan, first + column, -inland);
        }

        for (int step = 0; step < ShoresTerrain.FRAY; step++)
        {
            // Outermost first
            int x = west ? ShoresTerrain.WEST - ShoresTerrain.FRAY + step : ShoresTerrain.EAST + ShoresTerrain.FRAY - 1 - step;
            int column = x - first;
            for (int south = ShoresMooring.APRON + 1; south + ShoresMooring.TOWER_LENGTH + ShoresMooring.APRON <= BACK; south++)
            {
                if (tops[column][south] == NONE || !fits(tops, column, south))
                    continue;
                int sea = seaward(tops, column, south);
                if (sea < 0 || south - sea > OVER_LAND)
                    continue;
                if (!clear.free(x - REACH, -(south - ShoresMooring.APRON), x + REACH, -(south + ShoresMooring.TOWER_LENGTH - 1 + ShoresMooring.APRON)))
                    continue;
                int base = ShoresMooring.towerBase(plan, x, south);
                if (base == NONE)
                    continue;
                var mooring = ShoresMooring.snapped(plan, x, south, base, -sea);
                if (mooring != null)
                    return new ShoresIsletTower(west, mooring);
            }
        }
        return null;
    }

    /** Whether land stands under every column of the tower and its apron. */
    private static boolean fits(int[][] tops, int column, int south)
    {
        for (int across = -REACH; across <= REACH; across++)
        {
            for (int inland = south - ShoresMooring.APRON; inland <= south + ShoresMooring.TOWER_LENGTH - 1 + ShoresMooring.APRON; inland++)
            {
                if (tops[column + across][inland] == NONE)
                    return false;
            }
        }
        return true;
    }

    /** How far inland the first row seaward of the tower with no land under any of the chain's columns lies, or -1 where the land runs on to the surf. */
    private static int seaward(int[][] tops, int column, int south)
    {
        for (int inland = south - 1; inland >= 0; inland--)
        {
            boolean open = true;
            for (int across = -MooringChain.HALF_WIDTH; across <= MooringChain.HALF_WIDTH && open; across++)
                open = tops[column + across][inland] == NONE;
            if (open)
                return inland;
        }
        return -1;
    }

    /** Whether it stands off the coast's west end rather than its east. */
    public boolean west()
    {
        return west;
    }

    public ShoresMooring mooring()
    {
        return mooring;
    }

    /** Whether it has a block in a box of columns, so a chunk with no land is written for its chain. */
    public boolean touches(int minX, int minZ, int maxX, int maxZ)
    {
        for (int z = minZ; z <= maxZ; z++)
        {
            for (int x = minX; x <= maxX; x++)
            {
                if (mooring.span(x, z) != null)
                    return true;
            }
        }
        return false;
    }

    public MooringChain.@Nullable Piece chainAt(int x, int y, int z)
    {
        return mooring.chain().at(x, y, z);
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        return mooring.inTowerGround(x, z) ? mooring.base() : top;
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        return mooring.at(x, y, z);
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        return mooring.span(x, z);
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }
}
