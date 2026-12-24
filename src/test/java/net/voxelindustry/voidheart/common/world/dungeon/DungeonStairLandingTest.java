package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.DungeonKit;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every flight's top tread leads straight onto a floor level with it, and its foot is stepped onto from a floor a block below.
 */
class DungeonStairLandingTest
{
    private static boolean isTread(short cell)
    {
        var material = DungeonCell.material(cell);
        return (material == STAIRS || material == METAL_STAIRS) && !DungeonCell.flipped(cell) && DungeonCell.facing(cell).getAxis().isHorizontal();
    }

    private static boolean treadAt(DungeonGrid grid, int x, int y, int z, Direction facing)
    {
        if (!grid.isInside(x, y, z))
            return false;
        short cell = grid.cell(x, y, z);
        return isTread(cell) && DungeonCell.facing(cell) == facing;
    }

    private static boolean supports(DungeonMaterial below)
    {
        return !below.isPassable() && below != FENCE && below != WOOD_FENCE && below != METAL_WALL && below != GRATE && below != TEMPLATE;
    }

    record Failure(DungeonBlueprint blueprint, String end, String kind, String source, int x, int y, int z, Direction facing, String detail)
    {
    }

    @Test
    void everyFlight_leadsOntoLevelFloorAtBothEnds()
    {
        var failures = new ArrayList<Failure>();
        Map<String, int[]> perTheme = new TreeMap<>();
        for (var size : DungeonSize.values())
        {
            int seeds = size == DungeonSize.LARGE ? 2 : size == DungeonSize.MEDIUM ? 6 : 12;
            for (var theme : DungeonTheme.values())
            {
                if (!theme.comesIn(size))
                    continue;
                for (var layout : DungeonLayout.values())
                {
                    for (int seed = 0; seed < seeds; seed++)
                    {
                        var blueprint = new DungeonBlueprint(size, theme, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 7919L * seed + theme.ordinal() + 101);
                        var plan = DungeonPlan.generate(blueprint);
                        var key = theme + "/" + (blueprint.isBuried() ? "buried" : "floating");
                        var counts = perTheme.computeIfAbsent(key, k -> new int[4]);
                        counts[0]++;
                        probe(plan, failures, counts);
                    }
                }
            }
        }

        var bySource = new TreeMap<String, Integer>();
        for (var failure : failures)
        {
            var key = failure.blueprint().theme() + "/" + (failure.blueprint().isBuried() ? "buried" : "floating") + " " + failure.end() + " " + failure.kind() + " in "
                      + failure.source();
            bySource.merge(key, 1, Integer::sum);
        }
        var report = new StringBuilder("\n== per theme: plans, flight tops reached, then tops/feet with air ahead and level floor one block on (the reported gap), tops left in midair, tops turning off sideways ==\n");
        int tops = 0;
        int gaps = 0;
        for (var entry : perTheme.entrySet())
        {
            var key = entry.getKey();
            var counts = entry.getValue();
            tops += counts[1];
            long topGap = count(failures, key, "top", "GAP_FLOOR_ONE_ON");
            gaps += (int) topGap;
            report.append(String.format("%-20s plans %3d tops %5d | top-gap-one %3d foot-gap-one %3d | top-dead %3d | top-side %3d%n", key, counts[0], counts[1], topGap,
                    count(failures, key, "foot", "GAP_FLOOR_ONE_ON"), count(failures, key, "top", "GAP_DEAD"), count(failures, key, "top", "GAP_SIDE_EXIT")));
        }
        report.append(String.format("total tops %d, top-gap-one %d%n", tops, gaps));
        report.append("== failures by source ==\n");
        bySource.forEach((key, count) -> report.append(String.format("%5d %s%n", count, key)));
        report.append("== examples ==\n");
        var shown = new HashSet<String>();
        for (var failure : failures)
        {
            var key = failure.blueprint().theme() + failure.end() + failure.kind() + failure.source();
            if (failure.kind().equals("GAP_FLOOR_ONE_ON") && shown.add(key))
                report.append(failure).append('\n');
        }
        System.out.println(report);
        // What is left is a stray block two ahead of a flight that turns off sideways: a buried dungeon's rock bite or a fragment of another room
        assertThat(gaps).as(report.toString()).isLessThanOrEqualTo(tops / 2000);
        assertThat(count(failures, "foot", "GAP_FLOOR_ONE_ON")).as("feet a block short of their floor\n" + report).isLessThanOrEqualTo(tops / 2000);
        // The same bites and fragments leave a few with nothing before them at all
        assertThat(count(failures, "top", "GAP_DEAD")).as("tops in midair\n" + report).isLessThanOrEqualTo(tops / 500);
        assertThat(count(failures, "foot", "GAP_DEAD")).as("feet in midair\n" + report).isLessThanOrEqualTo(tops / 500);
        assertThat(count(failures, "top", "BLOCKED")).as("tops with no headroom before them\n" + report).isLessThanOrEqualTo(tops / 2000);
        // A flight's foot may start against a wall and be walked onto from its side, as the salt stairs and the theatre's fly tower do
        assertThat(count(failures, "foot", "BLOCKED")).as("feet with no headroom before them\n" + report).isLessThanOrEqualTo(tops / 50);
    }

