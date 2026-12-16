package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The wild growth of a theme whose bubbles had no flora of their own, laid once with the plan: a few clumps of patches on floors and low walls in
 * about half the rooms past the entry, at least one in every bubble, each patch on stone, never in a cell kept clear, a doorway or a tread's headroom. Drawn from a random of its own,
 * so it leaves the rest of the plan as it was. Pure, so it is unit tested.
 */
public final class DungeonWeeds
{
    /** The share of rooms past the entry that grow a clump. */
    static final double ROOM_SHARE = 0.5;
    /** How many patches a clump holds, at the least and the most. */
    static final int LEAST_PATCHES = 2;
    static final int MOST_PATCHES = 5;
    /** How far from the entry the growth keeps. */
    static final int ENTRY_CLEARANCE = 6;
    private static final int ATTEMPTS = 60;
    private static final long SALT = 0x3EED_D1CEL;

    private static final Direction[] SUPPORTS = { Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST };

    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final GeodeGrowth.CellTest safe;
    private final int[] entry;
    private final RandomSource random;

    DungeonWeeds(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, GeodeGrowth.CellTest safe, int[] entry)
    {
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.entry = entry;
        this.random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    /** The growth a theme's bubbles hold, or null for a theme with flora of its own. */
    public static @Nullable PlaceGrowth growthOf(DungeonTheme theme)
    {
        return switch (theme)
        {
            case CATHEDRAL -> PlaceGrowth.NAVE_IVY;
            case FOUNDRY -> PlaceGrowth.CLINKER_MOSS;
            case PALACE -> PlaceGrowth.GILT_CLOVER;
            case TEMPLE -> PlaceGrowth.CENSER_WEED;
            case RIME -> PlaceGrowth.RIME_LICHEN;
            case GLASSED -> PlaceGrowth.CINDER_RUSH;
            case SALT_PITS -> PlaceGrowth.BRINE_WORT;
            case GEODE -> PlaceGrowth.GEODE_MOSS;
            case THEATRE -> PlaceGrowth.CURTAIN_VINE;
            case MONASTERY -> PlaceGrowth.CLOISTER_BALM;
            case FOREST, MYCOSIS, DEPTHS -> null;
        };
    }

    void grow()
    {
        // Rooms in a shuffled order, tried until the share of them holds a clump, at least one in every bubble
        var order = new java.util.ArrayList<>(rooms);
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, random.nextInt(i + 1));
        int clumps = Math.max(1, (int) Math.ceil(order.size() * ROOM_SHARE));
        for (var room : order)
        {
            if (clumps == 0)
                break;
            int wanted = LEAST_PATCHES + random.nextInt(MOST_PATCHES - LEAST_PATCHES + 1);
            int[] heart = null;
            int grown = 0;
            for (int attempt = 0; attempt < ATTEMPTS && grown < wanted; attempt++)
            {
                int x, y, z;
                if (heart == null)
                {
                    x = room.minX() + random.nextInt(Math.max(1, room.maxX() - room.minX() + 1));
                    z = room.minZ() + random.nextInt(Math.max(1, room.maxZ() - room.minZ() + 1));
                    y = room.minY() + random.nextInt(Math.max(1, Math.min(3, room.maxY() - room.minY() + 1)));
                }
                else
                {
                    x = heart[0] + random.nextInt(5) - 2;
                    z = heart[2] + random.nextInt(5) - 2;
                    y = heart[1] + random.nextInt(3) - 1;
                }
                var facing = fits(x, y, z);
                if (facing == null)
                    continue;
                grid.set(x, y, z, DungeonMaterial.WILD_GROWTH, facing);
                if (heart == null)
                    heart = new int[] { x, y, z };
                grown++;
            }
            if (grown > 0)
                clumps--;
        }
    }

    /** The way a patch there points out from the stone it clings to, or null if none may grow there. */
    private @Nullable Direction fits(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z) || !grid.material(x, y, z).isOpen() || safe.test(x, y, z))
            return null;
        if (Math.abs(x - entry[0]) + Math.abs(y - entry[1]) + Math.abs(z - entry[2]) < ENTRY_CLEARANCE)
            return null;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (passage(x + side.getStepX(), y, z + side.getStepZ()))
                return null;
        }
        for (int below = 1; below <= 3; below++)
        {
            if (passage(x, y - below, z))
                return null;
        }
        int start = random.nextInt(SUPPORTS.length);
        for (int turn = 0; turn < SUPPORTS.length; turn++)
        {
            // The floor first, by weight, then the walls
            var side = turn == 0 && random.nextInt(3) > 0 ? Direction.DOWN : SUPPORTS[(start + turn) % SUPPORTS.length];
            int sx = x + side.getStepX(), sy = y + side.getStepY(), sz = z + side.getStepZ();
            if (grid.isInside(sx, sy, sz) && grid.material(sx, sy, sz).isAnchor())
                return side.getOpposite();
        }
        return null;
    }

    private boolean passage(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z))
            return false;
        var material = grid.material(x, y, z);
        return material == DungeonMaterial.STAIRS || material == DungeonMaterial.METAL_STAIRS || material == DungeonMaterial.ROOF_STAIRS
               || material == DungeonMaterial.DOOR || material == DungeonMaterial.SLAB || material == DungeonMaterial.LADDER;
    }
}
