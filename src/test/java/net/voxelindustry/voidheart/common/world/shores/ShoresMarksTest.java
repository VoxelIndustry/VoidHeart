package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresMarksTest
{
    private static final long[]  SEEDS = { 1, 42, 1234567, -987654321L };
    private static final int[][] SIDES = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    private static final double  EYE   = 1.62;
    /** How many places round each mark at least must hide someone standing there from the throne's light behind a stone. */
    private static final int     HIDES = 3;

    @Test
    void onlyTheFamiliesBuiltSoFarHoldMarksEachOfItsOwnKind()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var marks = plan.marks(dominion).marks();
                var pilgrim = plan.pilgrim(dominion);
                if (!ShoresMarks.built(pilgrim))
                {
                    assertThat(marks).as("seed %d dominion %d", seed, dominion).isEmpty();
                    continue;
                }
                assertThat(marks).as("seed %d dominion %d", seed, dominion).hasSizeBetween(ShoresMarks.LEAST, ShoresMarks.MOST);
                assertThat(marks).allMatch(mark -> mark.pilgrim() == pilgrim);
                assertThat(marks).allMatch(mark -> switch (pilgrim)
                {
                    case WEEPER -> mark instanceof WeepingStones;
                    case FERRYMAN -> mark instanceof StoneBarque;
                    case LAMPLIGHTER -> mark instanceof LampAvenue;
                    case TALLYMAN -> mark instanceof TallyField;
                    case ALMONER -> mark instanceof AlmsShrine;
                    case THURIFER -> mark instanceof CenserCourt;
                    case PRECENTOR -> mark instanceof BellFrame;
                    default -> false;
                });
            }
        }
    }

    @Test
    void noOpenLandOfTheMustersAndTheWayLiesFarFromASite()
    {
        forEachMarked((seed, plan, dominion) ->
        {
            int west = VoidShores.dominionWest(dominion);
            var structures = plan.structures(dominion);
            // Every column something stands on, or a censer court's smoke hides whoever stands on, binned by 16 so the nearest is found quickly
            var sites = new HashMap<Long, List<int[]>>();
            for (int in = 0; in < ShoresTerrain.DEPTH; in += 2)
            {
                for (int x = west; x < west + VoidShores.DOMINION_WIDTH; x += 2)
                {
                    int z = -in;
                    int ground = ShoresTerrain.surface(plan, x, z);
                    if (ground == NONE)
                        continue;
                    for (var structure : structures)
                    {
                        var span = structure.builtSpan(x, z);
                        boolean smoked = structure instanceof ShoresMarks marks && marks.at(x, z) instanceof CenserCourt court
                                         && court.inSmoke(x + 0.5, court.court() + EYE, z + 0.5);
                        if (span != null && span[1] >= ground + ShoresMarks.STANDS || smoked)
                        {
                            sites.computeIfAbsent(bin(x, z), ignored -> new ArrayList<>()).add(new int[] { x, z });
                            break;
                        }
                    }
                }
            }
            // Every column of the marks themselves, which a wall a single block thick would slip between the samples above
            for (var mark : plan.marks(dominion).marks())
            {
                for (int dz = -mark.reach(); dz <= mark.reach(); dz++)
                {
                    for (int dx = -mark.reach(); dx <= mark.reach(); dx++)
                    {
                        int x = mark.x() + dx, z = mark.z() + dz;
                        var span = mark.builtSpan(x, z);
                        int ground = ShoresTerrain.surface(plan, x, z);
                        if (span != null && ground != NONE && span[1] >= ground + ShoresMarks.STANDS)
                            sites.computeIfAbsent(bin(x, z), ignored -> new ArrayList<>()).add(new int[] { x, z });
                    }
                }
            }
            double worst = 0;
            int[] worstAt = null;
            for (int in = ShoresTerrain.STRAND; in < ShoresTerrain.WAY; in += 4)
            {
                for (int x = west; x < west + VoidShores.DOMINION_WIDTH; x += 4)
                {
                    int z = -in;
                    if (!open(plan, structures, x, z))
                        continue;
                    double nearest = nearest(sites, x, z);
                    if (nearest > worst)
                    {
                        worst = nearest;
                        worstAt = new int[] { x, z };
                    }
                }
            }
            assertThat(worst).as("seed %d dominion %d: open land at %s lies %.0f from any site", seed, dominion,
                    worstAt == null ? "-" : worstAt[0] + " " + worstAt[1], worst).isLessThanOrEqualTo(ShoresMarks.GUARD);
        });
    }

    @Test
    void marksKeepClearOfEveryOtherWorkTheBordersAndEachOther()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            int west = VoidShores.dominionWest(dominion);
            assertThat(mark.x()).isBetween(west + ShoresMarks.EDGE_CLEAR, west + VoidShores.DOMINION_WIDTH - ShoresMarks.EDGE_CLEAR);
            int inland = -mark.z();
            assertThat(inland).isBetween(ShoresTerrain.STRAND, ShoresTerrain.WAY);
            for (var structure : plan.structures(dominion))
            {
                if (structure == plan.marks(dominion))
                    continue;
                for (int dz = -mark.reach(); dz <= mark.reach(); dz++)
                {
                    for (int dx = -mark.reach(); dx <= mark.reach(); dx++)
                    {
                        if (mark.covers(mark.x() + dx, mark.z() + dz))
                            assertThat(structure.builtSpan(mark.x() + dx, mark.z() + dz))
                                    .as("seed %d dominion %d: %s builds over the mark at %d %d", seed, dominion, structure.getClass().getSimpleName(),
                                            mark.x(), mark.z()).isNull();
                    }
                }
            }
            for (var other : plan.marks(dominion).marks())
            {
                if (other == mark)
                    continue;
                double apart = Math.hypot(other.x() - mark.x(), other.z() - mark.z());
                assertThat(apart).isGreaterThanOrEqualTo(other.reach() + mark.reach());
            }
        });
    }

    @Test
    void eachRingOfStonesLeansInRoundItsHollow()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof WeepingStones stones))
                return;
            assertThat(stones.stones()).hasSizeBetween(WeepingStones.STONES_LEAST, WeepingStones.STONES_MOST);
            assertThat(stones.hollow()).isBetween(WeepingStones.HOLLOW_LEAST, WeepingStones.HOLLOW_MOST);
            assertThat(stones.tallest().height()).isGreaterThanOrEqualTo(WeepingStones.TALLEST - 1);
            assertThat(stones.tarnCells()).isNotEmpty();
            for (var stone : stones.stones())
            {
                assertThat(stone.height()).isBetween(WeepingStones.SHORTEST, WeepingStones.TALLEST);
                // Its eyes look out over the rim, with nothing before them down to the ground for its tears to fall through
                int[] eye = stone.eye();
                assertThat(eye).as("seed %d: a stone at %d %d has no eyes", seed, mark.x(), mark.z()).isNotNull();
                assertThat(stones.menhir(eye[0], eye[1], eye[2]) >> 2).isEqualTo(WeepingStones.EYE);
                int frontX = eye[0] + stone.face().getStepX();
                int frontZ = eye[2] + stone.face().getStepZ();
                for (int y = eye[1]; y > mark.feet(); y--)
                    assertThat(solid(plan, frontX, y, frontZ)).as("seed %d: a stone's tears at %d %d %d fall onto stone", seed, frontX, y, frontZ).isFalse();
                // Its top hangs a block in over its foot
                assertThat(stone.leanFrom()).isLessThan(stone.height());
            }
            // The hollow is dry crust a step down, every column of it
            for (var cell : stones.tarnCells())
            {
                assertThat(built(plan, cell[0], mark.feet() - 1, cell[1])).isEqualTo(ShoresBuild.CRUST);
                assertThat(stands(plan, cell[0], mark.feet(), cell[1])).as("seed %d: the hollow at %d %d", seed, cell[0], cell[1]).isTrue();
            }
        });
    }

    @Test
    void theHollowAndTheUrnAreReachedOnFootBetweenTheStones()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof WeepingStones stones))
                return;
            int[] from = { mark.x() + mark.reach() - 1, 0, mark.z() };
            from[1] = ShoresTerrain.surface(plan, from[0], from[2]) + 1;
            var reached = walk(plan, mark, from);
            var cell = stones.tarnCells().getFirst();
            assertThat(reached).as("seed %d: the middle of the tarn at %d %d", seed, cell[0], cell[1]).contains(key(cell[0], mark.feet(), cell[1]));
            int[] urn = mark.urn();
            assertThat(built(plan, urn[0], urn[1], urn[2])).isEqualTo(ShoresBuild.URN);
            boolean beside = false;
            for (int[] side : SIDES)
                beside |= reached.contains(key(urn[0] + side[0], urn[1], urn[2] + side[1]));
            assertThat(beside).as("seed %d: the urn at %d %d %d", seed, urn[0], urn[1], urn[2]).isTrue();
        });
    }

    @Test
    void eachMarkHidesSomeoneFromTheThroneBehindItsStones()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            int[] eye = plan.citadel(dominion).eye();
            int hidden = 0;
            int reach = mark.reach();
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    int x = mark.x() + dx;
                    int z = mark.z() + dz;
                    int ground = ShoresTerrain.surface(plan, x, z);
                    if (!mark.covers(x, z) || ground == NONE || !stands(plan, x, ground + 1, z))
                        continue;
                    if (behindMark(plan, mark, eye, x + 0.5, ground + 1 + EYE, z + 0.5))
                        hidden++;
                }
            }
            assertThat(hidden).as("seed %d dominion %d: the mark at %d %d hides only %d", seed, dominion, mark.x(), mark.z(), hidden)
                    .isGreaterThanOrEqualTo(HIDES);
        });
    }

    @Test
    void aTarnFillsFromItsMiddleOutWithinTheShortestWeeping()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof WeepingStones stones))
                return;
            int[] earliest = new int[stones.rings()];
            int[] latest = new int[stones.rings()];
            java.util.Arrays.fill(earliest, Integer.MAX_VALUE);
            for (var cell : stones.tarnCells())
            {
                int after = WeepingTarn.fillsAfter(cell[2], cell[0], cell[1]);
                earliest[cell[2]] = Math.min(earliest[cell[2]], after);
                latest[cell[2]] = Math.max(latest[cell[2]], after);
                assertThat(after).isLessThanOrEqualTo(WeepingTarn.full(stones.rings()));
            }
            for (int ring = 1; ring < stones.rings(); ring++)
            {
                if (earliest[ring] != Integer.MAX_VALUE && earliest[ring - 1] != Integer.MAX_VALUE)
                    assertThat(earliest[ring]).isGreaterThan(earliest[ring - 1]);
            }
            assertThat(WeepingTarn.full(stones.rings())).isLessThan(ShoresWeeping.LEAST);
        });
    }

    @Test
    void eachBarqueLiesHalfSunkWithItsPostsCurlingInOverItsHold()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof StoneBarque barque))
                return;
            String at = "seed " + seed + ": the barque at " + mark.x() + " " + mark.z();
            assertThat(barque.length()).as(at).isBetween(StoneBarque.HALF_LEAST * 2 + 1, StoneBarque.HALF_MOST * 2 + 1);
            var bow = barque.bow();
            int half = barque.length() / 2;
            // Its posts stand five or six over the land, each hooking in over the hold at its top, a stair hung upside down at the hook's tip
            for (int end : new int[] { -half, half })
            {
                int postX = mark.x() + end * bow.getStepX();
                int postZ = mark.z() + end * bow.getStepZ();
                int top = mark.feet();
                while (built(plan, postX, top + 1, postZ) == ShoresBuild.ASHLAR)
                    top++;
                assertThat(top - mark.feet()).as(at + ": its post at %d %d", postX, postZ).isBetween(StoneBarque.POST_LEAST, StoneBarque.POST_MOST);
                int inX = postX - Integer.signum(end) * bow.getStepX();
                int inZ = postZ - Integer.signum(end) * bow.getStepZ();
                assertThat(built(plan, inX, top, inZ)).as(at + ": its post's curl").isEqualTo(ShoresBuild.ASHLAR);
                int hook = barque.piece(inX - Integer.signum(end) * bow.getStepX(), top, inZ - Integer.signum(end) * bow.getStepZ());
                assertThat(hook >> 2).as(at + ": its post's hook").isEqualTo(StoneBarque.HOOK);
                assertThat(Direction.from2DDataValue(hook & 3)).as(at + ": its post's hook hangs toward the middle")
                        .isEqualTo(end > 0 ? bow.getOpposite() : bow);
            }
            // The hold lies a block under the land on flagstones, every column of it shut in by the sides but at the stair
            var cells = new HashSet<Long>();
            for (var cell : barque.holdCells())
                cells.add(key(cell[0], 0, cell[1]));
            assertThat(barque.holdCells()).as(at).hasSizeGreaterThan(10);
            for (var cell : barque.holdCells())
            {
                assertThat(built(plan, cell[0], mark.feet() - 1, cell[1])).as(at + ": the hold's floor at %d %d", cell[0], cell[1]).isEqualTo(ShoresBuild.FLAGSTONE);
                for (int[] side : SIDES)
                {
                    int nx = cell[0] + side[0];
                    int nz = cell[1] + side[1];
                    if (!cells.contains(key(nx, 0, nz)))
                        assertThat(solid(plan, nx, mark.feet(), nz)).as(at + ": the hold leaks at %d %d", nx, nz).isTrue();
                }
            }
            // Oars lie on the land outside its sides, none in the hold
            for (int dz = -mark.reach(); dz <= mark.reach(); dz++)
            {
                for (int dx = -mark.reach(); dx <= mark.reach(); dx++)
                {
                    int code = barque.piece(mark.x() + dx, mark.feet() + 1, mark.z() + dz);
                    if (code < 0)
                        continue;
                    assertThat(code >> 2).isIn(StoneBarque.LOOM, StoneBarque.BLADE);
                    assertThat(cells).doesNotContain(key(mark.x() + dx, 0, mark.z() + dz));
                }
            }
        });
    }

    @Test
    void theHoldAndTheUrnAreReachedDownTheStairAndLeftUpIt()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof StoneBarque barque))
                return;
            String at = "seed " + seed + ": the barque at " + mark.x() + " " + mark.z();
            int[] entry = barque.entry();
            assertThat(stands(plan, entry[0], entry[1], entry[2])).as(at + ": the gap in its side").isTrue();
            // From the pad's edge in through the gap, then out again from the hold's far end
            int[] from = { mark.x() + mark.reach() - 1, 0, mark.z() };
            from[1] = ShoresTerrain.surface(plan, from[0], from[2]) + 1;
            var reached = walk(plan, mark, from);
            var hold = barque.holdCells();
            for (var cell : hold)
            {
                if (stands(plan, cell[0], mark.feet(), cell[1]))
                    assertThat(reached).as(at + ": the hold at %d %d", cell[0], cell[1]).contains(key(cell[0], mark.feet(), cell[1]));
            }
            int[] urn = mark.urn();
            assertThat(built(plan, urn[0], urn[1], urn[2])).isEqualTo(ShoresBuild.URN);
            boolean beside = false;
            for (int[] side : SIDES)
                beside |= reached.contains(key(urn[0] + side[0], urn[1], urn[2] + side[1]));
            assertThat(beside).as(at + ": the urn").isTrue();
            var out = walk(plan, mark, new int[] { urn[0] + barque.bow().getStepX(), mark.feet(), urn[2] + barque.bow().getStepZ() });
            assertThat(out).as(at + ": climbing out of the hold").contains(key(entry[0], entry[1], entry[2]));
            // The stair down has three clear over it and the gap two, nothing hung over them
            for (int y = entry[1]; y < entry[1] + 2; y++)
                assertThat(solid(plan, entry[0], y, entry[2])).isFalse();
        });
    }

    @Test
    void aHoldFloodsShallowAtHighTideAndDrainsAtLow()
    {
        double low = ShoresTide.start(ShoresTide.Phase.LOW) + 10;
        double high = ShoresTide.start(ShoresTide.Phase.HIGH) + 10;
        assertThat(BarqueTide.surface(64, low)).isNaN();
        assertThat(BarqueTide.standsIn(64, low, 64)).isFalse();
        assertThat(BarqueTide.surface(64, high)).isEqualTo(64 + BarqueTide.DEPTH);
        assertThat(BarqueTide.standsIn(64, high, 64)).isTrue();
        assertThat(BarqueTide.standsIn(64, high, 65)).isFalse();
        // It comes up through its rise as the coast's does
        double rising = ShoresTide.start(ShoresTide.Phase.RISING) + ShoresTide.RISE / 2.0;
        assertThat(BarqueTide.depth(rising)).isStrictlyBetween(0.0, BarqueTide.DEPTH);
        // Shallow, under a stair's lower tread, so the stair down into the hold stands out of it as a step
        assertThat(BarqueTide.DEPTH).isLessThan(0.5);
        // It draws more gently than the coast's own tide, and never hurts
        assertThat(BarqueTide.PULL).isLessThan(0.03);
    }

    @Test
    void eachAvenueLinesItsWalkWithFacingLampsUpToARoofedShrine()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof LampAvenue avenue))
                return;
            String at = "seed " + seed + ": the avenue at " + mark.x() + " " + mark.z();
            assertThat(avenue.posts()).as(at).isBetween(LampAvenue.POSTS_LEAST, LampAvenue.POSTS_MOST);
            var head = avenue.head();
            var across = head.getClockWise();
            int feet = mark.feet();
            int[] entry = avenue.entry();
            int walk = LampAvenue.SPACING * avenue.posts();
            assertThat(walk).as(at + ": its walk's length").isBetween(9, 15);
            // Its walk, three flagstones wide, runs from its foot to the shrine
            for (int along = 0; along < walk; along++)
            {
                for (int side = -LampAvenue.WALK_HALF; side <= LampAvenue.WALK_HALF; side++)
                {
                    int wx = entry[0] + along * head.getStepX() + side * across.getStepX();
                    int wz = entry[2] + along * head.getStepZ() + side * across.getStepZ();
                    assertThat(built(plan, wx, feet, wz)).as(at + ": its walk at %d %d", wx, wz).isEqualTo(ShoresBuild.FLAGSTONE);
                    assertThat(stands(plan, wx, feet + 1, wz)).as(at + ": its walk at %d %d", wx, wz).isTrue();
                }
            }
            // Each lamp stands on a plinth and a shaft, its fellow facing it across the walk
            assertThat(avenue.lamps()).as(at).hasSize(avenue.posts() * 2);
            var lamps = new HashSet<Long>();
            for (int[] lamp : avenue.lamps())
                lamps.add(key(lamp[0], lamp[1], lamp[2]));
            for (int[] lamp : avenue.lamps())
            {
                assertThat(lamp[1]).isEqualTo(feet + LampAvenue.POST);
                assertThat(built(plan, lamp[0], feet + 1, lamp[2])).as(at + ": the plinth at %d %d", lamp[0], lamp[2]).isEqualTo(ShoresBuild.ASHLAR);
                assertThat(avenue.piece(lamp[0], feet + 2, lamp[2])).isEqualTo(LampAvenue.SHAFT);
                assertThat(avenue.piece(lamp[0], feet + 3, lamp[2])).isEqualTo(LampAvenue.HEAD);
                assertThat(avenue.piece(lamp[0], lamp[1], lamp[2])).isEqualTo(LampAvenue.LAMP);
                assertThat(built(plan, lamp[0], lamp[1] + 1, lamp[2])).as(at + ": over the lamp at %d %d", lamp[0], lamp[2]).isEqualTo(ShoresBuild.EMPTY);
                boolean facing = false;
                for (int sign : new int[] { -1, 1 })
                    facing |= lamps.contains(key(lamp[0] + sign * 2 * LampAvenue.ROW * across.getStepX(), lamp[1], lamp[2] + sign * 2 * LampAvenue.ROW * across.getStepZ()));
                assertThat(facing).as(at + ": the lamp at %d %d faces another", lamp[0], lamp[2]).isTrue();
            }
            // The shrine's roof stands over all its floor, three clear under it, the urn standing beneath
            int[] urn = mark.urn();
            assertThat(built(plan, urn[0], urn[1], urn[2])).isEqualTo(ShoresBuild.URN);
            boolean urnSheltered = false;
            for (int[] cell : avenue.sheltered())
            {
                urnSheltered |= cell[0] == urn[0] && cell[1] == urn[2];
                assertThat(built(plan, cell[0], feet, cell[1])).isEqualTo(ShoresBuild.FLAGSTONE);
                assertThat(solid(plan, cell[0], feet + LampAvenue.PIERS + 1, cell[1])).as(at + ": the roof over %d %d", cell[0], cell[1]).isTrue();
                if (cell[0] == urn[0] && cell[1] == urn[2])
                    continue;
                for (int y = feet + 1; y <= feet + LampAvenue.PIERS; y++)
                    assertThat(solid(plan, cell[0], y, cell[1])).as(at + ": under the roof at %d %d %d", cell[0], y, cell[1]).isFalse();
            }
            assertThat(urnSheltered).as(at + ": the urn under the roof").isTrue();
        });
    }

    @Test
    void everyLampAndTheUrnAreReachedOnFootUpTheWalk()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof LampAvenue avenue))
                return;
            String at = "seed " + seed + ": the avenue at " + mark.x() + " " + mark.z();
            var head = avenue.head();
            int[] entry = avenue.entry();
            // From the pad two blocks before its foot
            int[] from = { entry[0] - 2 * head.getStepX(), mark.feet() + 1, entry[2] - 2 * head.getStepZ() };
            assertThat(stands(plan, from[0], from[1], from[2])).as(at + ": before its foot").isTrue();
            var reached = walk(plan, mark, from);
            assertThat(reached).as(at + ": its walk's foot").contains(key(entry[0], entry[1], entry[2]));
            // Someone can stand at every lamp's foot near enough to kindle it
            for (int[] lamp : avenue.lamps())
            {
                boolean kindles = false;
                for (long place : reached)
                {
                    int px = (int) (place << 0 >> 38);
                    int pz = (int) (place << 26 >> 38);
                    int py = (int) (place & 0xFFF);
                    kindles |= AvenueLight.atPost(px + 0.5, py, pz + 0.5, lamp[0] + 0.5, mark.feet() + 1, lamp[2] + 0.5);
                }
                assertThat(kindles).as(at + ": the lamp at %d %d", lamp[0], lamp[2]).isTrue();
            }
            int[] urn = mark.urn();
            boolean beside = false;
            for (int[] side : SIDES)
                beside |= reached.contains(key(urn[0] + side[0], urn[1], urn[2] + side[1]));
            assertThat(beside).as(at + ": the urn").isTrue();
        });
    }

    @Test
    void aKindledLampKeepsTheArmyOutOfItsLight()
    {
        double radius = AvenueLight.SHUN_LIT;
        // A step straight in from outside stops short of the light
        double[] in = AvenueLight.keepOut(radius + 0.2, 0, -0.5, 0, 0, 0, radius);
        assertThat(radius + 0.2 + in[0]).isBetween(radius, radius + 0.2);
        assertThat(in[1]).isZero();
        // A slanting one slides along its edge, never inside
        double[] slant = AvenueLight.keepOut(radius + 0.1, 0, -0.3, 0.3, 0, 0, radius);
        assertThat(slant[1]).isGreaterThan(0);
        assertThat(Math.hypot(radius + 0.1 + slant[0], slant[1])).isGreaterThanOrEqualTo(radius - 1e-6);
        // One inside walks out freely, and one that ends outside is left as it is
        assertThat(AvenueLight.keepOut(1, 0, -0.5, 0, 0, 0, radius)).containsExactly(-0.5, 0);
        assertThat(AvenueLight.keepOut(radius + 1, 0, 0, 0.5, 0, 0, radius)).containsExactly(0, 0.5);
        // An out lamp keeps nobody out, a guttering one less far than a burning one
        assertThat(AvenueLight.shun(AvenueLight.OUT)).isZero();
        assertThat(AvenueLight.shun(AvenueLight.GUTTERING)).isStrictlyBetween(0.0, AvenueLight.shun(AvenueLight.LIT));
        assertThat(AvenueLight.keepOut(radius + 0.2, 0, -0.5, 0, 0, 0, AvenueLight.shun(AvenueLight.OUT))).containsExactly(-0.5, 0);
        // It burns about 45 s in all, lit far brighter than guttering
        assertThat((AvenueLight.BURN + AvenueLight.GUTTER) / 20).isEqualTo(45);
        assertThat(AvenueLight.light(AvenueLight.LIT)).isGreaterThan(AvenueLight.light(AvenueLight.GUTTERING));
        assertThat(AvenueLight.light(AvenueLight.OUT)).isZero();
        // Kindling wants someone at the post's foot, not on its lamp
        assertThat(AvenueLight.atPost(1.5, 64, 0.5, 0.5, 64, 0.5)).isTrue();
        assertThat(AvenueLight.atPost(0.5, 68, 0.5, 0.5, 64, 0.5)).isFalse();
        assertThat(AvenueLight.atPost(3.5, 64, 0.5, 0.5, 64, 0.5)).isFalse();
    }

    @Test
    void eachFieldStandsItsNotchedStelaeInRanksBeforeItsLedger()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof TallyField field))
                return;
            String at = "seed " + seed + ": the field at " + mark.x() + " " + mark.z();
            var faces = field.faces();
            var right = field.head().getClockWise();
            int feet = mark.feet();
            assertThat(field.stelae()).as(at).hasSizeBetween(TallyField.STELAE_LEAST, TallyField.STELAE_MOST);
            assertThat(field.stelae().stream().filter(stela -> stela.height() == TallyField.TALL_MOST)).as(at + ": its tallest").hasSizeGreaterThanOrEqualTo(TallyField.TALLEST);
            var counts = new HashSet<Integer>();
            for (var stela : field.stelae())
            {
                String one = at + ": the stela at " + stela.leftX() + " " + stela.leftZ();
                assertThat(stela.height()).as(one).isBetween(TallyField.TALL_LEAST, TallyField.TALL_MOST);
                assertThat(counts.add(stela.notches())).as(one + " should carry a count of its own, not " + stela.notches()).isTrue();
                int[][] columns = { { stela.leftX(), stela.leftZ() }, { stela.leftX() + right.getStepX(), stela.leftZ() + right.getStepZ() } };
                int notches = 0;
                for (int side = 0; side < 2; side++)
                {
                    int cx = columns[side][0], cz = columns[side][1];
                    assertThat(built(plan, cx, feet, cz)).as(one + ": its foot").isEqualTo(ShoresBuild.TRACK);
                    for (int course = 1; course <= stela.height(); course++)
                    {
                        int code = field.stela(cx, feet + course, cz);
                        assertThat(code).as(one + ": its course %d", course).isGreaterThanOrEqualTo(0);
                        assertThat(Direction.from2DDataValue(code & 3)).as(one).isEqualTo(faces);
                        int shoulder = TallyField.shoulder(code);
                        if (course == stela.height())
                        {
                            assertThat(shoulder).as(one + ": its head").isEqualTo(side == 0 ? TallyField.LEFT : TallyField.RIGHT);
                            assertThat(TallyField.notches(code)).isZero();
                        }
                        else
                        {
                            assertThat(shoulder).isEqualTo(TallyField.SQUARE);
                            assertThat(TallyField.notches(code)).isBetween(0, TallyField.PER_BLOCK);
                            notches += TallyField.notches(code);
                        }
                    }
                    assertThat(built(plan, cx, feet + stela.height() + 1, cz)).as(one + ": over its head").isEqualTo(ShoresBuild.EMPTY);
                }
                assertThat(notches).as(one + ": its notches").isEqualTo(stela.notches());
            }
            // The ledger: plain, its book across two courses, plain, then its rounded head over a crown, the urn at its foot
            int[] ledger = field.ledger();
            var parts = new ArrayList<Integer>();
            for (int course = 1; course <= TallyField.LEDGER_TALL; course++)
            {
                for (int side = -1; side <= 1; side++)
                {
                    int code = field.ledger(ledger[0] + side * right.getStepX(), feet + course, ledger[1] + side * right.getStepZ());
                    assertThat(code).as(at + ": its ledger at course %d side %d", course, side).isGreaterThanOrEqualTo(0);
                    assertThat(Direction.from2DDataValue(code & 3)).isEqualTo(faces);
                    parts.add(TallyField.part(code));
                }
            }
            assertThat(parts).as(at + ": its ledger, from its foot up").containsExactly(
                    TallyField.PLAIN, TallyField.PLAIN, TallyField.PLAIN,
                    TallyField.BOOK + 3, TallyField.BOOK + 4, TallyField.BOOK + 5,
                    TallyField.BOOK, TallyField.BOOK + 1, TallyField.BOOK + 2,
                    TallyField.PLAIN, TallyField.PLAIN, TallyField.PLAIN,
                    TallyField.LEFT, TallyField.CROWN, TallyField.RIGHT);
            int[] urn = mark.urn();
            assertThat(built(plan, urn[0], urn[1], urn[2])).isEqualTo(ShoresBuild.URN);
            assertThat(new int[] { urn[0] + field.head().getStepX(), urn[2] + field.head().getStepZ() }).isEqualTo(ledger);
            assertThat(field.among(urn[0], urn[2])).as(at + ": the urn on the ash").isTrue();
        });
    }

    @Test
    void everyStelaFaceAndTheUrnAreReachedOnFootAmongTheStelae()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof TallyField field))
                return;
            String at = "seed " + seed + ": the field at " + mark.x() + " " + mark.z();
            int[] entry = field.entry();
            assertThat(stands(plan, entry[0], entry[1], entry[2])).as(at + ": its foot").isTrue();
            assertThat(field.among(entry[0], entry[2])).as(at + ": its foot on the ash").isTrue();
            var reached = walk(plan, mark, entry);
            var faces = field.faces();
            var right = field.head().getClockWise();
            for (var stela : field.stelae())
            {
                boolean before = false;
                for (int side = 0; side < 2; side++)
                {
                    int fx = stela.leftX() + side * right.getStepX() + faces.getStepX();
                    int fz = stela.leftZ() + side * right.getStepZ() + faces.getStepZ();
                    before |= reached.contains(key(fx, mark.feet() + 1, fz));
                }
                assertThat(before).as(at + ": before the stela at %d %d", stela.leftX(), stela.leftZ()).isTrue();
            }
            int[] urn = mark.urn();
            assertThat(reached).as(at + ": before the urn").contains(key(urn[0] + faces.getStepX(), urn[1], urn[2] + faces.getStepZ()));
            // Lingering anywhere it can be walked to on its ash is among the stelae
            assertThat(field.floorSize()).as(at).isGreaterThan(field.stelae().size() * 8);
            int off = mark.reach() + 1;
            assertThat(field.among(mark.x() + off, mark.z())).isFalse();
        });
    }

    @Test
    void aFieldCountsWhoeverLingersAndRunsOutAfterAWhile()
    {
        int linger = 0;
        int ticks = 0;
        while (!FieldCount.counted(linger))
        {
            linger = FieldCount.lingered(linger, true);
            ticks++;
        }
        // About 5 s among the stelae, then 15 s of count
        assertThat(ticks).isEqualTo(FieldCount.LINGER_TICKS).isEqualTo(5 * 20);
        assertThat(FieldCount.runsOut()).isEqualTo(15 * 20);
        // Stepping off the field loses it twice as fast, never below nothing
        assertThat(FieldCount.lingered(10, false)).isEqualTo(10 - FieldCount.LINGER_FADES);
        assertThat(FieldCount.lingered(1, false)).isZero();
        // On the field's ground, not over it on a stela's head
        assertThat(FieldCount.onGround(65, 64)).isTrue();
        assertThat(FieldCount.onGround(64 + 1 + TallyField.TALL_MOST, 64)).isFalse();
        assertThat(FieldCount.FADE_TICKS).isLessThan(FieldCount.STROKE_TICKS);
    }

    @Test
    void eachAlmsTableStandsOnADaisUpAFlightWithItsBowlsBeforeTheUrn()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof AlmsShrine shrine))
                return;
            String at = "seed " + seed + ": the shrine at " + mark.x() + " " + mark.z();
            int feet = mark.feet();
            int dais = shrine.dais();
            assertThat(shrine.rise()).as(at).isBetween(AlmsShrine.RISE_LEAST, AlmsShrine.RISE_MOST);
            assertThat(dais).isEqualTo(feet + shrine.rise() + 1);
            assertThat(shrine.half()).as(at).isBetween(AlmsShrine.HALF_LEAST, AlmsShrine.HALF_MOST);
            assertThat(shrine.head()).as(at + ": its back to the throne or the sea").isIn(Direction.NORTH, Direction.SOUTH);
            // A step for each block it rises, climbing toward the dais, the top one level with the dais's top
            var stair = shrine.head() == Direction.NORTH ? ShoresBuild.STAIR : ShoresBuild.STAIR_SOUTH;
            for (int step = 1; step <= shrine.rise(); step++)
            {
                int[] block = shrine.step(step);
                assertThat(block[1]).isEqualTo(dais - step);
                assertThat(mark.at(block[0], block[1], block[2])).as(at + ": step %d", step).isEqualTo(stair);
                for (int over = 1; over <= (step == 1 ? 2 : 3); over++)
                    assertThat(solid(plan, block[0], block[1] + over, block[2])).as(at + ": over step %d", step).isFalse();
            }
            // Its bowls stand on the table, all of them heaped, a row before the urn's
            assertThat(shrine.bowls()).as(at).hasSizeBetween(AlmsShrine.BOWLS_LEAST, AlmsShrine.BOWLS_MOST);
            var head = shrine.head();
            for (int[] bowl : shrine.bowls())
            {
                assertThat(bowl[1]).isEqualTo(dais + 1);
                assertThat(mark.at(bowl[0], bowl[1], bowl[2])).isEqualTo(ShoresBuild.ALMS);
                assertThat(AlmsShrine.kind(shrine.piece(bowl[0], bowl[1], bowl[2]))).isEqualTo(AlmsShrine.BOWL);
                int table = shrine.piece(bowl[0], dais, bowl[2]);
                assertThat(table).as(at + ": the table under a bowl").isNotNegative();
                assertThat(AlmsShrine.kind(table)).isEqualTo(AlmsShrine.TABLE);
                assertThat(Direction.from2DDataValue(table & 3)).as(at + ": the table's front").isEqualTo(head.getOpposite());
            }
            // The urn under the lintel, posts either side, the back wall behind it four tall
            int[] urn = mark.urn();
            assertThat(urn[1]).isEqualTo(dais);
            assertThat(mark.at(urn[0], dais + AlmsShrine.WALL - 1, urn[2])).isEqualTo(ShoresBuild.RUNE);
            var right = head.getClockWise();
            for (int side : new int[] { -AlmsShrine.POST_OFF, AlmsShrine.POST_OFF })
                for (int y = dais; y < dais + AlmsShrine.WALL - 1; y++)
                    assertThat(mark.at(urn[0] + side * right.getStepX(), y, urn[2] + side * right.getStepZ())).as(at + ": a post").isEqualTo(ShoresBuild.ASHLAR);
            for (int y = dais; y < dais + AlmsShrine.WALL; y++)
                assertThat(mark.at(urn[0] + head.getStepX(), y, urn[2] + head.getStepZ())).as(at + ": the back wall").isEqualTo(ShoresBuild.ASHLAR);
            for (int y = dais + 1; y < dais + AlmsShrine.WALL - 1; y++)
                assertThat(solid(plan, urn[0], y, urn[2])).as(at + ": over the urn").isFalse();
        });
    }

    @Test
    void theUrnIsReachedUpTheFlightAndRoundTheTable()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof AlmsShrine shrine))
                return;
            String at = "seed " + seed + ": the shrine at " + mark.x() + " " + mark.z();
            int[] entry = shrine.entry();
            assertThat(stands(plan, entry[0], entry[1], entry[2])).as(at + ": before its flight").isTrue();
            var reached = walk(plan, mark, entry);
            for (int step = 1; step <= shrine.rise(); step++)
            {
                int[] block = shrine.step(step);
                assertThat(reached).as(at + ": on step %d", step).contains(key(block[0], block[1] + 1, block[2]));
            }
            int[] before = shrine.beforeUrn();
            assertThat(reached).as(at + ": before the urn").contains(key(before[0], before[1], before[2]));
            // Someone at the urn stands before every bowl within reach of a hand, across the table
            for (int[] bowl : shrine.bowls())
                assertThat(Math.hypot(bowl[0] - before[0], bowl[2] - before[2])).isLessThan(AlmsShrine.HALF_MOST + 1);
        });
    }

    @Test
    void takingAgainSoonIsGreedAndTheHandfulFallsRoundTheTaker()
    {
        assertThat(AlmsGreed.greedy(AlmsGreed.NEVER, 1000)).isFalse();
        assertThat(AlmsGreed.greedy(1000, 1000 + AlmsGreed.WINDOW - 1)).isTrue();
        assertThat(AlmsGreed.greedy(1000, 1000 + AlmsGreed.WINDOW)).isFalse();
        assertThat(AlmsGreed.WINDOW).isEqualTo(60 * 20);
        // About 2 s of glinting, gentler than the hall's bite
        assertThat(AlmsGreed.LIES).isBetween(30, 50);
        assertThat(AlmsGreed.BITE).isLessThan(net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerPattern.BITE_DAMAGE);
        for (long seed = 0; seed < 50; seed++)
        {
            var coins = AlmsGreed.scatter(seed);
            assertThat(coins.getFirst()).containsExactly(0, 0);
            assertThat(coins).hasSizeBetween(3, AlmsGreed.COINS);
            for (int a = 1; a < coins.size(); a++)
            {
                assertThat(Math.hypot(coins.get(a)[0], coins.get(a)[1])).isBetween(AlmsGreed.NEAR, AlmsGreed.FAR);
                for (int b = 0; b < a; b++)
                    assertThat(Math.hypot(coins.get(a)[0] - coins.get(b)[0], coins.get(a)[1] - coins.get(b)[1])).isGreaterThanOrEqualTo(AlmsGreed.SPACING);
            }
            // With a wall at the taker's back and a table before them, as before an urn, the whole handful still falls, all on open ground
            AlmsGreed.Ground beforeUrn = (x, z) -> z > -0.6 && z < 0.6 || z >= 0.6 && Math.abs(x) > 1.6 || z <= -0.6 && z > -2.6;
            var around = AlmsGreed.scatter(seed, beforeUrn);
            assertThat(around).as("seed %d", seed).hasSize(AlmsGreed.COINS);
            for (int a = 1; a < around.size(); a++)
                assertThat(beforeUrn.takes(around.get(a)[0], around.get(a)[1])).isTrue();
        }
    }

    @Test
    void eachCourtIsSunkInsideAKerbUnderAGallowsHangingItsCenserOverTheUrn()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof CenserCourt court))
                return;
            String at = "seed " + seed + ": the court at " + mark.x() + " " + mark.z();
            assertThat(court.half()).as(at).isBetween(CenserCourt.HALF_LEAST, CenserCourt.HALF_MOST);
            assertThat(court.depth()).as(at).isBetween(CenserCourt.DEPTH_LEAST, CenserCourt.DEPTH_MOST);
            int floor = court.court();
            int feet = court.feet();
            assertThat(feet + 1 - floor).as(at + ": sunk a step a block").isEqualTo(court.depth());
            var head = court.head();
            var right = head.getClockWise();
            int ring = court.half() + 1;
            for (int along = -ring; along <= ring; along++)
            {
                for (int across = -ring; across <= ring; across++)
                {
                    int x = mark.x() + along * head.getStepX() + across * right.getStepX();
                    int z = mark.z() + along * head.getStepZ() + across * right.getStepZ();
                    if (Math.max(Math.abs(along), Math.abs(across)) <= court.half())
                    {
                        assertThat(solid(plan, x, floor - 1, z)).as(at + ": its floor at %d %d", x, z).isTrue();
                        continue;
                    }
                    // Lined up to the land and kerbed a block over it, but for the stair's gap
                    for (int y = floor - 1; y < feet; y++)
                        assertThat(solid(plan, x, y, z)).as(at + ": its lining at %d %d %d", x, y, z).isTrue();
                    boolean gap = along == -ring && Math.abs(across) <= CenserCourt.FLIGHT_HALF;
                    assertThat(built(plan, x, feet + 1, z)).as(at + ": its kerb at %d %d", x, z).isEqualTo(gap ? ShoresBuild.EMPTY : ShoresBuild.ASHLAR);
                }
            }
            for (int step = 1; step <= court.depth(); step++)
            {
                int[] block = court.step(step);
                int code = court.piece(block[0], block[1], block[2]);
                assertThat(CenserCourt.kind(code)).as(at + ": step %d", step).isEqualTo(CenserCourt.STAIR);
                assertThat(Direction.from2DDataValue(code & 3)).as(at + ": step %d climbs out", step).isEqualTo(head.getOpposite());
                assertThat(block[1]).as(at + ": step %d", step).isEqualTo(feet - step + 1);
            }
            // The urn on its step, the censer hung two over it on its chain from the beam, the beam across on posts rising from the kerb
            int[] urn = mark.urn();
            assertThat(built(plan, urn[0], urn[1], urn[2])).isEqualTo(ShoresBuild.URN);
            assertThat(urn[1]).isEqualTo(floor + 1);
            assertThat(built(plan, urn[0], floor, urn[2])).isEqualTo(ShoresBuild.ASHLAR);
            int[] censer = court.censer();
            assertThat(censer[1]).isEqualTo(urn[1] + 2);
            assertThat(CenserCourt.kind(court.piece(censer[0], censer[1], censer[2]))).isEqualTo(CenserCourt.CENSE);
            assertThat(solid(plan, urn[0], urn[1] + 1, urn[2])).as(at + ": between the urn and the censer").isFalse();
            for (int y = censer[1] + 1; y < floor + CenserCourt.BEAM; y++)
                assertThat(CenserCourt.kind(court.piece(censer[0], y, censer[2]))).as(at + ": the chain").isEqualTo(CenserCourt.CHAIN);
            for (int across = -ring; across <= ring; across++)
                assertThat(built(plan, mark.x() + across * right.getStepX(), floor + CenserCourt.BEAM, mark.z() + across * right.getStepZ()))
                        .as(at + ": the beam").isEqualTo(ShoresBuild.ASHLAR);
            for (int side : new int[] { -ring, ring })
                for (int y = feet + 2; y < floor + CenserCourt.BEAM; y++)
                    assertThat(built(plan, mark.x() + side * right.getStepX(), y, mark.z() + side * right.getStepZ())).as(at + ": a post")
                            .isEqualTo(ShoresBuild.ASHLAR);
        });
    }

    @Test
    void theUrnIsReachedDownTheStairAndTheLandUpItWithRoomOverEveryTread()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof CenserCourt court))
                return;
            String at = "seed " + seed + ": the court at " + mark.x() + " " + mark.z();
            int[] entry = court.entry();
            assertThat(stands(plan, entry[0], entry[1], entry[2])).as(at + ": before its stair").isTrue();
            var reached = walk(plan, mark, entry);
            for (int step = 1; step <= court.depth(); step++)
            {
                int[] block = court.step(step);
                assertThat(reached).as(at + ": on step %d", step).contains(key(block[0], block[1] + 1, block[2]));
                // Three clear over each tread, two over the top one
                for (int y = block[1] + 1; y <= block[1] + (step == 1 ? 2 : 3); y++)
                    assertThat(solid(plan, block[0], y, block[2])).as(at + ": over step %d", step).isFalse();
            }
            int[] before = court.beforeUrn();
            assertThat(reached).as(at + ": before the urn").contains(key(before[0], before[1], before[2]));
            var out = walk(plan, mark, before);
            assertThat(out).as(at + ": climbing out").contains(key(entry[0], entry[1], entry[2]));
            // Every place on its floor is reached
            for (int dz = -court.half(); dz <= court.half(); dz++)
                for (int dx = -court.half(); dx <= court.half(); dx++)
                    if (stands(plan, mark.x() + dx, court.court(), mark.z() + dz))
                        assertThat(reached).as(at + ": its floor at %d %d", mark.x() + dx, mark.z() + dz).contains(key(mark.x() + dx, court.court(), mark.z() + dz));
        });
    }

    @Test
    void theSmokeHidesWhoeverStandsOnTheCourtsFloorAndNobodyOnTheLand()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof CenserCourt court))
                return;
            String at = "seed " + seed + ": the court at " + mark.x() + " " + mark.z();
            for (int dz = -court.half(); dz <= court.half(); dz++)
                for (int dx = -court.half(); dx <= court.half(); dx++)
                {
                    int x = mark.x() + dx, z = mark.z() + dz;
                    if (stands(plan, x, court.court(), z))
                        assertThat(court.inSmoke(x + 0.5, court.court() + EYE, z + 0.5)).as(at + ": an eye on its floor at %d %d", x, z).isTrue();
                }
            int[] entry = court.entry();
            assertThat(court.inSmoke(entry[0] + 0.5, entry[1] + EYE, entry[2] + 0.5)).as(at + ": an eye before its stair").isFalse();
            assertThat(court.inSmoke(mark.x() + 0.5, court.feet() + 1 + EYE, mark.z() + 0.5)).as(at + ": an eye standing at the land's height").isFalse();
            assertThat(court.smokeTop()).as(at + ": up to its rim").isEqualTo(court.feet() + 1 + CenserCourt.SMOKE_OVER);
            int ring = court.half() + 1;
            assertThat(court.inSmoke(mark.x() + ring + 0.5, court.court() + 1, mark.z() + 0.5)).as(at + ": in its wall").isFalse();
        });
    }

    @Test
    void eachFrameHangsItsBellBetweenPiersUnderARunedLintelOverTheUrn()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof BellFrame frame))
                return;
            String at = "seed " + seed + ": the frame at " + mark.x() + " " + mark.z();
            assertThat(frame.half()).as(at).isBetween(BellFrame.HALF_LEAST, BellFrame.HALF_MOST);
            var head = frame.head();
            assertThat(head.getAxis() == Direction.Axis.Z).as(at + ": across the throne's light").isTrue();
            var right = head.getClockWise();
            int floor = frame.platform();
            assertThat(floor).as(at + ": a block over the land").isEqualTo(frame.feet() + 2);
            for (int along = -BellFrame.DEPTH; along <= BellFrame.DEPTH; along++)
                for (int across = -frame.half(); across <= frame.half(); across++)
                {
                    int x = mark.x() + along * head.getStepX() + across * right.getStepX();
                    int z = mark.z() + along * head.getStepZ() + across * right.getStepZ();
                    assertThat(built(plan, x, floor - 1, z)).as(at + ": its flags at %d %d", x, z).isEqualTo(ShoresBuild.FLAGSTONE);
                }
            // The piers, the lintel with its rune and the wing walls, all in one line across
            for (int side : new int[] { -BellFrame.PIER, BellFrame.PIER })
                for (int y = floor; y < floor + BellFrame.PIERS_TALL; y++)
                    assertThat(built(plan, mark.x() + side * right.getStepX(), y, mark.z() + side * right.getStepZ())).as(at + ": a pier")
                            .isEqualTo(ShoresBuild.ASHLAR);
            for (int across = -BellFrame.PIER; across <= BellFrame.PIER; across++)
                assertThat(built(plan, mark.x() + across * right.getStepX(), floor + BellFrame.LINTEL, mark.z() + across * right.getStepZ()))
                        .as(at + ": the lintel").isEqualTo(across == 0 ? ShoresBuild.RUNE : ShoresBuild.ASHLAR);
            for (int out = BellFrame.PIER + 1; out <= frame.half(); out++)
                for (int side : new int[] { -out, out })
                {
                    int x = mark.x() + side * right.getStepX(), z = mark.z() + side * right.getStepZ();
                    assertThat(built(plan, x, floor, z)).as(at + ": a wing").isEqualTo(ShoresBuild.ASHLAR);
                    assertThat(built(plan, x, floor + BellFrame.WING_LEAST - 1, z)).as(at + ": a wing").isEqualTo(ShoresBuild.ASHLAR);
                    assertThat(built(plan, x, floor + BellFrame.WING_TALL, z)).as(at + ": over a wing").isEqualTo(ShoresBuild.EMPTY);
                }
            // Nothing but the rope and the urn stands under the bell and between the piers
            for (int across = -BellFrame.PIER + 1; across <= BellFrame.PIER - 1; across++)
                for (int y = floor; y < floor + BellFrame.LINTEL; y++)
                {
                    if (across == 0)
                        continue;
                    assertThat(solid(plan, mark.x() + across * right.getStepX(), y, mark.z() + across * right.getStepZ())).as(at + ": beside the rope").isFalse();
                }
            int[] urn = mark.urn();
            assertThat(urn).containsExactly(mark.x(), floor, mark.z());
            assertThat(built(plan, urn[0], urn[1], urn[2])).isEqualTo(ShoresBuild.URN);
            int[] bell = frame.bell();
            assertThat(bell).containsExactly(mark.x(), floor + BellFrame.BELL, mark.z());
            assertThat(bell[1] + 1).as(at + ": hung from the lintel").isEqualTo(floor + BellFrame.LINTEL);
            int code = frame.piece(bell[0], bell[1], bell[2]);
            assertThat(BellFrame.kind(code)).isEqualTo(BellFrame.RING);
            assertThat(Direction.from2DDataValue(code & 3)).as(at + ": swinging along its front").isEqualTo(head);
            int[] rope = frame.rope();
            assertThat(rope[1]).as(at + ": the knot a block over the urn").isEqualTo(urn[1] + 1);
            assertThat(BellFrame.kind(frame.piece(rope[0], rope[1], rope[2]))).isEqualTo(BellFrame.KNOT);
            for (int y = rope[1] + 1; y <= floor + BellFrame.ROPE_HIGH; y++)
                assertThat(BellFrame.kind(frame.piece(rope[0], y, rope[2]))).as(at + ": the rope").isEqualTo(BellFrame.ROPE);
            for (int y = floor + BellFrame.ROPE_HIGH + 1; y < bell[1]; y++)
                assertThat(built(plan, rope[0], y, rope[2])).as(at + ": the bell's mouth").isEqualTo(ShoresBuild.EMPTY);
            for (boolean front : new boolean[] { true, false })
            {
                int[] step = frame.step(front);
                int piece = frame.piece(step[0], step[1], step[2]);
                assertThat(BellFrame.kind(piece)).as(at + ": a step").isEqualTo(BellFrame.STAIR);
                assertThat(Direction.from2DDataValue(piece & 3)).as(at + ": a step climbing on").isEqualTo(front ? head : head.getOpposite());
                assertThat(step[1] + 1).as(at + ": level with the flags at its top").isEqualTo(floor);
            }
        });
    }

    @Test
    void theUrnIsReachedUpEitherStepAndTheLandAgainWithRoomOverEachTread()
    {
        forEachMark((seed, plan, dominion, mark) ->
        {
            if (!(mark instanceof BellFrame frame))
                return;
            String at = "seed " + seed + ": the frame at " + mark.x() + " " + mark.z();
            int[] entry = frame.entry();
            assertThat(stands(plan, entry[0], entry[1], entry[2])).as(at + ": before its step").isTrue();
            var reached = walk(plan, mark, entry);
            for (boolean front : new boolean[] { true, false })
            {
                int[] step = frame.step(front);
                assertThat(reached).as(at + ": on its %s step", front ? "front" : "back").contains(key(step[0], step[1] + 1, step[2]));
                // A single tread, the top one: two clear over it
                for (int y = step[1] + 1; y <= step[1] + 2; y++)
                    assertThat(solid(plan, step[0], y, step[2])).as(at + ": over a step").isFalse();
            }
            int[] before = frame.beforeUrn();
            assertThat(reached).as(at + ": before the urn").contains(key(before[0], before[1], before[2]));
            var head = frame.head();
            int[] behind = { mark.x() + (BellFrame.DEPTH + 2) * head.getStepX(), frame.feet() + 1, mark.z() + (BellFrame.DEPTH + 2) * head.getStepZ() };
            assertThat(reached).as(at + ": through the frame and down its back").contains(key(behind[0], behind[1], behind[2]));
            assertThat(walk(plan, mark, before)).as(at + ": down again").contains(key(entry[0], entry[1], entry[2]));
        });
    }

    @Test
    void aPulledBellStrikesThreeTimesSwingingEachWayThenHangsStill()
    {
        int strokes = 0;
        float last = 0;
        for (int age = 0; age <= BellToll.LENGTH; age++)
        {
            float swing = BellToll.swing(age);
            assertThat(Math.abs(swing)).isLessThanOrEqualTo(BellToll.SWING + 1e-4F);
            if (!BellToll.strikes(age))
                continue;
            strokes++;
            assertThat(Math.abs(swing)).as("at the end of a swing at %d", age).isGreaterThan(BellToll.SWING * 0.9F);
            assertThat(Math.signum(swing)).as("the other way at %d", age).isNotEqualTo(Math.signum(last));
            last = swing;
        }
        assertThat(strokes).isEqualTo(BellToll.STROKES);
        assertThat(BellToll.swing(0)).isZero();
        assertThat(BellToll.swing(BellToll.LENGTH)).isZero();
        assertThat(Math.abs(BellToll.swing(BellToll.LENGTH - 5))).as("dying away").isLessThan(BellToll.SWING * 0.05F);
        assertThat(BellToll.still(BellToll.NEVER, 0)).isFalse();
        assertThat(BellToll.still(1000, 1000)).isTrue();
        assertThat(BellToll.still(1000, 1000 + BellToll.STILL - 1)).isTrue();
        assertThat(BellToll.still(1000, 1000 + BellToll.STILL)).isFalse();
        assertThat(BellToll.LENGTH).as("still again only once it hangs still").isLessThan(BellToll.STILL);
    }

    @Test
    void aLuredHeraldHearsTheBellFromAfarAndWatchesOnlyTowardIt()
    {
        assertThat(BellToll.hears(0, 70, 0, 0, 70, -BellToll.REACH + 1)).isTrue();
        assertThat(BellToll.hears(0, 70, 0, 0, 70, -BellToll.REACH - 1)).isFalse();
        // A Herald at the origin, its bell 30 to the north
        assertThat(BellToll.watches(0, 0, 0, -30, 0, -10)).as("on the way").isTrue();
        assertThat(BellToll.watches(0, 0, 0, -30, 10, -40)).as("past it, a little aside").isTrue();
        assertThat(BellToll.watches(0, 0, 0, -30, 20, -10)).as("well aside").isFalse();
        assertThat(BellToll.watches(0, 0, 0, -30, 0, 10)).as("behind").isFalse();
        assertThat(BellToll.watches(0, 0, 0, -30, 0.5, 0.5)).as("at its feet").isTrue();
    }

    @Test
    void marksAreLaidTheSameEveryTime()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            ShoresPlan.clear();
            var again = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var one = plan.marks(dominion).marks();
                var other = again.marks(dominion).marks();
                assertThat(other).hasSameSizeAs(one);
                for (int index = 0; index < one.size(); index++)
                {
                    assertThat(other.get(index).x()).isEqualTo(one.get(index).x());
                    assertThat(other.get(index).z()).isEqualTo(one.get(index).z());
                    assertThat(other.get(index).feet()).isEqualTo(one.get(index).feet());
                    assertThat(other.get(index).urn()).isEqualTo(one.get(index).urn());
                }
            }
        }
    }

    // ---- Helpers

    /** Whether the light from the eye to a place first meets the mark itself, not the land or its urn. */
    private static boolean behindMark(ShoresPlan plan, ShoresMark mark, int[] eye, double tx, double ty, double tz)
    {
        double dx = tx - (eye[0] + 0.5), dy = ty - (eye[1] + 0.5), dz = tz - (eye[2] + 0.5);
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        for (double along = length - 0.5; along > 2; along -= 0.25)
        {
            double share = along / length;
            int x = (int) Math.floor(eye[0] + 0.5 + dx * share);
            int y = (int) Math.floor(eye[1] + 0.5 + dy * share);
            int z = (int) Math.floor(eye[2] + 0.5 + dz * share);
            if (along < length - 24)
                return false;
            var own = mark.covers(x, z) ? mark.at(x, y, z) : ShoresBuild.EMPTY;
            if (own.solid() && own != ShoresBuild.URN)
                return true;
            if (solid(plan, x, y, z))
                return false;
        }
        return false;
    }

    private static boolean open(ShoresPlan plan, List<ShoresStructure> structures, int x, int z)
    {
        int land = ShoresTerrain.top(plan, x, z);
        if (land == NONE || ShoresTerrain.surface(plan, x, z) != land)
            return false;
        for (var structure : structures)
        {
            if (structure.builtSpan(x, z) != null)
                return false;
        }
        return true;
    }

    private static double nearest(Map<Long, List<int[]>> sites, int x, int z)
    {
        double best = Double.MAX_VALUE;
        for (int ring = 0; ring <= 8; ring++)
        {
            for (int bz = -ring; bz <= ring; bz++)
            {
                for (int bx = -ring; bx <= ring; bx++)
                {
                    if (Math.max(Math.abs(bx), Math.abs(bz)) != ring)
                        continue;
                    var in = sites.get(bin(x + bx * 16, z + bz * 16));
                    if (in == null)
                        continue;
                    for (int[] site : in)
                        best = Math.min(best, Math.hypot(site[0] - x, site[1] - z));
                }
            }
            if (best <= ring * 16)
                return best;
        }
        return best;
    }

    private static long bin(int x, int z)
    {
        return (long) Math.floorDiv(x, 16) << 32 | Math.floorDiv(z, 16) & 0xFFFF_FFFFL;
    }

    /** Every place feet can stand within a mark's reach walking from a place, stepping up or down a block. */
    private static Set<Long> walk(ShoresPlan plan, ShoresMark mark, int[] from)
    {
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        seen.add(key(from[0], from[1], from[2]));
        queue.add(from);
        while (!queue.isEmpty())
        {
            int[] at = queue.poll();
            for (int[] side : SIDES)
            {
                int nx = at[0] + side[0];
                int nz = at[2] + side[1];
                if (!mark.covers(nx, nz))
                    continue;
                for (int to : new int[] { at[1], at[1] + 1, at[1] - 1 })
                {
                    if (!stands(plan, nx, to, nz) || to > at[1] && solid(plan, at[0], at[1] + 2, at[2]))
                        continue;
                    if (seen.add(key(nx, to, nz)))
                        queue.add(new int[] { nx, to, nz });
                    break;
                }
            }
        }
        return seen;
    }

    private static boolean stands(ShoresPlan plan, int x, int y, int z)
    {
        return solid(plan, x, y - 1, z) && !solid(plan, x, y, z) && !solid(plan, x, y + 1, z);
    }

    private static ShoresBuild built(ShoresPlan plan, int x, int y, int z)
    {
        var structures = plan.structures(ShoresTerrain.dominionNear(x));
        int land = ShoresTerrain.top(plan, x, z);
        for (int index = structures.size() - 1; index >= 0; index--)
        {
            var structure = structures.get(index);
            var span = structure.builtSpan(x, z);
            if (span == null || y < span[0] || y > span[1])
                continue;
            var build = structure.at(x, y, z, land);
            if (build != ShoresBuild.EMPTY)
                return build;
        }
        return ShoresBuild.EMPTY;
    }

    private static boolean solid(ShoresPlan plan, int x, int y, int z)
    {
        var build = built(plan, x, y, z);
        if (build != ShoresBuild.EMPTY)
            return build.solid();
        int ground = ShoresTerrain.surface(plan, x, z);
        return ground != NONE && y <= ground;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | y & 0xFFF;
    }

    private interface DominionCheck
    {
        void check(long seed, ShoresPlan plan, int dominion);
    }

    private interface MarkCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresMark mark);
    }

    private static void forEachMarked(DominionCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                if (ShoresMarks.built(plan.pilgrim(dominion)))
                    check.check(seed, plan, dominion);
            }
        }
    }

    private static void forEachMark(MarkCheck check)
    {
        forEachMarked((seed, plan, dominion) -> plan.marks(dominion).marks().forEach(mark -> check.check(seed, plan, dominion, mark)));
    }
}
