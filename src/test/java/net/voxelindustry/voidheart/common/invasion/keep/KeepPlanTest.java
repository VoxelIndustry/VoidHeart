package net.voxelindustry.voidheart.common.invasion.keep;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class KeepPlanTest
{
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };

    /** Seeds turning the fortress each of the four ways. */
    private static long seedTurned(int turns)
    {
        for (long seed = 0; ; seed++)
        {
            if (KeepPlan.of(seed).turns() == turns)
                return seed;
        }
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 2, 3 })
    void theTearIsClimbedToFromTheGate(int turns)
    {
        var plan = KeepPlan.of(seedTurned(turns));
        var walker = new KeepWalker(plan, plan.gate());
        assertThat(walker.reaches(plan.chamber())).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 2, 3 })
    void theWallWalkAndEveryTowerRoofAreClimbedTo(int turns)
    {
        var plan = KeepPlan.of(seedTurned(turns));
        var walker = new KeepWalker(plan, plan.gate());
        for (int side = 0; side < 4; side++)
        {
            int[] corner = KeepPlan.turned(KeepPlan.CURTAIN, KeepPlan.CURTAIN, side + turns);
            assertThat(walker.reaches(new int[] { corner[0], KeepPlan.TOWER_ROOF + 1, corner[1] })).as("the roof of tower %d", side).isTrue();
            int[] walk = KeepPlan.turned(-20, KeepPlan.CURTAIN_INNER, side + turns);
            assertThat(walker.reaches(new int[] { walk[0], KeepPlan.WALK + 1, walk[1] })).as("the walk of side %d", side).isTrue();
        }
    }

    /** Every tread has three blocks clear over it, the top one two, and the top one is level with a floor it leads onto. */
    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 2, 3 })
    void everyStairFollowsTheStairRule(int turns)
    {
        assertThat(stairsFollowingTheRule(KeepPlan.of(seedTurned(turns)))).isGreaterThan(50);
    }

    /** Checks every stair of a plan against the stair rule, and counts them. */
    static int stairsFollowingTheRule(KeepPlan plan)
    {
        int stairs = 0;
        for (var piece : plan.pieces())
        {
            for (int at = 0; at < piece.size(); at++)
            {
                int code = piece.codes()[at];
                if (KeepBlock.of(code) != KeepBlock.STAIRS)
                    continue;
                stairs++;
                int x = piece.x(at);
                int y = piece.y(at);
                int z = piece.z(at);
                int facing = KeepBlock.facing(code);
                int nextX = x + DX[facing];
                int nextZ = z + DZ[facing];
                boolean top = KeepBlock.of(plan.code(nextX, y + 1, nextZ)) != KeepBlock.STAIRS;
                int clear = top ? 2 : 3;
                for (int up = 1; up <= clear; up++)
                    assertThat(open(plan, x, y + up, z)).as("%d clear over the tread at %d %d %d", clear, x, y, z).isTrue();
                if (top)
                {
                    assertThat(KeepBlock.of(plan.code(nextX, y, nextZ)).isSolid()).as("a floor beyond the top stair at %d %d %d", x, y, z).isTrue();
                    assertThat(open(plan, nextX, y + 1, nextZ) && open(plan, nextX, y + 2, nextZ)).as("room beyond the top stair at %d %d %d", x, y, z).isTrue();
                }
                else
                {
                    assertThat(KeepBlock.facing(plan.code(nextX, y + 1, nextZ))).isEqualTo(facing);
                }
            }
        }
        return stairs;
    }

    @Test
    void theKeepsHallsAreFourHigh()
    {
        var plan = KeepPlan.of(seedTurned(0));
        for (int level = 0; level < KeepPlan.HALLS; level++)
        {
            int floor = level * KeepPlan.LEVEL_PITCH;
            assertThat(KeepBlock.of(plan.code(2, floor - 1, 2)).isSolid()).isTrue();
            for (int h = 0; h < 4; h++)
                assertThat(open(plan, 2, floor + h, 2)).isTrue();
            assertThat(KeepBlock.of(plan.code(2, floor + 4, 2)).isSolid()).isTrue();
        }
        int[] tear = plan.tear();
        assertThat(open(plan, tear[0], tear[1], tear[2])).isTrue();
        assertThat(plan.pieces().getFirst().stage()).isEqualTo(KeepStage.KEEP);
        assertThat(plan.pieces().getFirst().top()).isEqualTo(KeepPlan.KEEP_ROOF + 1);
    }

    @Test
    void piecesRiseStageByStageAndEveryStageRaisesOne()
    {
        var plan = KeepPlan.of(7);
        KeepStage previous = KeepStage.KEEP;
        Set<KeepStage> stages = new HashSet<>();
        for (var piece : plan.pieces())
        {
            assertThat(piece.stage()).isGreaterThanOrEqualTo(previous);
            previous = piece.stage();
            stages.add(piece.stage());
            assertThat(piece.index()).isEqualTo(plan.pieces().indexOf(piece));
        }
        assertThat(stages).containsExactlyInAnyOrder(KeepStage.values());
        assertThat(plan.piecesBefore(KeepStage.KEEP)).isZero();
        assertThat(plan.piecesBefore(KeepStage.CURTAIN)).isEqualTo(1);
    }

    /** No two pieces claim one place, so whatever has risen stays as it rose. */
    @Test
    void noPieceTakesAnothersPlace()
    {
        var plan = KeepPlan.of(11);
        Set<Integer> placed = new HashSet<>();
        for (var piece : plan.pieces())
        {
            for (int at = 0; at < piece.size(); at++)
            {
                int place = piece.places()[at];
                if (piece.codes()[at] == KeepBlock.AIR.code())
                    assertThat(placed.contains(place)).as("%s takes a place already held at %d %d %d", piece.name(), piece.x(at), piece.y(at), piece.z(at)).isFalse();
                else
                    assertThat(KeepBlock.of(plan.code(piece.x(at), piece.y(at), piece.z(at)))).isEqualTo(KeepBlock.of(piece.codes()[at]));
                placed.add(place);
            }
        }
    }

    @Test
    void everyLampHangsOnAWall()
    {
        var plan = KeepPlan.of(3);
        int lamps = 0;
        for (var piece : plan.pieces())
        {
            for (int lamp : piece.lamps())
            {
                lamps++;
                int x = KeepPlan.x(lamp);
                int y = KeepPlan.y(lamp);
                int z = KeepPlan.z(lamp);
                int code = plan.code(x, y, z);
                assertThat(KeepBlock.of(code)).isEqualTo(KeepBlock.LAMP);
                int behind = KeepBlock.facing(code) + 2 & 3;
                assertThat(KeepBlock.of(plan.code(x + DX[behind], y, z + DZ[behind])).isSolid()).as("a wall behind the lamp at %d %d %d", x, y, z).isTrue();
            }
        }
        assertThat(lamps).isGreaterThan(30);
    }

    @Test
    void everyPostHasRoomToStand()
    {
        var plan = KeepPlan.of(5);
        for (var post : plan.posts())
        {
            assertThat(KeepBlock.of(plan.code(post.x(), post.y() - 1, post.z())).isSolid()).as("footing for %s", post).isTrue();
            assertThat(open(plan, post.x(), post.y(), post.z()) && open(plan, post.x(), post.y() + 1, post.z())).as("room for %s", post).isTrue();
        }
        assertThat(plan.posts()).anyMatch(post -> post.kind() == KeepPost.Kind.WYVERN_BAY);
    }

    @Test
    void everyPostStandsOnceItsFloorHasRisen()
    {
        for (int seed = 0; seed < 4; seed++)
        {
            var plan = KeepPlan.of(seed);
            var holder = new java.util.HashMap<Long, Integer>();
            for (var piece : plan.pieces())
            {
                for (int at = 0; at < piece.size(); at++)
                {
                    if (KeepBlock.of(piece.codes()[at]).isSolid())
                        holder.putIfAbsent(((long) piece.x(at) << 40) ^ ((long) piece.y(at) << 20) ^ piece.z(at) & 0xFFFFF, piece.index());
                }
            }
            for (var post : plan.posts())
            {
                var piece = plan.pieces().get(post.piece());
                assertThat(piece.stage()).as("the stage of %s's piece %s", post, piece.name()).isLessThanOrEqualTo(post.stage());
                var floor = holder.get(((long) post.x() << 40) ^ ((long) (post.y() - 1) << 20) ^ post.z() & 0xFFFFF);
                assertThat(floor).as("the piece under %s", post).isNotNull();
                assertThat(floor).as("the piece under %s, standing in %s", post, piece.name()).isLessThanOrEqualTo(post.piece());
            }
        }
    }

    @Test
    void theSeedTurnsTheGate()
    {
        Set<String> gates = new HashSet<>();
        for (int turns = 0; turns < 4; turns++)
        {
            int[] gate = KeepPlan.of(seedTurned(turns)).gate();
            gates.add(gate[0] + "," + gate[2]);
        }
        assertThat(gates).hasSize(4);
    }

    @Test
    void piecesRiseOutOfTheGroundAndPitsSink()
    {
        var plan = KeepPlan.of(9);
        for (var piece : plan.pieces())
        {
            if (piece.name().startsWith("pits"))
            {
                assertThat(piece.sinks()).isTrue();
                assertThat(piece.top()).isNegative();
            }
            else
            {
                assertThat(piece.sinks()).isFalse();
                assertThat(piece.rise()).isPositive();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 2, 3 })
    void anOutpostsBeaconIsClimbedToFromItsGate(int turns)
    {
        var plan = KeepPlan.outpost(KeepPlan.seedTurned(0x5EED_1234L * (turns + 7), turns));
        assertThat(plan.turns()).isEqualTo(turns);
        int[] beacon = plan.beacon();
        assertThat(KeepBlock.of(plan.code(beacon[0], beacon[1], beacon[2]))).isEqualTo(KeepBlock.BEACON);
        var walker = new KeepWalker(plan, plan.outpostGate());
        for (int way = 0; way < 4; way++)
            assertThat(walker.reaches(new int[] { beacon[0] + DX[way], beacon[1], beacon[2] + DZ[way] })).as("beside the beacon, way %d", way).isTrue();
        for (var post : plan.posts())
        {
            if (post.kind() != KeepPost.Kind.BALLISTA)
                assertThat(walker.reaches(new int[] { post.x(), post.y(), post.z() })).as("%s", post).isTrue();
        }
        assertThat(stairsFollowingTheRule(plan)).isEqualTo(KeepPlan.OUTPOST_HALLS * KeepPlan.LEVEL_PITCH);
    }

    @Test
    void anOutpostRisesWholeAtOnceWithRoomForItsGarrison()
    {
        var plan = KeepPlan.outpost(41);
        assertThat(plan.isOutpost()).isTrue();
        assertThat(plan.pieces()).extracting(KeepPiece::name).containsExactly("outpost_tower", "outpost_wall");
        assertThat(plan.pieces()).allMatch(piece -> piece.stage() == KeepStage.KEEP && !piece.sinks());
        for (var post : plan.posts())
        {
            assertThat(KeepBlock.of(plan.code(post.x(), post.y() - 1, post.z())).isSolid()).as("footing for %s", post).isTrue();
            assertThat(open(plan, post.x(), post.y(), post.z()) && open(plan, post.x(), post.y() + 1, post.z())).as("room for %s", post).isTrue();
            assertThat(net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison.troop(plan, plan.posts().indexOf(post))).as("who holds %s", post).isNotNull();
        }
        assertThat(plan.posts()).extracting(KeepPost::kind).contains(KeepPost.Kind.KNIGHT, KeepPost.Kind.BALLISTA, KeepPost.Kind.GATE_GUARD, KeepPost.Kind.HALL);
        int lamps = 0;
        for (var piece : plan.pieces())
        {
            for (int lamp : piece.lamps())
            {
                lamps++;
                int code = plan.code(KeepPlan.x(lamp), KeepPlan.y(lamp), KeepPlan.z(lamp));
                int behind = KeepBlock.facing(code) + 2 & 3;
                assertThat(KeepBlock.of(plan.code(KeepPlan.x(lamp) + DX[behind], KeepPlan.y(lamp), KeepPlan.z(lamp) + DZ[behind])).isSolid()).isTrue();
            }
        }
        assertThat(lamps).isEqualTo(4);
        // Its halls hold halberdiers, not the keep's clergy
        for (int index = 0; index < plan.posts().size(); index++)
        {
            if (plan.posts().get(index).kind() == KeepPost.Kind.HALL)
                assertThat(net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison.troop(plan, index))
                        .isEqualTo(net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison.Troop.HALLEBARDIER);
        }
    }

    @Test
    void aSeedTurnedKeepsItsTurnsAndAKeepsPlanIsNotAnOutposts()
    {
        for (long seed = -40; seed < 40; seed++)
        {
            for (int turns = 0; turns < 4; turns++)
                assertThat(KeepPlan.of(KeepPlan.seedTurned(seed * 0x9E3779B97F4A7C15L, turns)).turns()).isEqualTo(turns);
        }
        assertThat(KeepPlan.of(41).isOutpost()).isFalse();
        assertThat(KeepPlan.of(41)).isNotSameAs(KeepPlan.outpost(41));
    }

    private static boolean open(KeepPlan plan, int x, int y, int z)
    {
        var block = KeepBlock.of(plan.code(x, y, z));
        return block == KeepBlock.NONE || block == KeepBlock.AIR;
    }
}
