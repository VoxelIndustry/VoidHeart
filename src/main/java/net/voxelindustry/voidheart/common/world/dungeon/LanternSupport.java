package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * Keeps every lantern of a finished plan held: standing on something, hanging under something or on a chain, never in the air.
 * Rooms, corridors and hazards each place their lamps against what they built, but later carving can take that away, so the plan
 * settles them: a lamp whose other side holds is turned over, one with a ceiling in reach is hung from it on a chain, and any other
 * is taken down.
 */
public final class LanternSupport
{
    static final int CHAIN_REACH = 12;

    private LanternSupport()
    {
    }

    public static boolean isLamp(DungeonMaterial material)
    {
        return material == LANTERN || material == FIREDAMP_LAMP;
    }

    /**
     * Whether a lamp standing on this cell is held, its top giving the lamp's foot a centre to rest on.
     */
    public static boolean holdsFromBelow(short cell)
    {
        var material = DungeonCell.material(cell);
        return switch (material)
        {
            case FENCE, WOOD_FENCE, METAL_WALL, CHAIN, WINDOW, GRATE, PIPE_THIN -> true;
            case SLAB, METAL_SLAB, ROOF_SLAB, STAIRS, METAL_STAIRS, ROOF_STAIRS -> DungeonCell.flipped(cell);
            default -> isWhole(material);
        };
    }

    /**
     * Whether a lamp hanging under this cell is held.
     */
    public static boolean holdsFromAbove(short cell)
    {
        var material = DungeonCell.material(cell);
        return switch (material)
        {
            case FENCE, WOOD_FENCE, METAL_WALL, CHAIN, WINDOW, GRATE, PIPE_THIN -> true;
            case SLAB, METAL_SLAB, ROOF_SLAB, STAIRS, METAL_STAIRS, ROOF_STAIRS -> !DungeonCell.flipped(cell);
            default -> isWhole(material);
        };
    }

    // A template's space is placed apart from the grid and may well be air there
    private static boolean isWhole(DungeonMaterial material)
    {
        return material != TEMPLATE && material.isCube() && !material.isPassable();
    }

    /**
     * Whether the lamp at this cell is held. A hanging lamp's chain must itself reach something that holds it.
     */
    public static boolean isHeld(DungeonGrid grid, int x, int y, int z)
    {
        if (!DungeonCell.flipped(grid.cell(x, y, z)))
            return y > 0 && holdsFromBelow(grid.cell(x, y - 1, z));
        return canHang(grid, x, y, z);
    }

    /**
     * Whether a lamp hung at this cell would be held, by the cell over it or at the top of the chain over it.
     */
    private static boolean canHang(DungeonGrid grid, int x, int y, int z)
    {
        int above = y + 1;
        while (above < grid.height && grid.material(x, above, z) == CHAIN)
            above++;
        return above < grid.height && holdsFromAbove(grid.cell(x, above, z));
    }

    /**
     * @param chainReach how far over a lamp a ceiling may be to hang it from on a new chain, 0 to only turn lamps over or take them down
     */
    public static void settle(DungeonGrid grid, int chainReach)
    {
        settle(grid, chainReach, (x, y, z) -> false);
    }

    /**
     * @param kept the cells a new chain must keep clear of, such as walkways and the headroom over stairs
     */
    public static void settle(DungeonGrid grid, int chainReach, DepthsReef.CellTest kept)
    {
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    short cell = grid.cell(x, y, z);
                    if (isLamp(DungeonCell.material(cell)) && !isHeld(grid, x, y, z))
                        settle(grid, x, y, z, cell, chainReach, kept);
                }
            }
        }
    }

    private static void settle(DungeonGrid grid, int x, int y, int z, short cell, int chainReach, DepthsReef.CellTest kept)
    {
        var material = DungeonCell.material(cell);
        var facing = DungeonCell.facing(cell);
        boolean hanging = DungeonCell.flipped(cell);
        if (!hanging && canHang(grid, x, y, z))
        {
            grid.set(x, y, z, material, facing, true);
            return;
        }

        int top = y + 1;
        // Only through a room's own air: never across the unset cavity between ruins, nor through cells kept clear
        while (top < grid.height && top - y <= chainReach
               && (grid.material(x, top, z) == CHAIN || isChainable(grid.material(x, top, z)) && !kept.test(x, top, z)))
            top++;
        if (top < grid.height && top - y <= chainReach && holdsFromAbove(grid.cell(x, top, z)))
        {
            for (int chain = y + 1; chain < top; chain++)
                grid.set(x, chain, z, CHAIN, Direction.UP);
            grid.set(x, y, z, material, facing, true);
            return;
        }

        // Nothing over it to hang from: whatever chain it had goes with it, and it stands if it can
        for (int chain = y + 1; chain < grid.height && grid.material(x, chain, z) == CHAIN; chain++)
            grid.set(x, chain, z, AIR);
        if (y > 0 && holdsFromBelow(grid.cell(x, y - 1, z)))
            grid.set(x, y, z, material, facing, false);
        else
            grid.set(x, y, z, AIR);
    }

    private static boolean isChainable(DungeonMaterial material)
    {
        return material == AIR || material == FILL_LIGHT;
    }
}
