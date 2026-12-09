package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Void Temple's hazards, laid once its rooms and mobs are settled. Some monoliths of its colonnades and shrines open an eye in the face they turn to
 * the room. Patches of vein in its floors breathe, the ones its halls already hold first, then new ones where a breath would lift a player to a ledge.
 * Some floor of its walkways phases, each patch over a pit one block deep dug under it, so whatever falls through lands within reach and is lifted back as
 * the floor returns. Each vein and masonry patch lies inside one four-by-four cell of the lattice, so its blocks share one clock in the world.
 * <p>
 * Nothing lands on a stair, near where players arrive or where a mob stands. More of each come in harder temples, never harder ones. It draws from a
 * random of its own, so the rest of a temple's layout is the same with or without them.
 */
public final class TempleHazards
{
    public static final double ENTRY_CLEARANCE = 10;
    public static final int MONOLITH_SPACING = 6;
    /** How much open floor must lie before a monolith's face for its eye to be worth opening there. */
    public static final int LEAST_VIEW = 3;
    /** Open cells a breathing vein needs over it, so it lies in a room rather than under a low ceiling. */
    public static final int LEAST_OPEN_OVER_VEIN = 4;
    /** Phasing masonry only lies in patches at least this large, so a gap is worth timing and not merely stepped around. */
    public static final int LEAST_TILES = 3;
    /** The cells of the lattice a patch lies inside, in blocks across. */
    public static final int PATCH_CELL = 4;
    /** How far below a ledge a new vein patch may lie for its breath to carry a player onto it. */
    public static final int LEAST_LEDGE = 3;
    public static final int MOST_LEDGE = 6;

    private static final long SALT = 0x7E3B_1E55L;
    private static final int[] MONOLITHS_PER_SIZE = { 2, 4, 8 };
    private static final int[] VEIN_PATCHES_PER_SIZE = { 2, 4, 7 };
    private static final int[] MASONRY_PATCHES_PER_SIZE = { 1, 3, 6 };
    /** A floor this far under or over a room's base is still its floor, where the void sagged or lifted it. */
    private static final int FLOOR_REACH = 2;
    private static final int MOST_VIEW = 6;

    /**
     * What was laid: each watching monolith as x, y, z and the ordinal of the way it faces; each breathing vein and phasing tile as x, y, z.
     */
    public record Laid(List<int[]> monoliths, List<int[]> veins, List<int[]> tiles)
    {
        public static final Laid NONE = new Laid(List.of(), List.of(), List.of());
    }

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final DepthsReef.CellTest walkwayFloor;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> monoliths = new ArrayList<>();
    private final List<int[]> veins = new ArrayList<>();
    private final List<int[]> tiles = new ArrayList<>();

    TempleHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, DepthsReef.CellTest walkwayFloor,
                  int[] entry, List<DungeonMobTable.Placement> mobs)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.walkwayFloor = walkwayFloor;
        this.entry = entry;
        this.mobs = mobs;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    Laid lay()
    {
        if (rooms.isEmpty())
            return Laid.NONE;
        openEyes();
        breatheVeins();
        phaseMasonry();
        return new Laid(List.copyOf(monoliths), List.copyOf(veins), List.copyOf(tiles));
    }

    private int wanted(int[] perSize)
    {
        return Math.max(1, perSize[blueprint.size().ordinal()] * (2 + Math.max(1, blueprint.difficulty())) / 4);
    }

    private <T> void shuffle(List<T> list)
    {
        for (int i = list.size() - 1; i > 0; i--)
            java.util.Collections.swap(list, i, random.nextInt(i + 1));
    }

    // Watching monoliths ------------------------------------------------------------------------------------------------

    private void openEyes()
    {
        var candidates = new ArrayList<int[]>();
        for (var room : rooms)
        {
            for (int y = room.minY() - FLOOR_REACH + 2; y <= room.maxY(); y++)
            {
                for (int z = room.minZ() + 1; z < room.maxZ(); z++)
                {
                    for (int x = room.minX() + 1; x < room.maxX(); x++)
                    {
                        var eye = eyeAt(x, y, z);
                        if (eye != null)
                            candidates.add(eye);
                    }
                }
            }
        }
        shuffle(candidates);
        // One monolith in three at most: the rest stay blind, so an eye is a thing to look out for
        int wanted = Math.min(wanted(MONOLITHS_PER_SIZE), Math.max(1, candidates.size() / 3));
        for (var eye : candidates)
        {
            if (monoliths.size() >= wanted)
                break;
            if (!farFromEntry(eye[0], eye[1], eye[2]) || !spaced(monoliths, eye, MONOLITH_SPACING))
                continue;
            grid.set(eye[0], eye[1], eye[2], WATCHING_MONOLITH, Direction.values()[eye[3]]);
            monoliths.add(eye);
        }
    }

    /**
     * A monolith's eye goes one block over the base of a column at least two high, facing whichever way the most open floor lies before it.
     */
    private int[] eyeAt(int x, int y, int z)
    {
        if (!grid.isInside(x, y - 2, z) || grid.material(x, y, z) != MONOLITH || grid.material(x, y - 1, z) != MONOLITH
                || grid.material(x, y - 2, z) == MONOLITH)
            return null;
        Direction best = null;
        int bestView = LEAST_VIEW - 1;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            int view = 0;
            while (view < MOST_VIEW && isOpenAt(x + side.getStepX() * (view + 1), y, z + side.getStepZ() * (view + 1))
                    && isOpenAt(x + side.getStepX() * (view + 1), y - 1, z + side.getStepZ() * (view + 1)))
                view++;
            if (view > bestView)
            {
                bestView = view;
                best = side;
            }
        }
        return best == null ? null : new int[] { x, y, z, best.ordinal() };
    }

    // Breathing veins ---------------------------------------------------------------------------------------------------

    private void breatheVeins()
    {
        int wanted = wanted(VEIN_PATCHES_PER_SIZE);
        // The patches its halls already hold breathe first, then new ones under ledges
        var found = new ArrayList<List<int[]>>(patches(this::isVeinSpot).values());
        shuffle(found);
        var ledges = new ArrayList<List<int[]>>(patches(this::isLedgeSpot).values());
        shuffle(ledges);
        found.addAll(ledges);
        var taken = new ArrayList<int[]>();
        for (var patch : found)
        {
            if (taken.size() >= wanted)
                break;
            var first = patch.getFirst();
            if (patch.size() < 2 || !farFromEntry(first[0], first[1], first[2]) || isTaken(taken, first))
                continue;
            boolean clear = true;
            for (var cell : patch)
                clear &= clearOfMobs(cell[0], cell[1] + 1, cell[1] + 1, cell[2]);
            if (!clear)
                continue;
            // A new patch takes at most two by two of its cell, so the breath is a spot to step onto or around, not a whole floor
            var laid = patch.get(0)[3] == 1 ? squareOf(patch) : patch;
            // Every cell is checked, not only the first, so no part of a patch breathes within the entry's clearance
            if (touches(laid, veins) || laid.stream().anyMatch(cell -> !farFromEntry(cell[0], cell[1], cell[2])))
                continue;
            for (var cell : laid)
            {
                grid.set(cell[0], cell[1], cell[2], BREATHING_VEIN);
                veins.add(new int[] { cell[0], cell[1], cell[2] });
            }
            taken.add(first);
        }
    }

    /**
     * Groups every cell the test accepts by the cell of the lattice it lies in, at its height.
     */
    private Map<Long, List<int[]>> patches(CellSpot spot)
    {
        var patches = new LinkedHashMap<Long, List<int[]>>();
        for (var room : rooms)
        {
            for (int y = room.minY() - FLOOR_REACH; y <= room.minY() + FLOOR_REACH; y++)
            {
                for (int z = room.minZ() + 1; z < room.maxZ(); z++)
                {
                    for (int x = room.minX() + 1; x < room.maxX(); x++)
                    {
                        int kind = spot.test(x, y, z);
                        if (kind < 0)
                            continue;
                        long key = ((long) Math.floorDiv(x, PATCH_CELL) << 40) ^ ((long) y << 20) ^ Math.floorDiv(z, PATCH_CELL);
                        patches.computeIfAbsent(key, k -> new ArrayList<>()).add(new int[] { x, y, z, kind });
                    }
                }
            }
        }
        return patches;
    }

    private interface CellSpot
    {
        /** @return the kind of spot, or -1 when none */
        int test(int x, int y, int z);
    }

    /** A vein already in a floor, with room over it. */
    private int isVeinSpot(int x, int y, int z)
    {
        var material = grid.material(x, y, z);
        return (material == VEIN || material == VEIN_WRITHING) && isOpenOver(x, y, z, LEAST_OPEN_OVER_VEIN) ? 0 : -1;
    }

    /** Plain floor with the whole lift open over it and a ledge beside it within the lift's reach. */
    private int isLedgeSpot(int x, int y, int z)
    {
        if (!isPlainFloor(grid.material(x, y, z)) || !isOpenOver(x, y, z, MOST_LEDGE + 1))
            return -1;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            for (int reach = 1; reach <= 2; reach++)
            {
                int lx = x + side.getStepX() * reach, lz = z + side.getStepZ() * reach;
                for (int up = LEAST_LEDGE; up <= MOST_LEDGE; up++)
                {
                    if (!grid.isInside(lx, y + up + 2, lz))
                        continue;
                    var ledge = grid.material(lx, y + up, lz);
                    if (ledge.isCube() && !ledge.isOpen() && grid.material(lx, y + up + 1, lz).isOpen() && grid.material(lx, y + up + 2, lz).isOpen())
                        return 1;
                }
            }
        }
        return -1;
    }

    /** The two-by-two square of a new patch's cells holding its first cell, keeping only cells the patch has. */
    private static List<int[]> squareOf(List<int[]> patch)
    {
        var first = patch.getFirst();
        var square = new ArrayList<int[]>();
        for (var cell : patch)
        {
            if (cell[0] - first[0] >= 0 && cell[0] - first[0] < 2 && cell[2] - first[2] >= 0 && cell[2] - first[2] < 2)
                square.add(cell);
        }
        return square;
    }

    /**
     * Whether a patch would lie against one already laid in the next cell, which would look like one patch breathing or fading on two clocks.
     */
    private static boolean touches(List<int[]> patch, List<int[]> laid)
    {
        for (var cell : patch)
        {
            for (var other : laid)
            {
                if (other[1] == cell[1] && Math.abs(other[0] - cell[0]) + Math.abs(other[2] - cell[2]) <= 1)
                    return true;
            }
        }
        return false;
    }

    private static boolean isTaken(List<int[]> taken, int[] cell)
    {
        for (var other : taken)
        {
            if (Math.floorDiv(other[0], PATCH_CELL) == Math.floorDiv(cell[0], PATCH_CELL) && other[1] == cell[1]
                    && Math.floorDiv(other[2], PATCH_CELL) == Math.floorDiv(cell[2], PATCH_CELL))
                return true;
        }
        return false;
    }

    // Phasing masonry ---------------------------------------------------------------------------------------------------

    private void phaseMasonry()
    {
        int wanted = wanted(MASONRY_PATCHES_PER_SIZE);
        var patches = new ArrayList<List<int[]>>(patches(this::isMasonrySpot).values());
        shuffle(patches);
        int laid = 0;
        for (var patch : patches)
        {
            if (laid >= wanted)
                break;
            if (patch.size() < LEAST_TILES || touches(patch, tiles))
                continue;
            for (var cell : patch)
            {
                grid.set(cell[0], cell[1], cell[2], PHASING_TILE);
                // The pit a fall lands in, one block deep: shallow enough that the returning tile lifts out whatever is in it
                grid.set(cell[0], cell[1] - 1, cell[2], AIR);
                tiles.add(new int[] { cell[0], cell[1], cell[2] });
            }
            laid++;
        }
    }

    /**
     * Walkway floor of the temple's own over solid fill that can be dug a block down onto a solid floor, away from stairs, the arrival and mobs.
     */
    private int isMasonrySpot(int x, int y, int z)
    {
        if (!grid.isInside(x, y - 2, z) || !grid.isInside(x, y + 2, z) || !walkwayFloor.test(x, y, z) || !isPlainFloor(grid.material(x, y, z)))
            return -1;
        if (!grid.material(x, y + 1, z).isOpen() || !grid.material(x, y + 2, z).isOpen())
            return -1;
        var pit = grid.material(x, y - 1, z);
        var bed = grid.material(x, y - 2, z);
        if (!isFill(pit) || safe.test(x, y - 1, z) || !bed.isCube() || bed.isOpen())
            return -1;
        if (!farFromEntry(x, y, z) || nearStairs(x, y, z) || !clearOfMobs(x, y - 1, y + 1, z))
            return -1;
        return 0;
    }

    private static boolean isFill(DungeonMaterial material)
    {
        return switch (material)
        {
            case WALL, WALL_TRIM, ROCK, ROCK_NATIVE, FLOOR, FLOOR_TRIM, PANEL, CEILING, VEIN, VEIN_WRITHING -> true;
            default -> false;
        };
    }

    /** Whether a stair or slab lies beside or over the cell, where a flight lands on the walkway or leaves it. */
    private boolean nearStairs(int x, int y, int z)
    {
        for (int dy = -1; dy <= 2; dy++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int dx = -1; dx <= 1; dx++)
                {
                    if (!grid.isInside(x + dx, y + dy, z + dz))
                        continue;
                    switch (grid.material(x + dx, y + dy, z + dz))
                    {
                        case STAIRS, SLAB, METAL_STAIRS, METAL_SLAB, ROOF_STAIRS, ROOF_SLAB -> {
                            return true;
                        }
                        default -> { }
                    }
                }
            }
        }
        return false;
    }

    // Shared ------------------------------------------------------------------------------------------------------------

    private static boolean isPlainFloor(DungeonMaterial material)
    {
        return switch (material)
        {
            case FLOOR, FLOOR_TRIM, PANEL -> true;
            default -> false;
        };
    }

    private boolean isOpenAt(int x, int y, int z)
    {
        return grid.isInside(x, y, z) && grid.material(x, y, z).isOpen();
    }

    private boolean isOpenOver(int x, int y, int z, int height)
    {
        for (int up = 1; up <= height; up++)
        {
            if (!isOpenAt(x, y + up, z))
                return false;
        }
        return true;
    }

    private static boolean spaced(List<int[]> others, int[] cell, int spacing)
    {
        for (var other : others)
        {
            if (Math.abs(other[0] - cell[0]) < spacing && Math.abs(other[1] - cell[1]) < spacing && Math.abs(other[2] - cell[2]) < spacing)
                return false;
        }
        return true;
    }

    private boolean clearOfMobs(int x, int bottom, int top, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && mob.y() <= top && mob.y() + mob.mob().height >= bottom)
                return false;
        }
        return true;
    }

    private boolean farFromEntry(int x, int y, int z)
    {
        double dx = x - entry[0];
        double dy = y - entry[1];
        double dz = z - entry[2];
        return dx * dx + dy * dy + dz * dz > ENTRY_CLEARANCE * ENTRY_CLEARANCE;
    }

    // The Undertow -------------------------------------------------------------------------------------------------------------------------

    private static final long UNDERTOW_SALT = 0x0D7E_A10FL;
    private static final int[] UNDERTOWS_PER_SIZE = { 1, 2, 3 };
    /** Open cells it needs over the floor to hang in, and to either side so it isn't wedged in a passage. */
    public static final int UNDERTOW_HEADROOM = 4;
    public static final int UNDERTOW_BREADTH = 1;
    public static final int UNDERTOW_CRAMPED_HEADROOM = 3;
    public static final double UNDERTOW_FROM_ENTRY = 12;
    /** How far round it counts the veins and phasing floor its breath can drag a player over, and how much more a tile weighs than a vein. */
    public static final double UNDERTOW_HAZARD_REACH = 8;
    private static final int TILE_WEIGHT = 2;
    private static final int UNDERTOW_MOB_CLEARANCE = 1;
    private static final int UNDERTOW_ATTEMPTS = 40;
    private static final int UNDERTOW_FLOOR_REACH = 2;
    /** Two Undertows never hang closer than this, so their breaths don't pull against each other. */
    public static final double UNDERTOW_SPACING = 16;

    /**
     * Sets the Undertows adrift, on a random of their own once every other mob and hazard is placed: in the rooms whose floor breathes and phases most
     * within its reach, so its pull drags players over gaps and its throw meets a vein's lift, on top of the mob budget as the Treants are. A temple with
     * no such floor still gets one, and one with no room wide and high enough gets one where its own height fits.
     */
    static void standUndertows(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs,
                               Laid laid)
    {
        var random = RandomSource.create(blueprint.seed() ^ UNDERTOW_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.max(1, UNDERTOWS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY));

        // The best spot each room offers, then the rooms by how much hazard lies round that spot
        var sites = new ArrayList<int[]>();
        for (var room : rooms)
        {
            int[] site = undertowSite(grid, room, entry, mobs, laid, random, false);
            if (site != null)
                sites.add(site);
        }
        if (sites.isEmpty())
        {
            for (var room : rooms)
            {
                int[] site = undertowSite(grid, room, entry, mobs, laid, random, true);
                if (site != null)
                    sites.add(site);
            }
        }
        sites.sort((a, b) -> Integer.compare(b[3], a[3]));

        var stood = new ArrayList<int[]>();
        for (var site : sites)
        {
            if (stood.size() >= wanted)
                break;
            boolean crowded = false;
            for (var other : stood)
            {
                double dx = other[0] - site[0], dy = other[1] - site[1], dz = other[2] - site[2];
                if (dx * dx + dy * dy + dz * dz < UNDERTOW_SPACING * UNDERTOW_SPACING)
                    crowded = true;
            }
            if (crowded)
                continue;
            mobs.add(new DungeonMobTable.Placement(DungeonMob.UNDERTOW, site[0], site[1], site[2], Direction.UP, 0));
            stood.add(site);
        }
    }

    /** Of a few spots tried in the room, the one with the most hazard within its reach, as x, y, z and that score. */
    private static int[] undertowSite(DungeonGrid grid, DungeonRoom room, int[] entry, List<DungeonMobTable.Placement> mobs, Laid laid, RandomSource random,
                                      boolean cramped)
    {
        int[] best = null;
        for (int attempt = 0; attempt < UNDERTOW_ATTEMPTS; attempt++)
        {
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.minY() - UNDERTOW_FLOOR_REACH; y <= room.maxY(); y++)
            {
                if (!(cramped ? fitsUndertow(grid, x, y, z) : hangsUndertow(grid, x, y, z)) || !clearOfUndertowMobs(mobs, x, y, z))
                    continue;
                double dx = x - entry[0];
                double dy = y - entry[1];
                double dz = z - entry[2];
                if (dx * dx + dy * dy + dz * dz < UNDERTOW_FROM_ENTRY * UNDERTOW_FROM_ENTRY)
                    continue;
                int score = hazardAround(laid, x, y, z);
                if (best == null || score > best[3])
                    best = new int[] { x, y, z, score };
                break;
            }
        }
        return best;
    }

    /** How much breathing and phasing floor lies within its reach, a tile counting more than a vein. */
    static int hazardAround(Laid laid, int x, int y, int z)
    {
        int score = 0;
        for (var tile : laid.tiles())
        {
            if (within(tile, x, y, z, UNDERTOW_HAZARD_REACH))
                score += TILE_WEIGHT;
        }
        for (var vein : laid.veins())
        {
            if (within(vein, x, y, z, UNDERTOW_HAZARD_REACH))
                score++;
        }
        return score;
    }

    private static boolean within(int[] at, int x, int y, int z, double reach)
    {
        double dx = at[0] - x, dy = at[1] - y, dz = at[2] - z;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    /** Firm floor under it and open air over it, its own column and those beside it, to hang in. */
    static boolean hangsUndertow(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        // Never over the temple's moving floor, as no mob is
        if (floor.isOpen() || !floor.isCube() || floor == PHASING_TILE || floor == BREATHING_VEIN)
            return false;
        for (int dx = -UNDERTOW_BREADTH; dx <= UNDERTOW_BREADTH; dx++)
        {
            for (int dz = -UNDERTOW_BREADTH; dz <= UNDERTOW_BREADTH; dz++)
            {
                int height = dx == 0 && dz == 0 ? UNDERTOW_HEADROOM : UNDERTOW_HEADROOM - 1;
                for (int up = dx == 0 && dz == 0 ? 0 : 1; up < height; up++)
                {
                    if (!grid.isInside(x + dx, y + up, z + dz) || !grid.material(x + dx, y + up, z + dz).isOpen())
                        return false;
                }
            }
        }
        return true;
    }

    /** Firm floor under it and only its own height open over it, for a temple with no room to spare. */
    static boolean fitsUndertow(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        // Never over the temple's moving floor, as no mob is
        if (floor.isOpen() || !floor.isCube() || floor == PHASING_TILE || floor == BREATHING_VEIN)
            return false;
        for (int up = 0; up < UNDERTOW_CRAMPED_HEADROOM; up++)
        {
            if (!grid.isInside(x, y + up, z) || !grid.material(x, y + up, z).isOpen())
                return false;
        }
        return true;
    }

    private static boolean clearOfUndertowMobs(List<DungeonMobTable.Placement> mobs, int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1 + UNDERTOW_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= Math.max(mob.mob().height, UNDERTOW_HEADROOM))
                return false;
        }
        return true;
    }
}
