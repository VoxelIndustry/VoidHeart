package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.SaltPitsRooms;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * Lays the Salt Pits' look and hazards over the plan, on a random of its own: the salt glows back around every lamp, scaffolding off the walkways
 * rots, and firedamp settles in low pockets, each over a seep that holds it, with the lamps near it burning blue. The rooms draw the carts.
 */
public final class SaltPitsHazards
{
    /** How far around a lamp the salt glows; the outer ring is ragged, so the glow never reads as a box. */
    public static final int GLOW_RADIUS = 2;
    public static final float GLOW_RAGGED_CHANCE = 0.45F;
    /** The share of scaffolding off the walkways gone rotten, rising with difficulty. */
    public static final double ROT_BASE = 0.3;
    public static final double ROT_PER_DIFFICULTY = 0.08;
    /** Firedamp lies low, filling a hollow up to this far over its floor. */
    public static final int POCKET_HEIGHT = 3;
    /** How far a pocket spreads from its seep across the floor. */
    public static final int POCKET_REACH = 4;
    public static final int POCKET_MIN = 8;
    public static final int POCKET_MAX = 72;
    /** How far from a pocket its lamps burn blue, matching the seep's tile, which turns them back once it burns. */
    public static final int LAMP_REACH = 3;
    public static final double ENTRY_CLEARANCE = 12;

    private static final long SALT = 0x5A17_917L;
    private static final long PENITENT_SALT = 0x9E_417EL;
    /** Penitents a pit keeps by size at the hardest difficulty, each in a pocket of its own. */
    public static final int[] PENITENTS_PER_SIZE = { 1, 2, 3 };
    /** Air it needs over the floor it stands on. */
    public static final int PENITENT_HEADROOM = 2;
    private static final int[] POCKETS_PER_SIZE = { 1, 3, 7 };
    private static final int SEEP_ATTEMPTS = 16;
    private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
    /** Where firedamp likes to gather first: the lamp rooms, then the low workings. */
    private static final List<String> POCKET_ROOMS = List.of(SaltPitsRooms.LAMP_ROOM, SaltPitsRooms.GALLERY, SaltPitsRooms.BRINE_CHAMBER, SaltPitsRooms.SHAFT,
            SaltPitsRooms.STAIR_HALL);

    public record Pocket(int x, int y, int z, List<int[]> cells)
    {
    }

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DungeonRoom entryRoom;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final RandomSource random;
    private final List<Pocket> pockets = new ArrayList<>();
    private final Set<Long> gassed = new HashSet<>();

    SaltPitsHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DungeonRoom entryRoom, DepthsReef.CellTest safe, int[] entry)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.entryRoom = entryRoom;
        this.safe = safe;
        this.entry = entry;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    List<Pocket> lay()
    {
        disarmEntry();
        glowSalt();
        rotTimber();
        fillFiredamp();
        return pockets;
    }

    private int difficulty()
    {
        return Math.max(1, blueprint.difficulty());
    }

    /** Nobody arrives into a cart's path: the entry's cart and trip are taken away, leaving the bare line. */
    private void disarmEntry()
    {
        if (entryRoom == null)
            return;
        forEachIn(entryRoom, (x, y, z) ->
        {
            var material = grid.material(x, y, z);
            if (material == ORE_CART || material == TRIP_HOOK || material == TRIPWIRE)
                grid.set(x, y, z, AIR);
        });
    }

    // Glow -------------------------------------------------------------------------------------------------------------

    private void glowSalt()
    {
        var lamps = new ArrayList<int[]>();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    var material = grid.material(x, y, z);
                    if (material == LANTERN || material == CHANDELIER || material == CANDLE)
                        lamps.add(new int[] { x, y, z });
                }
            }
        }
        for (int[] lamp : lamps)
        {
            for (int dy = -GLOW_RADIUS; dy <= GLOW_RADIUS; dy++)
            {
                for (int dz = -GLOW_RADIUS; dz <= GLOW_RADIUS; dz++)
                {
                    for (int dx = -GLOW_RADIUS; dx <= GLOW_RADIUS; dx++)
                    {
                        int x = lamp[0] + dx;
                        int y = lamp[1] + dy;
                        int z = lamp[2] + dz;
                        if (!grid.isInside(x, y, z) || !glows(grid.material(x, y, z)) || !facesOpen(x, y, z))
                            continue;
                        int ring = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
                        if (ring == GLOW_RADIUS && random.nextFloat() < GLOW_RAGGED_CHANCE)
                            continue;
                        grid.set(x, y, z, SALT_GLOW);
                    }
                }
            }
        }
    }

    /** Raw salt glows; carved and cut salt, floors and the pit rock between the halls don't. */
    static boolean glows(DungeonMaterial material)
    {
        return material == WALL || material == CEILING || material == ROCK_NATIVE;
    }

    private boolean facesOpen(int x, int y, int z)
    {
        for (int[] side : SIDES)
        {
            int nx = x + side[0];
            int ny = y + side[1];
            int nz = z + side[2];
            if (grid.isInside(nx, ny, nz) && !grid.material(nx, ny, nz).isCube())
                return true;
        }
        return false;
    }

    // Timber -----------------------------------------------------------------------------------------------------------

    private void rotTimber()
    {
        double chance = ROT_BASE + ROT_PER_DIFFICULTY * difficulty();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    if (grid.material(x, y, z) == PLANKS && !safe.test(x, y, z) && random.nextDouble() < chance)
                        grid.set(x, y, z, ROTTEN_TIMBER);
                }
            }
        }
    }

    // Firedamp ---------------------------------------------------------------------------------------------------------

    private void fillFiredamp()
    {
        int wanted = Math.max(1, POCKETS_PER_SIZE[blueprint.size().ordinal()] * (2 + difficulty()) / 4);
        var candidates = new ArrayList<DungeonRoom>();
        for (var room : rooms)
        {
            if (room != entryRoom && POCKET_ROOMS.contains(room.kind.name()))
                candidates.add(room);
        }
        // Lamp rooms first, the rest in a shuffled order, so the gas finds the lamps where it can
        java.util.Collections.shuffle(candidates, new java.util.Random(random.nextLong()));
        candidates.sort(Comparator.comparingInt(room -> POCKET_ROOMS.indexOf(room.kind.name()) == 0 ? 0 : 1));

        for (var room : candidates)
        {
            if (pockets.size() >= wanted)
                return;
            for (int attempt = 0; attempt < SEEP_ATTEMPTS; attempt++)
            {
                if (trySeep(room))
                    break;
            }
        }
    }

    private boolean trySeep(DungeonRoom room)
    {
        int x = room.minX() + 1 + random.nextInt(Math.max(1, room.maxX() - room.minX() - 1));
        int z = room.minZ() + 1 + random.nextInt(Math.max(1, room.maxZ() - room.minZ() - 1));
        for (int y = room.minY(); y < room.maxY(); y++)
        {
            if (!grid.isInside(x, y + 1, z))
                return false;
            var floor = grid.material(x, y, z);
            if ((floor == FLOOR || floor == FLOOR_TRIM) && grid.material(x, y + 1, z).isOpen())
                return tryPocket(x, y, z);
        }
        return false;
    }

    private boolean tryPocket(int seepX, int seepY, int seepZ)
    {
        if (Math.hypot(Math.hypot(seepX - entry[0], seepY - entry[1]), seepZ - entry[2]) < ENTRY_CLEARANCE)
            return false;

        var cells = new ArrayList<int[]>();
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        queue.add(new int[] { seepX, seepY + 1, seepZ });
        seen.add(key(seepX, seepY + 1, seepZ));
        while (!queue.isEmpty() && cells.size() < POCKET_MAX)
        {
            int[] cell = queue.poll();
            var material = grid.material(cell[0], cell[1], cell[2]);
            if (!holdsGas(material))
                continue;
            if (gassed.contains(key(cell[0], cell[1], cell[2])))
                return false;
            cells.add(cell);
            for (int[] side : SIDES)
            {
                int x = cell[0] + side[0];
                int y = cell[1] + side[1];
                int z = cell[2] + side[2];
                if (!grid.isInside(x, y, z) || y <= seepY || y > seepY + POCKET_HEIGHT
                    || Math.max(Math.abs(x - seepX), Math.abs(z - seepZ)) > POCKET_REACH || !seen.add(key(x, y, z)))
                    continue;
                queue.add(new int[] { x, y, z });
            }
        }
        if (cells.size() < POCKET_MIN || nearFlame(cells))
            return false;

        for (int[] cell : cells)
        {
            gassed.add(key(cell[0], cell[1], cell[2]));
            // The fill light would stand where a spark must go
            if (grid.material(cell[0], cell[1], cell[2]) == FILL_LIGHT)
                grid.set(cell[0], cell[1], cell[2], AIR);
        }
        grid.set(seepX, seepY, seepZ, FIREDAMP_SEEP);
        blueLamps(cells);
        pockets.add(new Pocket(seepX, seepY, seepZ, List.copyOf(cells)));
        return true;
    }

    /** Gas fills the open air of a hollow, never what stands in it. */
    static boolean holdsGas(DungeonMaterial material)
    {
        return material.isOpen();
    }

    /** An open flame burning in or right beside it would have lit it long ago. */
    private boolean nearFlame(List<int[]> cells)
    {
        for (int[] cell : cells)
        {
            for (int[] side : SIDES)
            {
                int x = cell[0] + side[0];
                int y = cell[1] + side[1];
                int z = cell[2] + side[2];
                if (grid.isInside(x, y, z) && grid.material(x, y, z) == CAMPFIRE)
                    return true;
            }
        }
        return false;
    }

    private void blueLamps(List<int[]> cells)
    {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] cell : cells)
        {
            minX = Math.min(minX, cell[0]);
            minY = Math.min(minY, cell[1]);
            minZ = Math.min(minZ, cell[2]);
            maxX = Math.max(maxX, cell[0]);
            maxY = Math.max(maxY, cell[1]);
            maxZ = Math.max(maxZ, cell[2]);
        }
        for (int y = minY - LAMP_REACH; y <= maxY + LAMP_REACH; y++)
        {
            for (int z = minZ - LAMP_REACH; z <= maxZ + LAMP_REACH; z++)
            {
                for (int x = minX - LAMP_REACH; x <= maxX + LAMP_REACH; x++)
                {
                    if (!grid.isInside(x, y, z))
                        continue;
                    short cell = grid.cell(x, y, z);
                    if (DungeonCell.material(cell) == LANTERN)
                        grid.set(x, y, z, FIREDAMP_LAMP, DungeonCell.facing(cell), DungeonCell.flipped(cell));
                }
            }
        }
    }

    private interface CellVisitor
    {
        void visit(int x, int y, int z);
    }

    private void forEachIn(DungeonRoom room, CellVisitor visitor)
    {
        for (int y = room.minY(); y <= room.maxY(); y++)
        {
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    if (grid.isInside(x, y, z))
                        visitor.visit(x, y, z);
                }
            }
        }
    }

    // The Penitent ----------------------------------------------------------------------------------------------------------------------

    /**
     * Stands the pits' Penitents in their firedamp, each in a pocket of its own on the gas's floor, with the pocket's height over it. Run once the mobs are
     * placed, on a random of its own, so the rest of the plan stays as it was. As many as the size keeps at the hardest, fewer below, never more than
     * there are pockets, and none where there are none.
     */
    static void standPenitents(DungeonBlueprint blueprint, DungeonGrid grid, List<Pocket> pockets, List<DungeonMobTable.Placement> mobs)
    {
        if (pockets.isEmpty())
            return;
        var penitentRandom = RandomSource.create(blueprint.seed() ^ PENITENT_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.min(pockets.size(),
                Math.max(1, PENITENTS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY)));
        var order = new ArrayList<>(pockets);
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, penitentRandom.nextInt(i + 1));

        int stood = 0;
        for (var pocket : order)
        {
            if (stood >= wanted)
                break;
            var floors = new ArrayList<int[]>();
            for (int[] cell : pocket.cells())
            {
                if (standsIn(grid, pocket, cell) && clearOf(mobs, cell))
                    floors.add(cell);
            }
            if (floors.isEmpty())
                continue;
            int[] at = floors.get(penitentRandom.nextInt(floors.size()));
            mobs.add(new DungeonMobTable.Placement(DungeonMob.PENITENT, at[0], at[1], at[2], net.minecraft.core.Direction.UP, 0));
            stood++;
        }
    }

    /** On the gas's floor, solid under it and the pocket's air over its head. */
    static boolean standsIn(DungeonGrid grid, Pocket pocket, int[] cell)
    {
        if (cell[1] != pocket.y() + 1)
            return false;
        var under = grid.material(cell[0], cell[1] - 1, cell[2]);
        if (!under.isCube() || under.isOpen())
            return false;
        for (int up = 0; up < PENITENT_HEADROOM; up++)
        {
            if (!grid.material(cell[0], cell[1] + up, cell[2]).isOpen())
                return false;
        }
        return true;
    }

    private static boolean clearOf(List<DungeonMobTable.Placement> mobs, int[] cell)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1;
            if (Math.abs(mob.x() - cell[0]) <= reach && Math.abs(mob.z() - cell[2]) <= reach && Math.abs(mob.y() - cell[1]) <= mob.mob().height)
                return false;
        }
        return true;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x1FFFFF) << 42 | ((long) y & 0x1FFFFF) << 21 | (long) z & 0x1FFFFF;
    }
}
