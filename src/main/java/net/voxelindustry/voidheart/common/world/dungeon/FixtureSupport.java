package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;

import java.util.EnumSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * Keeps every fixture of a finished plan held, never in the air: lamps standing or hanging, candles, carpets, plants, doors and furniture
 * standing, ropes, roots, bells and chandeliers hanging, sconces on their wall. Rooms, corridors and hazards each place theirs against what they built,
 * but later carving can take that away, so the plan settles them: a lamp whose other side holds is turned over, one with a ceiling
 * in reach is hung from it on a chain, and anything else is taken down. A new material that needs holding goes in one of the sets.
 */
public final class FixtureSupport
{
    static final int CHAIN_REACH = 12;

    private static final Set<DungeonMaterial> LAMPS = EnumSet.of(LANTERN, FIREDAMP_LAMP);
    private static final Set<DungeonMaterial> STANDING = EnumSet.of(CANDLE, RUNNER, CAMPFIRE, PLANT, TALL_PLANT, LECTERN, ANVIL, CAULDRON,
            SEAT, MUSIC_STAND, FOOTLIGHT, LIMELIGHT, SCENERY_FLAT, TRUNK, DRESSING_TABLE, COSTUME_RACK, DRESS_FORM, CANDELABRA, LITTER, ORGAN, ORGAN_PIPES,
            WINCH, DOOR);
    // Two cells high, the flipped one on top, neither half standing without the other
    private static final Set<DungeonMaterial> TWO_HIGH = EnumSet.of(TALL_PLANT, DOOR);
    private static final Set<DungeonMaterial> HANGING_DOWN = EnumSet.of(HANGING, ROPES, SANDBAG, BELL, CHANDELIER);
    // Facing away from the wall that holds them
    private static final Set<DungeonMaterial> ON_WALLS = EnumSet.of(SCONCE, MIRROR, ROPE_CLEAT);

    private FixtureSupport()
    {
    }

    public static boolean isLamp(DungeonMaterial material)
    {
        return LAMPS.contains(material);
    }

    public static boolean isFixture(DungeonMaterial material)
    {
        return isLamp(material) || STANDING.contains(material) || HANGING_DOWN.contains(material) || ON_WALLS.contains(material);
    }

    /**
     * Whether a fixture standing on this cell is held, its top giving the fixture's foot a centre to rest on.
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
     * Whether a fixture hanging under this cell is held.
     */
    public static boolean holdsFromAbove(short cell)
    {
        var material = DungeonCell.material(cell);
        return switch (material)
        {
            case FENCE, WOOD_FENCE, METAL_WALL, CHAIN, WINDOW, GRATE, PIPE_THIN -> true;
            // A bell frame's beam
            case GUST -> true;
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
     * Whether the fixture at this cell is held. What a hanging one's chain or ropes hang from must itself hold them.
     */
    public static boolean isHeld(DungeonGrid grid, int x, int y, int z)
    {
        short cell = grid.cell(x, y, z);
        var material = DungeonCell.material(cell);
        if (ON_WALLS.contains(material))
        {
            var wall = DungeonCell.facing(cell).getOpposite();
            return isWhole(grid.material(x + wall.getStepX(), y + wall.getStepY(), z + wall.getStepZ()));
        }
        if (HANGING_DOWN.contains(material) || isLamp(material) && DungeonCell.flipped(cell))
            return canHang(grid, x, y, z);
        return canStand(grid, x, y, z, cell);
    }

    private static boolean canStand(DungeonGrid grid, int x, int y, int z, short cell)
    {
        if (y == 0)
            return false;
        short below = grid.cell(x, y - 1, z);
        var material = DungeonCell.material(cell);
        if (TWO_HIGH.contains(material))
        {
            if (DungeonCell.flipped(cell))
                return DungeonCell.material(below) == material && !DungeonCell.flipped(below);
            if (grid.material(x, y + 1, z) != material || !DungeonCell.flipped(grid.cell(x, y + 1, z)))
                return false;
        }
        return holdsFromBelow(below);
    }

    /**
     * Whether a fixture hung at this cell would be held, by the cell over it or at the top of the chain or ropes over it.
     */
    private static boolean canHang(DungeonGrid grid, int x, int y, int z)
    {
        int above = y + 1;
        while (above < grid.height && (grid.material(x, above, z) == CHAIN || grid.material(x, above, z) == ROPES))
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
                    var material = DungeonCell.material(cell);
                    if (!isFixture(material) || isHeld(grid, x, y, z))
                        continue;
                    if (isLamp(material))
                        settleLamp(grid, x, y, z, cell, chainReach, kept);
                    else
                        grid.set(x, y, z, AIR);
                }
            }
        }
    }

    private static void settleLamp(DungeonGrid grid, int x, int y, int z, short cell, int chainReach, DepthsReef.CellTest kept)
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
