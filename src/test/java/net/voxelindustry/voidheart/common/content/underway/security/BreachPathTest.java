package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/** Searches run through vanilla's own path finder, over blocks laid in a map. */
class BreachPathTest
{
    private static final int   FEET  = 64;
    private static final float RANGE = 24;

    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private ServerLevel level;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** A bedrock floor and nothing on it. */
    @BeforeEach
    void setUp()
    {
        blocks.clear();
        // Unrecorded, or every block a search looks at would be kept
        var chunk = mock(LevelChunk.class, withSettings().stubOnly());
        when(chunk.getBlockState(any())).thenAnswer(call -> at(call.getArgument(0)));
        when(chunk.getFluidState(any(BlockPos.class))).thenAnswer(call -> at(call.getArgument(0)).getFluidState());
        var chunks = mock(ServerChunkCache.class, withSettings().stubOnly());
        when(chunks.getChunkNow(anyInt(), anyInt())).thenReturn(chunk);
        level = mock(ServerLevel.class, withSettings().stubOnly());
        when(level.getChunkSource()).thenReturn(chunks);
        when(level.getMinY()).thenReturn(0);
        when(level.getHeight()).thenReturn(256);
        when(level.getWorldBorder()).thenReturn(new WorldBorder());
    }

    @ParameterizedTest(name = "{0} wide, {1} tall")
    @CsvSource({"0.6, 1.95", "0.9, 2.1", "1.0, 2.8", "1.4, 2.6"})
    void find_givenAWalledUpDoorway_thenKicksItSquareOn(float width, float height)
    {
        room(4);
        fill(-1, FEET, 4, 0, FEET + 2, 4, Blocks.COBBLESTONE);

        var breach = find(machine(0.5, 0.5, width, height), new BlockPos(0, FEET, 8));

        assertThat(breach).isNotNull();
        assertThat(breach.way()).isEqualTo(Direction.SOUTH);
        assertThat(breach.stand().getZ() + (int) (width + 1)).isEqualTo(4);
        assertThat(breach.wall()).isNotEmpty().allMatch(pos -> at(pos).is(Blocks.COBBLESTONE));
    }

    /** A block in the box the search gives it, whole blocks where its body is less, makes the place it starts from a wall as well. */
    @ParameterizedTest(name = "{0} wide, {1} tall")
    @CsvSource({"0.6, 1.95", "0.9, 2.1", "1.0, 2.8", "1.4, 2.6"})
    void find_givenABlockedStart_thenStillKicksTheWall(float width, float height)
    {
        room(4);
        fill(-1, FEET, 4, 0, FEET + 2, 4, Blocks.COBBLESTONE);
        fill(-1, FEET + (int) (height + 1) - 1, -1, 2, FEET + (int) (height + 1) - 1, 1, Blocks.COBBLESTONE);

        var breach = find(machine(0.5, 0.5, width, height), new BlockPos(0, FEET, 8));

        assertThat(breach).isNotNull();
        assertThat(breach.wall()).isNotEmpty().allMatch(pos -> at(pos).is(Blocks.COBBLESTONE));
    }

    /** One block wide by its body, a Marshal is searched for as two, so a passage one wide blocks it wherever in it it stands. */
    @Test
    void find_givenAWideMachineInANarrowPassage_thenKicksOut()
    {
        fill(-6, FEET, -6, 6, FEET + 4, 6, Blocks.COBBLESTONE);
        fill(0, FEET, -2, 0, FEET + 3, 2, Blocks.AIR);

        var breach = find(machine(0.5, 0.5, 1.0F, 2.8F), new BlockPos(0, FEET, 9));

        assertThat(breach).isNotNull();
        assertThat(breach.wall()).isNotEmpty().allMatch(pos -> at(pos).is(Blocks.COBBLESTONE));
    }

    /** Every way out is barred, so the search goes over all it can reach, asking again for each place it has been. */
    @ParameterizedTest(name = "{0} wide, {1} tall")
    @CsvSource({"0.6, 1.95", "1.0, 2.8", "1.4, 2.6"})
    void find_givenABlockedStartAndNoWayOut_thenGivesUp(float width, float height)
    {
        room(4);
        fill(-1, FEET + (int) (height + 1) - 1, -1, 2, FEET + (int) (height + 1) - 1, 1, Blocks.COBBLESTONE);

        assertThat(find(machine(0.5, 0.5, width, height), new BlockPos(0, FEET, 8))).isNull();
    }

    /** Places come to by a step up or a drop are asked for again from beside them, and from the step under them. */
    @ParameterizedTest(name = "{0} wide, {1} tall")
    @CsvSource({"0.6, 1.95", "1.0, 2.8", "1.4, 2.6"})
    void find_givenStepsAndDropsOnTheWay_thenEnds(float width, float height)
    {
        room(6);
        fill(-5, FEET, 0, 5, FEET, 2, Blocks.COBBLESTONE);
        fill(-5, FEET + 1, 1, 5, FEET + 1, 1, Blocks.COBBLESTONE);
        fill(-1, FEET, 6, 0, FEET + 2, 6, Blocks.COBBLESTONE);

        var breach = find(machine(0.5, -3.5, width, height), new BlockPos(0, FEET, 10));

        assertThat(breach).isNotNull();
        assertThat(breach.wall()).isNotEmpty().allMatch(pos -> at(pos).is(Blocks.COBBLESTONE) && pos.getZ() == 6);
    }

