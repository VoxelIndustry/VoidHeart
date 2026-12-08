package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The cold that took a Rime Bastion, laid once the void has finished breaking it: rime on whatever faces up, black ice sealing the cracks between
 * broken pieces, and corridors frozen over in patches. Ice only fills cells nobody needs to cross, so routes between rooms stay open.
 */
final class RimeFrost
{
    private static final double ZONE_SCALE = 12;
    private static final double CRUST_CHANCE = 0.3;
    private static final double CRUST_ZONE_BONUS = 0.4;
    private static final double BIND_ZONE = 0.1;
    private static final int BIND_SOLID_SIDES = 4;
    private static final int BIND_PASSES = 2;
    private static final double ICE_FLOOR_ZONE = 0.3;
    private static final double ICE_FLOOR_CHANCE = 0.6;
    private static final int ENTRY_CLEARING = 6;

    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final RandomSource random;
    private final SimplexNoise zones;
    private final int last;

    RimeFrost(DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry, RandomSource random)
    {
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.entry = entry;
        this.random = random;
        zones = new SimplexNoise(random);
        last = grid.width - 1 - DungeonPlan.SHELL;
    }

    void grow()
    {
        for (int pass = 0; pass < BIND_PASSES; pass++)
            bindCracks();
        freezeFloors();
        settleRime();
    }

    private double zone(int x, int y, int z)
    {
        return zones.get(x / ZONE_SCALE, y / ZONE_SCALE, z / ZONE_SCALE);
    }

    private boolean isInRoom(int x, int y, int z)
    {
        for (var room : rooms)
        {
            if (x >= room.minX() && x <= room.maxX() && y >= room.minY() && y <= room.maxY() && z >= room.minZ() && z <= room.maxZ())
                return true;
        }
        return false;
    }

    private boolean isNearEntry(int x, int y, int z)
    {
        return Math.abs(x - entry[0]) <= ENTRY_CLEARING && Math.abs(y - entry[1]) <= ENTRY_CLEARING && Math.abs(z - entry[2]) <= ENTRY_CLEARING;
    }

    private boolean isBuilt(DungeonMaterial material)
    {
        return material.isAnchor() || material == FLOOR_TRIM || material == CEILING;
    }

    /**
     * An open nook mostly closed in by broken masonry fills with ice, which welds the pieces of a ruin together.
     */
    private void bindCracks()
    {
        for (int y = DungeonPlan.SHELL + 1; y < last; y++)
        {
            for (int z = DungeonPlan.SHELL + 1; z < last; z++)
            {
                for (int x = DungeonPlan.SHELL + 1; x < last; x++)
                {
                    if (!grid.material(x, y, z).isOpen() || safe.test(x, y, z) || zone(x, y, z) < BIND_ZONE || isInRoom(x, y, z) || isNearEntry(x, y, z))
                        continue;

                    int solid = 0;
                    for (var side : Direction.values())
                    {
                        if (isBuilt(grid.material(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())))
                            solid++;
                    }
                    if (solid >= BIND_SOLID_SIDES)
                        grid.set(x, y, z, VOID_ICE);
                }
            }
        }
    }

    /**
     * Patches of black ice on the floors between rooms, where the cold reached furthest.
     */
    private void freezeFloors()
    {
        for (int y = DungeonPlan.SHELL; y < last; y++)
        {
            for (int z = DungeonPlan.SHELL; z <= last; z++)
            {
                for (int x = DungeonPlan.SHELL; x <= last; x++)
                {
                    var material = grid.material(x, y, z);
                    if ((material == FLOOR || material == FLOOR_TRIM) && grid.material(x, y + 1, z).isOpen() && zone(x, y, z) > ICE_FLOOR_ZONE
                            && !isInRoom(x, y + 1, z) && !isNearEntry(x, y, z) && random.nextDouble() < ICE_FLOOR_CHANCE)
                        grid.set(x, y, z, VOID_ICE);
                }
            }
        }
    }

    /**
     * Rime on every surface facing up, thicker where the cold settled.
     */
    private void settleRime()
    {
        for (int y = DungeonPlan.SHELL + 1; y < last; y++)
        {
            for (int z = DungeonPlan.SHELL; z <= last; z++)
            {
                for (int x = DungeonPlan.SHELL; x <= last; x++)
                {
                    if (!grid.material(x, y, z).isOpen() || isNearEntry(x, y, z))
                        continue;
                    var below = grid.material(x, y - 1, z);
                    if (below == VOID_ICE || !isBuilt(below))
                        continue;

                    double chance = CRUST_CHANCE + CRUST_ZONE_BONUS * Math.max(0, zone(x, y, z));
                    if (random.nextDouble() < chance)
                        grid.set(x, y, z, RIME_CRUST);
                }
            }
        }
    }
}
