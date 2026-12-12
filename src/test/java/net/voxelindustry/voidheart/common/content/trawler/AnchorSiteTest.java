package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoom;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoomGraph;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.RoomWalk;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class AnchorSiteTest
{
    private static final Map<DungeonBlueprint, DungeonPlan> PLANS = new ConcurrentHashMap<>();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static DungeonPlan plan(DungeonBlueprint blueprint)
    {
        return PLANS.computeIfAbsent(blueprint, DungeonPlan::generate);
    }

    static List<DungeonBlueprint> blueprints()
    {
        var all = new ArrayList<DungeonBlueprint>();
        for (var size : DungeonSize.values())
        {
            int seeds = size == DungeonSize.LARGE ? 1 : size == DungeonSize.MEDIUM ? 2 : 3;
            for (var theme : DungeonTheme.values())
            {
                if (!theme.comesIn(size))
                    continue;
                for (var layout : DungeonLayout.values())
                {
                    for (int seed = 0; seed < seeds; seed++)
                        all.add(new DungeonBlueprint(size, theme, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 104_729L * seed + theme.ordinal() * 31L + size.ordinal()));
                }
            }
        }
        return all;
    }

    static Stream<Arguments> dungeons()
    {
        return blueprints().stream().map(Arguments::of);
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void everyRoom_canBeWalkedToFromTheEntry(DungeonBlueprint blueprint)
    {
        var plan = plan(blueprint);
        var graph = DungeonRoomGraph.of(plan);
        var walks = graph.walksFrom(plan.entryRoom());
        for (int room = 0; room < walks.length; room++)
            assertThat(walks[room]).as("walk to room %s", room).isFinite();
        assertThat(graph.walk(plan.entryRoom(), plan.entryRoom())).isZero();
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void walks_areTheSameBothWays(DungeonBlueprint blueprint)
    {
        var plan = plan(blueprint);
        var graph = DungeonRoomGraph.of(plan);
        var rooms = graph.rooms();
        var first = rooms.getFirst();
        var last = rooms.getLast();
        assertThat(graph.walk(first, last)).isCloseTo(graph.walk(last, first), org.assertj.core.data.Offset.offset(1e-6));
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void site_standsOnClearFloorOutOfTheEntry(DungeonBlueprint blueprint)
    {
        var plan = plan(blueprint);
        var site = AnchorSite.of(plan);
        if (plan.rooms().size() > 1)
            assertThat(site.room()).as("site room").isNotSameAs(plan.entryRoom());
        if (!RoomWalk.of(plan.grid(), site.room()).isEmpty())
            assertThat(RoomWalk.reaches(plan.grid(), site.room(), site.x(), site.y(), site.z())).as("a mob can walk to the site from its room's doors").isTrue();
        if (!site.clear())
            return;

        var grid = plan.grid();
        for (int dx = -AnchorSite.REACH; dx <= AnchorSite.REACH; dx++)
        {
            for (int dz = -AnchorSite.REACH; dz <= AnchorSite.REACH; dz++)
            {
                int x = site.x() + dx;
                int z = site.z() + dz;
                assertThat(grid.material(x, site.y() - 1, z).isOpen()).as("floor under %s %s", x, z).isFalse();
                var body = grid.material(x, site.y(), z);
                assertThat(body.isOpen() || body == DungeonMaterial.RUNNER || body == DungeonMaterial.LITTER || body == DungeonMaterial.PLANT)
                        .as("%s at %s %s %s", body, x, site.y(), z).isTrue();
                for (int up = 1; up < AnchorSite.HEADROOM; up++)
                    assertThat(grid.material(x, site.y() + up, z).isOpen()).as("air at %s %s %s", x, site.y() + up, z).isTrue();
            }
        }
        assertThat(site.x()).isBetween(site.room().minX(), site.room().maxX() - 1);
        assertThat(site.z()).isBetween(site.room().minZ(), site.room().maxZ() - 1);
    }

    @Test
    void sites_areClearAndDeepInNearlyEveryDungeon()
    {
        int dungeons = 0;
        int clear = 0;
        int deep = 0;
        var misses = new ArrayList<String>();
        for (var blueprint : blueprints())
        {
            var plan = plan(blueprint);
            if (plan.rooms().size() < 2)
                continue;
            dungeons++;
            var site = AnchorSite.of(plan);
            var graph = DungeonRoomGraph.of(plan);
            var walks = graph.walksFrom(plan.entryRoom());
            double farthest = 0;
            for (double walk : walks)
                farthest = Math.max(farthest, walk);
            if (site.clear())
                clear++;
            else
                misses.add(blueprint + " has no clear floor");
            if (graph.walk(plan.entryRoom(), site.room()) >= farthest * AnchorSite.MIN_WALK_SHARE)
                deep++;
            else
                misses.add(blueprint + " sets it shallow");
        }
        System.out.println("Anchor sites: " + dungeons + " dungeons, " + clear + " clear, " + deep + " deep");
        misses.forEach(System.out::println);
        // Small floating bubbles are the ones short of a clear floor a mob can walk to
        assertThat(clear).as("dungeons with a clear site").isGreaterThanOrEqualTo((int) (dungeons * 0.86));
        assertThat(deep).as("dungeons with a deep site").isGreaterThanOrEqualTo((int) (dungeons * 0.83));
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void waves_takeShapeNearTheSite_neverInTheEntryNorAtTheAnchor(DungeonBlueprint blueprint)
    {
        var plan = plan(blueprint);
        if (plan.rooms().size() < 2)
            return;
        var site = AnchorSite.of(plan);
        var spots = AnchorSite.waveSpots(plan, site);
        assertThat(spots).as("spots for waves").isNotEmpty();
        var entry = plan.entryRoom();
        var grid = plan.grid();
        // Only a bubble with no room farther off has its waves come near, and from its entry
        var corridors = DungeonRoomGraph.of(plan).corridorsWithin(site.room(), TrawlBalance.WAVE_WALK);
        boolean near = spots.stream().anyMatch(spot -> spot[1] == site.y() && Math.hypot(spot[0] - site.x(), spot[2] - site.z()) < TrawlBalance.WAVE_CLEARANCE - 1);
        for (var spot : spots)
        {
            boolean inEntry = spot[0] >= entry.minX() && spot[0] < entry.maxX() && spot[2] >= entry.minZ() && spot[2] < entry.maxZ()
                              && spot[1] >= entry.minY() - 4 && spot[1] < entry.maxY();
            if (!near)
                assertThat(inEntry).as("spot %s %s %s in the entry", spot[0], spot[1], spot[2]).isFalse();
            double distance = Math.hypot(spot[0] - site.x(), spot[2] - site.z());
            if (spot[1] == site.y())
                assertThat(distance).as("spot beside the anchor").isGreaterThanOrEqualTo(3);
            assertThat(grid.material(spot[0], spot[1], spot[2]).isOpen()).isTrue();
            assertThat(grid.material(spot[0], spot[1] + 1, spot[2]).isOpen()).isTrue();
            assertThat(grid.material(spot[0], spot[1] - 1, spot[2]).isOpen()).isFalse();
            boolean inCorridor = corridors.stream().anyMatch(corridor -> corridor[0] == spot[0] && corridor[1] == spot[1] && corridor[2] == spot[2]);
            var holding = inCorridor ? List.<DungeonRoom>of() : plan.rooms().stream()
                    .filter(room -> spot[0] > room.minX() && spot[0] < room.maxX() && spot[2] > room.minZ() && spot[2] < room.maxZ()
                                    && spot[1] >= room.minY() - 4 && spot[1] <= room.maxY())
                    .toList();
            if (!holding.isEmpty())
                assertThat(holding.stream().anyMatch(room -> RoomWalk.reaches(grid, room, spot[0], spot[1], spot[2])))
                        .as("a mob at %s %s %s can walk out of its room", spot[0], spot[1], spot[2]).isTrue();
        }
    }

    @Test
    void spread_keepsAtMostSixToARoom_evenlyOverIt()
    {
        assertThat(AnchorSite.spread(IntStream.range(0, 11).boxed().toList(), AnchorSite.WAVE_SPOTS_PER_ROOM)).containsExactly(0, 1, 3, 5, 7, 9);
        assertThat(AnchorSite.spread(IntStream.range(0, 12).boxed().toList(), AnchorSite.WAVE_SPOTS_PER_ROOM)).containsExactly(0, 2, 4, 6, 8, 10);
        assertThat(AnchorSite.spread(IntStream.range(0, 100).boxed().toList(), AnchorSite.WAVE_SPOTS_PER_ROOM)).containsExactly(0, 16, 33, 50, 66, 83);
        assertThat(AnchorSite.spread(List.of(4, 5, 6, 7, 8, 9), AnchorSite.WAVE_SPOTS_PER_ROOM)).containsExactly(4, 5, 6, 7, 8, 9);
        assertThat(AnchorSite.spread(List.of(4, 5), AnchorSite.WAVE_SPOTS_PER_ROOM)).containsExactly(4, 5);
        assertThat(AnchorSite.spread(List.<Integer>of(), AnchorSite.WAVE_SPOTS_PER_ROOM)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void waves_takeShapeAtMostSixToARoom(DungeonBlueprint blueprint)
    {
        var plan = plan(blueprint);
        if (plan.rooms().size() < 2)
            return;
        var site = AnchorSite.of(plan);
        var graph = DungeonRoomGraph.of(plan);
        var walks = graph.walksFrom(site.room());
        long near = IntStream.range(0, walks.length).filter(room -> walks[room] <= TrawlBalance.WAVE_WALK).count();
        int corridors = graph.corridorsWithin(site.room(), TrawlBalance.WAVE_WALK).size();
        assertThat(AnchorSite.waveSpots(plan, site)).hasSizeLessThanOrEqualTo((int) near * AnchorSite.WAVE_SPOTS_PER_ROOM + corridors);
    }

    @Test
    void site_isTheSameEveryTime()
    {
        var blueprint = blueprints().get(5);
        var a = AnchorSite.find(DungeonPlan.generate(blueprint));
        var b = AnchorSite.find(DungeonPlan.generate(blueprint));
        assertThat(new int[] { a.x(), a.y(), a.z() }).containsExactly(b.x(), b.y(), b.z());
    }
}