    /** From a blocked place vanilla lets a mob go on through others, a fall too far for it among them. */
    @Test
    void find_givenABlockedStartOverADeepDrop_thenDoesNotPlanTheFall()
    {
        fill(-6, FEET, -6, 6, FEET + 4, 0, Blocks.BEDROCK);
        fill(0, FEET, -2, 0, FEET + 3, 0, Blocks.AIR);
        fill(-6, FEET - 8, 1, 6, FEET - 1, 14, Blocks.AIR);
        fill(-6, FEET - 9, 1, 6, FEET - 9, 14, Blocks.BEDROCK);
        fill(-6, FEET - 8, 6, 6, FEET - 4, 6, Blocks.COBBLESTONE);

        assertThat(find(machine(0.5, 0.5, 1.0F, 2.8F), new BlockPos(0, FEET - 8, 9))).isNull();
    }

    /** Goes on from every place in reach as the path finder would, start, open floor, steps, drops and walls alike. */
    @ParameterizedTest(name = "{0} wide, {1} tall")
    @CsvSource({"0.6, 1.95", "1.0, 2.8", "1.4, 2.6"})
    void getNeighbors_givenPlacesItWentOnFrom_thenLeavesThemClosed(float width, float height)
    {
        room(6);
        fill(-5, FEET, 0, 5, FEET, 2, Blocks.COBBLESTONE);
        fill(-5, FEET + 1, 1, 5, FEET + 1, 1, Blocks.COBBLESTONE);
        fill(-1, FEET + (int) (height + 1) - 1, -5, 2, FEET + (int) (height + 1) - 1, -3, Blocks.COBBLESTONE);
        var evaluator = new BreachPath.Evaluator();
        evaluator.prepare(new PathNavigationRegion(level, new BlockPos(-32, 32, -32), new BlockPos(32, 96, 32)), machine(0.5, -3.5, width, height));

        var gone = new HashSet<Node>();
        var next = new ArrayDeque<Node>();
        next.add(evaluator.getStart());
        assertThat(next.peek().costMalus).as("The start is blocked").isNegative();
        var neighbors = new Node[32];
        while (!next.isEmpty())
        {
            var node = next.poll();
            if (!gone.add(node))
                continue;
            node.closed = true;
            int count = evaluator.getNeighbors(neighbors, node);
            assertThat(gone).allMatch(before -> before.closed);
            for (int i = 0; i < count; i++)
            {
                assertThat(gone).doesNotContain(neighbors[i]);
                next.add(neighbors[i]);
            }
        }
        assertThat(gone).anyMatch(node -> node.y > FEET).hasSizeGreaterThan(40);
    }

    /** Under a low ceiling the search closes a door's place before it ever goes there, which must not keep it from being kicked. */
    @Test
    void find_givenAShutDoorUnderALowCeiling_thenKicksIt()
    {
        room(4);
        fill(-3, FEET + 2, -3, 3, FEET + 2, 3, Blocks.BEDROCK);
        fill(0, FEET, 4, 0, FEET + 1, 4, Blocks.IRON_DOOR);

        var breach = find(machine(0.5, 0.5, 0.6F, 1.95F), new BlockPos(0, FEET, 8));

        assertThat(breach).isNotNull();
        assertThat(breach.wall()).isNotEmpty().allMatch(pos -> at(pos).is(Blocks.IRON_DOOR));
    }

    @Test
    void find_givenAnOpenWayRound_thenKicksNothing()
    {
        fill(-3, FEET, 3, 2, FEET + 3, 3, Blocks.COBBLESTONE);

        assertThat(find(machine(0.5, 0.5, 0.6F, 1.95F), new BlockPos(0, FEET, 6))).isNull();
    }

    private BreachPath.@Nullable Breach find(SecurityMob machine, BlockPos to)
    {
        // A search that ties its way into a loop never ends of itself
        return assertTimeoutPreemptively(Duration.ofSeconds(10), () -> BreachPath.find(level, machine, to, false));
    }

    private SecurityMob machine(double x, double z, float width, float height)
    {
        var mob = mock(SecurityMob.class, withSettings().stubOnly());
        var pos = new Vec3(x, FEET, z);
        when(mob.level()).thenReturn(level);
        when(mob.position()).thenReturn(pos);
        when(mob.blockPosition()).thenReturn(BlockPos.containing(pos));
        when(mob.getX()).thenReturn(x);
        when(mob.getY()).thenReturn((double) FEET);
        when(mob.getZ()).thenReturn(z);
        when(mob.getBlockY()).thenReturn(FEET);
        when(mob.onGround()).thenReturn(true);
        when(mob.getBbWidth()).thenReturn(width);
        when(mob.getBbHeight()).thenReturn(height);
        when(mob.getBoundingBox()).thenReturn(AABB.ofSize(pos.add(0, height / 2, 0), width, height, width));
        when(mob.maxUpStep()).thenReturn(1F);
        when(mob.getMaxFallDistance()).thenReturn(3);
        when(mob.getAttributeValue(Attributes.FOLLOW_RANGE)).thenReturn((double) RANGE);
        when(mob.getPathfindingMalus(any())).thenAnswer(call -> call.<PathType>getArgument(0).getMalus());
        return mob;
    }

    /** Bedrock walls round a floor, and a roof out of reach. */
    private void room(int half)
    {
        fill(-half, FEET, -half, half, FEET + 6, half, Blocks.BEDROCK);
        fill(1 - half, FEET, 1 - half, half - 1, FEET + 5, half - 1, Blocks.AIR);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block)
    {
        for (var pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1))
            blocks.put(pos.immutable(), block.defaultBlockState());
    }

    private BlockState at(BlockPos pos)
    {
        return blocks.getOrDefault(pos.immutable(), (pos.getY() == FEET - 1 ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState());
    }
}
