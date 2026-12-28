package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.cathedral.CenserSwing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Cathedral's hazards, set once its rooms and mobs are settled: censers hung from the naves' vaults to swing across them, a few lancets of the naves
 * and chapels broken through to let in a shaft of light, and racks of votive candles in the chapels and crypts. A censer swings over the walkway, as a
 * press beats over one, and is drawn rather than placed, so every way stays open and crossing is a question of timing. More stand in harder cathedrals,
 * never harder ones.
 * <p>
 * It draws from a random of its own, so the rest of a cathedral's layout is the same with or without them.
 */
final class CathedralHazards
{
    /** What was laid: each censer's anchor and the ordinal of the way it swings; each broken lancet and the way it faces; each rack. */
    record Laid(List<int[]> censers, List<int[]> lancets, List<int[]> racks)
    {
        static final Laid NONE = new Laid(List.of(), List.of(), List.of());
    }

    static final String NAVE = "nave";
    static final String CHAPEL = "chapel";
    static final String CRYPT = "crypt";
    /** Censers in one nave keep at least this far apart along it. */
    static final int CENSER_SPACING = 6;
    static final double ENTRY_CLEARANCE = 8;

    private static final long SALT = 0xCA7_4E0_2AL;
    private static final int CELL_MARGIN = 2;

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> censers = new ArrayList<>();
    private final List<int[]> lancets = new ArrayList<>();
    private final List<int[]> racks = new ArrayList<>();

    CathedralHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry,
                     List<DungeonMobTable.Placement> mobs)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.entry = entry;
        this.mobs = mobs;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    Laid lay()
    {
        int difficulty = Math.max(1, blueprint.difficulty());
        for (var room : rooms)
        {
            switch (room.kind.name())
            {
                case NAVE ->
                {
                    hangCensers(room, 1 + difficulty / 2);
                    breakLancets(room, difficulty >= 3 ? 2 : 1);
                }
                case CHAPEL ->
                {
                    if (difficulty >= 2 || random.nextBoolean())
                        breakLancets(room, 1);
                    setRacks(room, 1);
                }
                case CRYPT -> setRacks(room, 1 + (difficulty >= 3 ? random.nextInt(2) : 0));
                default -> { }
            }
        }
        return new Laid(censers, lancets, racks);
    }

    // Censers ---------------------------------------------------------------------------------------------------------------------------

    /**
     * Censers along the nave's middle, each from the vault right over it, swinging across the nave.
     */
    private void hangCensers(DungeonRoom room, int wanted)
    {
        boolean alongX = room.maxX() - room.minX() >= room.maxZ() - room.minZ();
        int from = alongX ? room.minX() : room.minZ();
        int to = alongX ? room.maxX() : room.maxZ();
        int across = alongX ? (room.minZ() + room.maxZ()) / 2 : (room.minX() + room.maxX()) / 2;
        // The swing runs across the nave
        var swings = alongX ? Direction.SOUTH : Direction.EAST;

        var spots = new ArrayList<Integer>();
        for (int along = from + 3; along <= to - 3; along++)
            spots.add(along);
        for (int i = spots.size() - 1; i > 0; i--)
            java.util.Collections.swap(spots, i, random.nextInt(i + 1));

        int hung = 0;
        var placed = new ArrayList<Integer>();
        for (int along : spots)
        {
            if (hung >= wanted)
                break;
            if (placed.stream().anyMatch(other -> Math.abs(other - along) < CENSER_SPACING))
                continue;
            int x = alongX ? along : across;
            int z = alongX ? across : along;
            if (tryCenser(room, x, z, swings))
            {
                placed.add(along);
                hung++;
            }
        }
    }

    private boolean tryCenser(DungeonRoom room, int x, int z, Direction swings)
    {
        // The vault: the lowest solid cell with open air under it, coming down from over the room
        int anchor = -1;
        for (int y = room.maxY() + CELL_MARGIN; y > room.minY(); y--)
        {
            if (!grid.isInside(x, y, z) || !grid.isInside(x, y - 1, z))
                continue;
            var material = grid.material(x, y, z);
            if (material.isAnchor() && material.isCube() && grid.material(x, y - 1, z).isOpen())
            {
                anchor = y;
                break;
            }
        }
        if (anchor < 0)
            return false;
        int foot = anchor - 1;
        while (foot > room.minY() - CELL_MARGIN && grid.isInside(x, foot - 1, z) && grid.material(x, foot - 1, z).isPassable())
            foot--;
        // A runner or litter lies on the floor and doesn't count as it
        double floor = foot;
        double length = anchor - (floor + CenserSwing.BOB_HEIGHT);
        if (length < CenserSwing.MIN_LENGTH || length > CenserSwing.MOST_LENGTH || !farFromEntry(x, foot, z) || !clearOfMobs(x, anchor - 1, anchor - 1, z))
            return false;

        double amplitude = CenserSwing.clearAmplitude(this::isSolid, x + 0.5, anchor, z + 0.5, swings.getStepX(), swings.getStepZ(), length);
        if (amplitude <= 0)
            return false;
        grid.set(x, anchor, z, CENSER, swings);
        censers.add(new int[] { x, anchor, z, swings.ordinal() });
        return true;
    }

    /** Anything a censer or its chain would pass through: all but open air, and the edge of the dungeon. */
    private boolean isSolid(int x, int y, int z)
    {
        return !grid.isInside(x, y, z) || !grid.material(x, y, z).isOpen();
    }

    // Lancets ---------------------------------------------------------------------------------------------------------------------------

    /**
     * Breaks through the lowest pane of a few of the room's lancets, each facing the open room before it.
     */
    private void breakLancets(DungeonRoom room, int wanted)
    {
        var candidates = new ArrayList<int[]>();
        for (int y = room.minY(); y <= room.maxY(); y++)
        {
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    if (!grid.isInside(x, y - 1, z) || grid.material(x, y, z) != WINDOW || grid.material(x, y - 1, z) == WINDOW)
                        continue;
                    var into = inward(room, x, y, z);
                    if (into != null && floorBelow(x + into.getStepX(), y, z + into.getStepZ()) >= 0)
                        candidates.add(new int[] { x, y, z, into.ordinal() });
                }
            }
        }
        for (int i = candidates.size() - 1; i > 0; i--)
            java.util.Collections.swap(candidates, i, random.nextInt(i + 1));
        int broken = 0;
        for (var lancet : candidates)
        {
            if (broken >= wanted)
                break;
            // Not two side by side: a lancet three panes wide gives one shaft
            if (lancets.stream().anyMatch(other -> Math.abs(other[0] - lancet[0]) + Math.abs(other[2] - lancet[2]) < 3 && Math.abs(other[1] - lancet[1]) < 4))
                continue;
            grid.set(lancet[0], lancet[1], lancet[2], BROKEN_LANCET, Direction.values()[lancet[3]]);
            lancets.add(lancet);
            broken++;
        }
    }

    /** The way into the room from a pane in its wall: the side with open air inside the room, the other side out of it or shut. */
    private Direction inward(DungeonRoom room, int x, int y, int z)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            int ix = x + side.getStepX(), iz = z + side.getStepZ();
            int ox = x - side.getStepX(), oz = z - side.getStepZ();
            boolean inRoom = ix >= room.minX() && ix <= room.maxX() && iz >= room.minZ() && iz <= room.maxZ();
            if (!inRoom || !grid.isInside(ix, y, iz) || !grid.material(ix, y, iz).isOpen())
                continue;
            boolean outsideOpen = grid.isInside(ox, y, oz) && grid.material(ox, y, oz).isOpen()
                                  && ox >= room.minX() && ox <= room.maxX() && oz >= room.minZ() && oz <= room.maxZ();
            if (!outsideOpen)
                return side;
        }
        return null;
    }

    /** The y of the first cell with something under it, coming down from y in a column, or -1 if it falls too far. */
    private int floorBelow(int x, int y, int z)
    {
        for (int foot = y; foot > y - 6; foot--)
        {
            if (!grid.isInside(x, foot - 1, z))
                return -1;
            if (!grid.material(x, foot - 1, z).isPassable())
                return foot;
        }
        return -1;
    }

    // Votive racks ----------------------------------------------------------------------------------------------------------------------

    /**
     * Racks on the room's floor, off its walkways, with room over them.
     */
    private void setRacks(DungeonRoom room, int wanted)
    {
        int set = 0;
        for (int attempt = 0; attempt < 60 && set < wanted; attempt++)
        {
            int x = room.minX() + 1 + random.nextInt(Math.max(1, room.maxX() - room.minX() - 1));
            int z = room.minZ() + 1 + random.nextInt(Math.max(1, room.maxZ() - room.minZ() - 1));
            for (int y = room.minY() - CELL_MARGIN + 1; y <= room.maxY(); y++)
            {
                if (!grid.isInside(x, y - 1, z) || !grid.isInside(x, y + 1, z))
                    continue;
                if (!grid.material(x, y, z).isOpen() || !grid.material(x, y + 1, z).isOpen() || safe.test(x, y, z) || safe.test(x, y + 1, z))
                    continue;
                if (!FoundryHazards.isPlainFloor(grid.material(x, y - 1, z)) || !clearOfMobs(x, y, y + 1, z) || !clearOfRacks(x, y, z)
                    || isBeforeLancet(x, y, z) || isBeforeLancet(x, y + 1, z))
                    continue;
                grid.set(x, y, z, VOTIVE_RACK);
                racks.add(new int[] { x, y, z });
                set++;
                break;
            }
        }
    }

    private boolean clearOfRacks(int x, int y, int z)
    {
        return racks.stream().noneMatch(other -> Math.abs(other[0] - x) < 3 && Math.abs(other[2] - z) < 3 && Math.abs(other[1] - y) < 3);
    }

    /** Whether this is the cell a broken lancet lets its light in through. */
    private boolean isBeforeLancet(int x, int y, int z)
    {
        return lancets.stream().anyMatch(lancet ->
        {
            var into = Direction.values()[lancet[3]];
            return lancet[0] + into.getStepX() == x && lancet[1] == y && lancet[2] + into.getStepZ() == z;
        });
    }

    // Shared ----------------------------------------------------------------------------------------------------------------------------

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

    // The Cantor -------------------------------------------------------------------------------------------------------------------------

    private static final long CANTOR_SALT = 0xCA7_C4_A70L;
    private static final int[] CANTORS_PER_SIZE = { 1, 2, 3 };
    /** The rooms it sings in, in the order it favours them. */
    static final List<String> CANTOR_ROOMS = List.of(NAVE, CHAPEL, "cloister", CRYPT);
    public static final int CANTOR_HEADROOM = 3;
    public static final double CANTOR_FROM_ENTRY = 12;
    /** How many Fallen it wants within earshot of where it stands, so it has a choir to lead. */
    static final int CANTOR_CHOIR = 2;
    private static final int CANTOR_MOB_CLEARANCE = 1;
    private static final int CANTOR_ATTEMPTS = 40;
    private static final int CANTOR_FLOOR_REACH = 2;

    /**
     * Stands the Cantors, on a random of their own once every other mob is placed: in the naves first, then the chapels, cloisters and crypts, each where
     * the most Fallen stand within its earshot, on top of the mob budget as the Treants are.
     */
    static void standCantors(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs)
    {
        var random = RandomSource.create(blueprint.seed() ^ CANTOR_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.max(1, CANTORS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY));
        var order = new ArrayList<>(rooms);
        for (int i = order.size() - 1; i > 0; i--)
            Collections.swap(order, i, random.nextInt(i + 1));
        order.sort(Comparator.comparingInt(room -> CANTOR_ROOMS.contains(room.kind.name()) ? CANTOR_ROOMS.indexOf(room.kind.name()) : CANTOR_ROOMS.size()));

        int stood = 0;
        int[] fallback = null;
        int fallbackChoir = -1;
        for (var room : order)
        {
            if (stood >= wanted)
                return;
            int[] at = cantorSite(grid, room, entry, mobs, random);
            if (at == null)
                continue;
            int choir = choirAround(mobs, at);
            if (choir < CANTOR_CHOIR)
            {
                if (choir > fallbackChoir)
                {
                    fallback = at;
                    fallbackChoir = choir;
                }
                continue;
            }
            mobs.add(new DungeonMobTable.Placement(DungeonMob.CANTOR, at[0], at[1], at[2], Direction.UP, 0));
            stood++;
        }
        // A cathedral too thin of Fallen still has its singer, where the most of them gather
        if (stood == 0 && fallback != null)
            mobs.add(new DungeonMobTable.Placement(DungeonMob.CANTOR, fallback[0], fallback[1], fallback[2], Direction.UP, 0));
    }

    /** Of a few spots tried in the room, the one with the most Fallen within earshot. */
    private static int[] cantorSite(DungeonGrid grid, DungeonRoom room, int[] entry, List<DungeonMobTable.Placement> mobs, RandomSource random)
    {
        int[] best = null;
        int bestChoir = -1;
        for (int attempt = 0; attempt < CANTOR_ATTEMPTS; attempt++)
        {
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.minY() - CANTOR_FLOOR_REACH; y <= room.maxY(); y++)
            {
                if (!standsCantor(grid, x, y, z) || !clearOfCantorMobs(mobs, x, y, z))
                    continue;
                double dx = x - entry[0];
                double dy = y - entry[1];
                double dz = z - entry[2];
                if (dx * dx + dy * dy + dz * dz < CANTOR_FROM_ENTRY * CANTOR_FROM_ENTRY)
                    continue;
                int[] at = { x, y, z };
                int choir = choirAround(mobs, at);
                if (choir > bestChoir)
                {
                    best = at;
                    bestChoir = choir;
                }
                break;
            }
        }
        return best;
    }

    /** How many Fallen stand within its earshot. */
    static int choirAround(List<DungeonMobTable.Placement> mobs, int[] at)
    {
        int choir = 0;
        double reach = net.voxelindustry.voidheart.common.content.cathedral.CantorChant.EARSHOT;
        for (var mob : mobs)
        {
            if (mob.mob().family != DungeonMob.Family.FALLEN || mob.mob() == DungeonMob.CANTOR)
                continue;
            double dx = mob.x() - at[0];
            double dy = mob.y() - at[1];
            double dz = mob.z() - at[2];
            if (dx * dx + dy * dy + dz * dz <= reach * reach)
                choir++;
        }
        return choir;
    }

    /** Firm floor under it and open air for its whole height. */
    static boolean standsCantor(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        if (floor.isOpen() || !floor.isCube())
            return false;
        for (int up = 0; up < CANTOR_HEADROOM; up++)
        {
            if (!grid.isInside(x, y + up, z) || !grid.material(x, y + up, z).isOpen())
                return false;
        }
        return true;
    }

    private static boolean clearOfCantorMobs(List<DungeonMobTable.Placement> mobs, int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1 + CANTOR_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= Math.max(mob.mob().height, CANTOR_HEADROOM))
                return false;
        }
        return true;
    }
}