    private static long count(List<Failure> failures, String end, String kind)
    {
        return failures.stream().filter(failure -> failure.end().equals(end) && failure.kind().equals(kind)).count();
    }

    private static long count(List<Failure> failures, String key, String end, String kind)
    {
        return failures.stream()
                .filter(failure -> (failure.blueprint().theme() + "/" + (failure.blueprint().isBuried() ? "buried" : "floating")).equals(key))
                .filter(failure -> failure.end().equals(end) && failure.kind().equals(kind))
                .count();
    }

    /**
     * On the canvas, before erosion, frost or fragments touch it, every flight a room draws tops out straight onto a floor level with its top tread,
     * or turns off onto one beside it, and none stops a block short of its floor.
     */
    @Test
    void everyDrawnFlight_topsOutOntoAFloor()
    {
        var random = RandomSource.create(4242);
        var problems = new ArrayList<String>();
        int tops = 0;
        for (var theme : DungeonTheme.values())
        {
            var kit = DungeonKit.of(theme);
            var kinds = new ArrayList<RoomKind>(kit.landmarks());
            kinds.addAll(kit.rooms());
            for (var kind : kinds)
            {
                if (kind.template() != null)
                    continue;
                for (int trial = 0; trial < 24; trial++)
                {
                    int w = DungeonSize.CELL * (kind.minWidth() + random.nextInt(kind.maxWidth() - kind.minWidth() + 1));
                    int d = DungeonSize.CELL * (kind.minWidth() + random.nextInt(kind.maxWidth() - kind.minWidth() + 1));
                    int h = DungeonSize.CELL * (kind.minHeight() + random.nextInt(kind.maxHeight() - kind.minHeight() + 1));
                    var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, theme, 1 + trial % DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[trial % 2], random.nextLong());
                    var c = new RoomCanvas(w, h, d, RandomSource.create(random.nextLong()), blueprint, false);
                    kind.builder().accept(c);
                    int doors = 1 + random.nextInt(3);
                    for (int i = 0; i < doors; i++)
                    {
                        switch (random.nextInt(4))
                        {
                            case 0 -> c.carveWalkway(0, middle(d, random));
                            case 1 -> c.carveWalkway(w, middle(d, random));
                            case 2 -> c.carveWalkway(middle(w, random), 0);
                            default -> c.carveWalkway(middle(w, random), d);
                        }
                    }
                    c.finish();

                    var grid = c.cells();
                    for (int y = 1; y < grid.height - 2; y++)
                    {
                        for (int z = 0; z < grid.depth; z++)
                        {
                            for (int x = 0; x < grid.width; x++)
                            {
                                short cell = grid.cell(x, y, z);
                                if (!isTread(cell))
                                    continue;
                                var f = DungeonCell.facing(cell);
                                int fx = f.getStepX(), fz = f.getStepZ();
                                boolean inFlight = treadAt(grid, x + fx, y + 1, z + fz, f) || treadAt(grid, x - fx, y - 1, z - fz, f);
                                if (!inFlight)
                                    continue;
                                boolean top = !leadsOn(grid, x, y, z);
                                for (int up = 1; up <= (top ? 2 : 3); up++)
                                {
                                    if (!grid.material(x, y + up, z).isPassable())
                                    {
                                        problems.add(String.format("%s %s %dx%dx%d: tread %d %d %d facing %s has no headroom %d over it", theme, kind.name(), w, h, d, x, y - RoomCanvas.BELOW, z, f, up));
                                        break;
                                    }
                                }
                                if (!top)
                                    continue;
                                tops++;
                                if (supports(grid.material(x + fx, y, z + fz)))
                                    continue;
                                String kindOfGap = standable(grid, x + 2 * fx, y, z + 2 * fz) ? "a block short of its floor" : sideExit(grid, x, y, z, f) ? null : "in midair";
                                if (kindOfGap != null)
                                    problems.add(String.format("%s %s %dx%dx%d: top tread %d %d %d facing %s stops %s", theme, kind.name(), w, h, d, x, y - RoomCanvas.BELOW, z, f, kindOfGap));
                            }
                        }
                    }
                }
            }
        }
        System.out.println("canvas flight tops " + tops + ", problems " + problems.size());
        problems.stream().limit(40).forEach(System.out::println);
        assertThat(problems).as("of %d drawn flight tops", tops).isEmpty();
    }

    private static int middle(int side, RandomSource random)
    {
        return DungeonSize.CELL * random.nextInt(side / DungeonSize.CELL) + DungeonSize.CELL / 2;
    }

    private static void probe(DungeonPlan plan, List<Failure> failures, int[] counts)
    {
        var grid = plan.grid();
        var reached = DungeonPlanTest.walk(plan);
        Set<Long> corridorTreads = new HashSet<>();
        for (var top : plan.stairTops())
        {
            for (int down = 0; down < DungeonSize.CELL; down++)
                corridorTreads.add(key(top.x() - top.up().getStepX() * down, top.y() - down, top.z() - top.up().getStepZ() * down));
        }

        for (int y = 1; y < grid.height - 2; y++)
        {
            for (int z = 1; z < grid.depth - 1; z++)
            {
                for (int x = 1; x < grid.width - 1; x++)
                {
                    short cell = grid.cell(x, y, z);
                    if (!isTread(cell))
                        continue;
                    var f = DungeonCell.facing(cell);
                    int fx = f.getStepX(), fz = f.getStepZ();
                    boolean inFlight = treadAt(grid, x + fx, y + 1, z + fz, f) || treadAt(grid, x - fx, y - 1, z - fz, f);
                    if (!inFlight)
                        continue;
                    // A flight may turn: a tread a step up or down anywhere round this one carries it on
                    boolean higher = leadsOn(grid, x, y, z);
                    boolean lower = leadsHere(grid, x, y, z);
                    // Only flights a player actually walks: standing room over the tread, reached from the entry
                    if (!reached.get(DungeonPlanTest.index(grid, x, y + 1, z)))
                        continue;
                    var source = sourceOf(plan, corridorTreads, x, y, z);
                    if (!higher)
                    {
                        counts[1]++;
                        var ahead = grid.material(x + fx, y, z + fz);
                        String kind = null;
                        if (!supports(ahead))
                            kind = standable(grid, x + 2 * fx, y, z + 2 * fz) ? "GAP_FLOOR_ONE_ON" : sideExit(grid, x, y, z, f) ? "GAP_SIDE_EXIT" : "GAP_DEAD";
                        else if (!grid.material(x + fx, y + 1, z + fz).isPassable() || !grid.material(x + fx, y + 2, z + fz).isPassable())
                            kind = "BLOCKED";
                        if (kind != null)
                        {
                            counts[2]++;
                            failures.add(new Failure(plan.blueprint(), "top", kind, source, x, y, z, f, roomOf(plan, x, y, z) + describe(grid, x, y, z, f)));
                        }
                    }
                    if (!lower)
                    {
                        var before = grid.material(x - fx, y - 1, z - fz);
                        String kind = null;
                        if (!supports(before))
                            kind = standable(grid, x - 2 * fx, y - 1, z - 2 * fz) ? "GAP_FLOOR_ONE_ON" : sideExit(grid, x, y - 1, z, f) ? "GAP_SIDE_EXIT" : "GAP_DEAD";
                        else if (!grid.material(x - fx, y, z - fz).isPassable() || !grid.material(x - fx, y + 1, z - fz).isPassable())
                            kind = "BLOCKED";
                        if (kind != null)
                        {
                            counts[3]++;
                            failures.add(new Failure(plan.blueprint(), "foot", kind, source, x, y, z, f, roomOf(plan, x, y, z) + describe(grid, x, y, z, f)));
                        }
                    }
                }
            }
        }
    }

    private static boolean standable(DungeonGrid grid, int x, int y, int z)
    {
        return supports(grid.material(x, y, z)) && grid.material(x, y + 1, z).isPassable() && grid.material(x, y + 2, z).isPassable();
    }

    /** Whether the flight goes on up from a tread: one a step higher beside it that climbs away from it, ahead or round a turn. */
    private static boolean leadsOn(DungeonGrid grid, int x, int y, int z)
    {
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (carriesOn(grid, x, y, z, x + dx, z + dz))
                    return true;
            }
        }
        return false;
    }

    /** Whether the flight comes up to a tread from one a step lower. */
    private static boolean leadsHere(DungeonGrid grid, int x, int y, int z)
    {
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (carriesOn(grid, x + dx, y - 1, z + dz, x, z))
                    return true;
            }
        }
        return false;
    }

    /** Whether the tread a step over another carries its flight on, rather than being the next lane's: it climbs away from it. */
    private static boolean carriesOn(DungeonGrid grid, int x, int y, int z, int toX, int toZ)
    {
        if (!grid.isInside(x, y, z) || !grid.isInside(toX, y + 1, toZ))
            return false;
        short from = grid.cell(x, y, z), to = grid.cell(toX, y + 1, toZ);
        if (!isTread(from) || !isTread(to))
            return false;
        var climbs = DungeonCell.facing(to);
        return climbs.getStepX() * (toX - x) + climbs.getStepZ() * (toZ - z) > 0;
    }

    /**
     * Whether a floor level with the tread's top lies beside it, across the flight, as on a landing set beside the flight's end.
     */
    private static boolean sideExit(DungeonGrid grid, int x, int y, int z, Direction f)
    {
        for (var side : new Direction[] { f.getClockWise(), f.getCounterClockWise() })
        {
            for (int lateral = 1; lateral <= 4; lateral++)
            {
                int sx = x + side.getStepX() * lateral, sz = z + side.getStepZ() * lateral;
                short cell = grid.isInside(sx, y, sz) ? grid.cell(sx, y, sz) : 0;
                if (isTread(cell) && DungeonCell.facing(cell) == f)
                    continue;
                if (supports(DungeonCell.material(cell)) && grid.material(sx, y + 1, sz).isPassable() && grid.material(sx, y + 2, sz).isPassable())
                    return true;
                break;
            }
        }
        return false;
    }

    private static String describe(DungeonGrid grid, int x, int y, int z, Direction f)
    {
        var text = new StringBuilder();
        for (int dy = 2; dy >= -1; dy--)
        {
            text.append(" y").append(dy >= 0 ? "+" : "").append(dy).append(':');
            for (int along = -2; along <= 2; along++)
            {
                var m = grid.material(x + f.getStepX() * along, y + dy, z + f.getStepZ() * along);
                text.append(along == 0 ? "[" : " ").append(m).append(along == 0 ? "]" : "");
            }
        }
        for (int dy = 1; dy >= -1; dy--)
        {
            text.append("\n   slice y").append(dy >= 0 ? "+" : "").append(dy).append(" (x right, z down; S=stair facing NESW as ^>v<, #=support, .=open, @=the tread)\n");
            for (int dz = -4; dz <= 4; dz++)
            {
                text.append("   ");
                for (int dx = -4; dx <= 4; dx++)
                {
                    int ax = x + dx, ay = y + dy, az = z + dz;
                    char c;
                    if (dx == 0 && dz == 0 && dy == 0)
                        c = '@';
                    else if (grid.isInside(ax, ay, az) && isTread(grid.cell(ax, ay, az)))
                        c = switch (DungeonCell.facing(grid.cell(ax, ay, az))) { case NORTH -> '^'; case EAST -> '>'; case SOUTH -> 'v'; default -> '<'; };
                    else
                        c = supports(grid.material(ax, ay, az)) ? '#' : '.';
                    text.append(c);
                }
                text.append('\n');
            }
        }
        return text.toString();
    }

    private static String sourceOf(DungeonPlan plan, Set<Long> corridorTreads, int x, int y, int z)
    {
        if (corridorTreads.contains(key(x, y, z)))
            return "corridor";
        for (var room : plan.rooms())
        {
            int margin = 3;
            if (x >= room.minX() - margin && x <= room.maxX() + margin && z >= room.minZ() - margin && z <= room.maxZ() + margin
                && y >= room.minY() - RoomCanvas.BELOW - margin && y <= room.maxY() + margin)
                return room.kind.name();
        }
        return "elsewhere";
    }

    private static String roomOf(DungeonPlan plan, int x, int y, int z)
    {
        for (var room : plan.rooms())
        {
            if (x >= room.minX() - 3 && x <= room.maxX() + 3 && z >= room.minZ() - 3 && z <= room.maxZ() + 3 && y >= room.minY() - 7 && y <= room.maxY() + 3)
                return "room " + room.minX() + "," + room.minY() + "," + room.minZ() + " to " + room.maxX() + "," + room.maxY() + "," + room.maxZ() + " local "
                       + (x - room.minX()) + "," + (y - room.minY()) + "," + (z - room.minZ()) + " ";
        }
        return "";
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) | ((long) y << 20) | z;
    }
}
