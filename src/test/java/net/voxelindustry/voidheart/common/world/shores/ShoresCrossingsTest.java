package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresCrossingsTest
{
    private static final long[] SEEDS    = { 1, 42, 1234567, -987654321L, 77, 2026 };
    private static final int    HEADROOM = 3;

    @Test
    void everyRidgeHasAHoldAndEveryRavineASpan()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            assertThat(plan.crossing(0)).isNull();
            for (int border = 1; border < VoidShores.DOMINIONS; border++)
            {
                String as = "seed " + seed + " border " + border;
                if (plan.borderWest(border) == ShoresPlan.Border.RIDGE)
                {
                    assertThat(plan.hold(border)).as(as).isNotNull();
                    assertThat(plan.bridge(border)).as(as).isNull();
                }
                else
                {
                    assertThat(plan.bridge(border)).as(as).isNotNull();
                    assertThat(plan.hold(border)).as(as).isNull();
                }
            }
        }
    }

    @Test
    void aCrossingKeepsOffWhatElseThePilgrimsBuilt()
    {
        forEachCrossing((seed, plan, border, crossing) ->
        {
            String as = "seed " + seed + " border " + border;
            int line = ShoresTerrain.WEST + border * VoidShores.DOMINION_WIDTH;
            for (int x = line - 60; x <= line + 60; x++)
            {
                for (int inland = (int) ShoresTerrain.PASS_AT - 40; inland <= ShoresTerrain.PASS_AT + 40; inland++)
                {
                    int z = -inland;
                    if (crossing.builtSpan(x, z) == null && crossing.groundTop(x, z, ShoresTerrain.top(plan, x, z)) == ShoresTerrain.top(plan, x, z))
                        continue;
                    for (var other : plan.structures(ShoresTerrain.dominionNear(x)))
                    {
                        if (other == crossing)
                            continue;
                        assertThat(other.builtSpan(x, z)).as(as + ": " + other.getClass().getSimpleName() + " at " + x + "," + z).isNull();
                    }
                }
            }
        });
    }

    @Test
    void aHoldsTrackIsWalkedThroughItsGateInStepsOfABlock()
    {
        forEachHold((seed, plan, border, hold) ->
        {
            String as = "seed " + seed + " border " + border;
            var structures = plan.structures(border);
            for (int row = -ShoresHold.TRACK_HALF; row <= ShoresHold.TRACK_HALF; row++)
            {
                int z = -(hold.pass() + row);
                int last = Integer.MIN_VALUE;
                for (int x = hold.west(); x <= hold.east(); x++)
                {
                    // Under the gate's arch the highest block is its lintel's, so feet stand on the passage's floor
                    boolean gate = Math.abs(x - hold.wall()) <= ShoresHold.POST_HALF;
                    int feet = (gate ? hold.floor() : ShoresTerrain.writtenTop(plan, x, z)) + 1;
                    assertThat(feet - 1).as(as + ": the track at " + x + "," + z).isEqualTo(hold.trackAt(x));
                    assertThat(at(structures, plan, x, feet - 1, z)).as(as + " at " + x + "," + z).isEqualTo(ShoresBuild.TRACK);
                    if (last != Integer.MIN_VALUE)
                        assertThat(Math.abs(feet - last)).as(as + ": a step at " + x + "," + z).isLessThanOrEqualTo(1);
                    // Through the gate the arch's shoulders leave a little under three blocks at its edges
                    int room = Math.abs(x - hold.wall()) <= ShoresHold.POST_HALF && row != 0 ? ShoresHold.ARCH - 1 : HEADROOM;
                    for (int h = 0; h < room; h++)
                        assertThat(at(structures, plan, x, feet + h, z).solid()).as(as + ": room over " + x + "," + z).isFalse();
                    last = feet;
                }
            }
            // The track's ends step onto the land beyond
            for (int x : new int[] { hold.west(), hold.east() })
            {
                int beyond = x == hold.west() ? x - 1 : x + 1;
                int z = -hold.pass();
                assertThat(Math.abs(ShoresTerrain.surface(plan, beyond, z) - hold.trackAt(x))).as(as + ": off the track's end at " + x).isLessThanOrEqualTo(1);
            }
        });
    }

    @Test
    void aHoldsWallBarsThePassAndItsTowerStandsTallWithItsHeraldOnTop()
    {
        forEachHold((seed, plan, border, hold) ->
        {
            String as = "seed " + seed + " border " + border;
            var structures = plan.structures(border);
            // Along the wall either side of the gate it can't be stepped over
            for (int inland : new int[] { hold.pass() - ShoresHold.GATE_HALF - 3, hold.pass() + ShoresHold.GATE_HALF + 3 })
            {
                int z = -inland;
                int land = ShoresTerrain.surface(plan, hold.wall(), z);
                for (int h = 1; h <= 2; h++)
                    assertThat(at(structures, plan, hold.wall(), land + h, z).solid()).as(as + ": the wall at " + inland).isTrue();
            }
            int[] tower = hold.tower();
            assertThat(tower[2] - tower[0] + 1).isEqualTo(ShoresHold.TOWER);
            assertThat(tower[3] - tower[1] + 1).isEqualTo(ShoresHold.TOWER);
            assertThat(Math.min(Math.abs(tower[1] - hold.pass()), Math.abs(tower[3] - hold.pass()))).as(as).isGreaterThan(ShoresHold.GATE_HALF + 1);
            var herald = hold.guards().stream().filter(ShoresHold.Guard::herald).toList();
            assertThat(herald).as(as).hasSize(1);
            var top = herald.getFirst();
            assertThat(top.y() - 1).as(as).isEqualTo(hold.base() + ShoresHold.TALL);
            assertThat(at(structures, plan, top.x(), top.y() - 1, top.z())).as(as).isEqualTo(ShoresBuild.FLAGSTONE);
            for (int h = 0; h < 2; h++)
                assertThat(at(structures, plan, top.x(), top.y() + h, top.z()).solid()).as(as + ": room for the herald").isFalse();
            // Four Taken stand on the land at the gate's mouths, two either side of the wall
            var taken = hold.guards().stream().filter(guard -> !guard.herald()).toList();
            assertThat(taken).as(as).hasSize(4);
            assertThat(taken.stream().filter(guard -> guard.x() < hold.wall()).count()).as(as).isEqualTo(2);
            for (var guard : taken)
            {
                assertThat(ShoresTerrain.writtenTop(plan, guard.x(), guard.z())).as(as + ": under a guard at " + guard.x()).isEqualTo(guard.y() - 1);
                for (int h = 0; h < 2; h++)
                    assertThat(at(structures, plan, guard.x(), guard.y() + h, guard.z()).solid()).as(as + ": room for a guard").isFalse();
            }
        });
    }

    @Test
    void aHoldsTollBoxFacesIntoItsPassageWithinReachOfEitherSide()
    {
        forEachHold((seed, plan, border, hold) ->
        {
            String as = "seed " + seed + " border " + border;
            var structures = plan.structures(border);
            int[] box = hold.tollBox();
            assertThat(at(structures, plan, box[0], box[1], box[2])).as(as).isEqualTo(ShoresBuild.HOLD);
            assertThat(hold.pieceAt(box[0], box[1], box[2])).as(as).isEqualTo(ShoresHold.Piece.TOLL_BOX);
            // The passage before it stands open, and a player at either mouth can reach it without stepping through
            assertThat(at(structures, plan, box[0], box[1], box[2] - 1).solid()).as(as).isFalse();
            for (int across : new int[] { -1, 1 })
            {
                double x = hold.wall() + 0.5 + across * (ShoresHold.POST_HALF + 1);
                double z = box[2] - 0.5;
                assertThat(Math.hypot(x - (box[0] + 0.5), z - (box[2] + 0.5))).as(as).isLessThan(4.5);
                assertThat(hold.atGate(x, z)).as(as).isTrue();
            }
        });
    }

    @Test
    void aSpanIsWalkedRimToRimInStepsOfABlockOverItsRavine()
    {
        forEachBridge((seed, plan, border, bridge) ->
        {
            String as = "seed " + seed + " border " + border;
            var structures = plan.structures(border);
            assertThat(bridge.arches()).as(as).isBetween(2, 3);
            for (int row = -ShoresBridge.WALK_HALF; row <= ShoresBridge.WALK_HALF; row++)
            {
                int z = -(bridge.pass() + row);
                int last = Integer.MIN_VALUE;
                for (int x = bridge.west() - ShoresBridge.APPROACH; x <= bridge.east() + ShoresBridge.APPROACH; x++)
                {
                    int feet = ShoresTerrain.writtenTop(plan, x, z) + 1;
                    if (x >= bridge.west() && x <= bridge.east())
                    {
                        assertThat(feet - 1).as(as + ": the deck at " + x).isEqualTo(bridge.deck());
                        assertThat(at(structures, plan, x, feet - 1, z)).as(as + " at " + x).isEqualTo(ShoresBuild.FLAGSTONE);
                    }
                    else
                        assertThat(at(structures, plan, x, feet - 1, z)).as(as + ": the approach at " + x).isEqualTo(ShoresBuild.TRACK);
                    if (last != Integer.MIN_VALUE)
                        assertThat(Math.abs(feet - last)).as(as + ": a step at " + x + "," + z).isLessThanOrEqualTo(1);
                    for (int h = 0; h < HEADROOM; h++)
                        assertThat(at(structures, plan, x, feet + h, z).solid()).as(as + ": room over " + x + "," + z).isFalse();
                    last = feet;
                }
                for (int x : new int[] { bridge.west() - ShoresBridge.APPROACH, bridge.east() + ShoresBridge.APPROACH })
                {
                    int beyond = x < bridge.west() ? x - 1 : x + 1;
                    assertThat(Math.abs(ShoresTerrain.surface(plan, beyond, z) - ShoresTerrain.surface(plan, x, z))).as(as + ": off the approach at " + x)
                            .isLessThanOrEqualTo(1);
                }
            }
            // Parapets either side, and the ravine well under its middle
            int line = ShoresTerrain.WEST + border * VoidShores.DOMINION_WIDTH;
            for (int side : new int[] { -1, 1 })
                assertThat(at(structures, plan, line, bridge.deck() + 1, -(bridge.pass() + side * ShoresBridge.WIDE_HALF))).as(as).isEqualTo(ShoresBuild.ASHLAR);
            assertThat(ShoresTerrain.surface(plan, line, -bridge.pass())).as(as).isLessThanOrEqualTo(bridge.deck() - ShoresBridge.SPANS);
            // Each pier stands down to the land
            for (int pier : bridge.piers())
            {
                for (int x = pier; x < pier + ShoresBridge.PIER; x++)
                {
                    int land = ShoresTerrain.surface(plan, x, -bridge.pass());
                    for (int y = land + 1; y < bridge.deck(); y++)
                        assertThat(at(structures, plan, x, y, -bridge.pass()).solid()).as(as + ": the pier at " + x + "," + y).isTrue();
                }
            }
        });
    }

    private static ShoresBuild at(List<ShoresStructure> structures, ShoresPlan plan, int x, int y, int z)
    {
        var levels = plan.structures(ShoresTerrain.dominionNear(x));
        int land = ShoresTerrain.top(plan, x, z);
        for (var structure : levels)
        {
            var span = structure.builtSpan(x, z);
            if (span == null || y < span[0] || y > span[1])
                continue;
            var build = structure.at(x, y, z, land);
            if (build != ShoresBuild.EMPTY)
                return build;
        }
        int surface = ShoresTerrain.surface(plan, x, z);
        return surface != ShoresTerrain.NONE && y <= surface ? ShoresBuild.FILL : ShoresBuild.EMPTY;
    }

    @FunctionalInterface
    private interface CrossingCheck<T>
    {
        void check(long seed, ShoresPlan plan, int border, T crossing);
    }

    private static void forEachCrossing(CrossingCheck<ShoresStructure> check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int border = 1; border < VoidShores.DOMINIONS; border++)
            {
                var crossing = plan.crossing(border);
                if (crossing != null)
                    check.check(seed, plan, border, crossing);
            }
        }
    }

    private static void forEachHold(CrossingCheck<ShoresHold> check)
    {
        forEachCrossing((seed, plan, border, crossing) ->
        {
            if (crossing instanceof ShoresHold hold)
                check.check(seed, plan, border, hold);
        });
    }

    private static void forEachBridge(CrossingCheck<ShoresBridge> check)
    {
        forEachCrossing((seed, plan, border, crossing) ->
        {
            if (crossing instanceof ShoresBridge bridge)
                check.check(seed, plan, border, bridge);
        });
    }
}
