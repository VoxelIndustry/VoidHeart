package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonRoomGraph;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class HaulTearTest
{
    /** A player's walking pace, in blocks a tick: the way out must stand for one who walks it from the moment the grapple bites. */
    private static final double WALK_PER_TICK = 4.317 / 20;
    /** Room for the front crossing a room from its door rather than its middle. */
    private static final double WALK_SLACK    = 0.85;

    private static final Map<DungeonBlueprint, DungeonPlan> PLANS = new ConcurrentHashMap<>();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    static Stream<Arguments> dungeons()
    {
        return AnchorSiteTest.blueprints().stream().map(Arguments::of);
    }

    private static HaulTear tear(DungeonBlueprint blueprint)
    {
        var plan = PLANS.computeIfAbsent(blueprint, DungeonPlan::generate);
        return HaulTear.of(plan, AnchorSite.of(plan));
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void everyCell_tearsWithinTheHaul_afterItsGrace(DungeonBlueprint blueprint)
    {
        var tear = tear(blueprint);
        assertThat(tear.orderedCount()).isPositive();
        for (int position = 0; position < tear.orderedCount(); position++)
        {
            int time = tear.timeOf(tear.ordered(position));
            assertThat(time).isBetween(TrawlBalance.HAUL_GRACE_TICKS, tear.haulTicks() - 1);
            if (position > 0)
                assertThat(time).isGreaterThanOrEqualTo(tear.timeOf(tear.ordered(position - 1)));
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void theEntryRoomAndRift_standToTheEnd(DungeonBlueprint blueprint)
    {
        var plan = PLANS.computeIfAbsent(blueprint, DungeonPlan::generate);
        var tear = tear(blueprint);
        var rift = plan.returnRift();
        var entry = plan.entry();
        assertThat(tear.removalAt(rift[0], rift[1], rift[2])).isEqualTo(HaulTear.STANDS);
        assertThat(tear.removalAt(entry[0], entry[1] - 1, entry[2])).as("the floor under the arrival").isEqualTo(HaulTear.STANDS);
        var room = plan.entryRoom();
        assertThat(tear.removalAt((room.minX() + room.maxX()) / 2, room.minY(), (room.minZ() + room.maxZ()) / 2)).isEqualTo(HaulTear.STANDS);
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void theAnchor_goesBeforeEveryOtherRoom(DungeonBlueprint blueprint)
    {
        var plan = PLANS.computeIfAbsent(blueprint, DungeonPlan::generate);
        var site = AnchorSite.of(plan);
        var tear = tear(blueprint);
        int anchor = tear.timeOf(site.x() / HaulTear.CELL, site.y() / HaulTear.CELL, site.z() / HaulTear.CELL);
        if (anchor == HaulTear.STANDS)
            return;
        for (var room : plan.rooms())
        {
            if (room == site.room() || room == plan.entryRoom())
                continue;
            int middle = tear.timeOf((room.minX() + room.maxX()) / 2 / HaulTear.CELL, (room.minY() + 1) / HaulTear.CELL, (room.minZ() + room.maxZ()) / 2 / HaulTear.CELL);
            assertThat(anchor).isLessThanOrEqualTo(middle);
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void theWayOut_standsForOneWhoWalksIt(DungeonBlueprint blueprint)
    {
        var plan = PLANS.computeIfAbsent(blueprint, DungeonPlan::generate);
        var site = AnchorSite.of(plan);
        var tear = tear(blueprint);
        for (var node : DungeonRoomGraph.of(plan).reached(site.room()))
        {
            if (!Double.isFinite(node.walk()))
                continue;
            int time = tear.timeOf((int) node.x() / HaulTear.CELL, ((int) node.y() + 1) / HaulTear.CELL, (int) node.z() / HaulTear.CELL);
            if (time == HaulTear.STANDS)
                continue;
            assertThat(time).as("node at %s %s %s, %s blocks on foot", node.x(), node.y(), node.z(), node.walk())
                    .isGreaterThanOrEqualTo((int) (WALK_SLACK * node.walk() / WALK_PER_TICK));
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void theHaul_lastsAtLeastItsSizesTime(DungeonBlueprint blueprint)
    {
        assertThat(tear(blueprint).haulTicks()).isGreaterThanOrEqualTo(TrawlBalance.haulTicks(blueprint.size()));
    }

    @Test
    void jitter_isTheSameForTheSameBlock_andStaysInItsSpan()
    {
        for (int x = 0; x < 16; x++)
        {
            for (int z = 0; z < 16; z++)
            {
                int jitter = HaulTear.jitter(x, 70, z, 40);
                assertThat(jitter).isBetween(0, 39).isEqualTo(HaulTear.jitter(x, 70, z, 40));
            }
        }
        assertThat(HaulTear.jitter(3, 4, 5, 40)).isNotEqualTo(HaulTear.jitter(4, 4, 5, 40));
    }
}
