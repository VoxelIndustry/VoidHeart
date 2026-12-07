package net.voxelindustry.voidheart.common.ley;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntBinaryOperator;

import static org.assertj.core.api.Assertions.assertThat;

class LeyVeinsTest
{
    private static final long SEED = 1234567L;
    private static final int GROUND = 70;
    private static final IntBinaryOperator FLAT = (x, z) -> GROUND;

    private static LeyNode node(long id, int x, int z, LeyNodeKind kind)
    {
        return new LeyNode(id, x, z, kind, 0.5F, 3, 1);
    }

    @Test
    void sameSeedAndNode_giveTheSameVeins()
    {
        var node = node(42, 300, -900, LeyNodeKind.WILD);
        assertThat(LeyVeins.around(SEED, node, FLAT)).isEqualTo(LeyVeins.around(SEED, node, FLAT));
        assertThat(LeyVeins.around(SEED + 1, node, FLAT)).isNotEqualTo(LeyVeins.around(SEED, node, FLAT));
    }

    @Test
    void veins_stayBuriedNearTheirNode()
    {
        for (long id = 0; id < 500; id++)
        {
            var node = node(id, (int) (id * 37), (int) (-id * 53), LeyNodeKind.values()[(int) (id % 4)]);
            for (var vein : LeyVeins.around(SEED, node, FLAT))
            {
                double distance = Math.hypot(vein.getX() - node.x(), vein.getZ() - node.z());
                assertThat(distance).isLessThanOrEqualTo(LeyVeins.RADIUS + LeyVeins.SPREAD);
                assertThat(vein.getY()).isBetween(GROUND - LeyVeins.DEEPEST - LeyVeins.SPREAD, GROUND - LeyVeins.SHALLOWEST + LeyVeins.SPREAD);
                assertThat(vein.getY()).isLessThan(GROUND);
            }
        }
    }

    @Test
    void eachCluster_countsItsDepthFromTheGroundAtItsHeart()
    {
        // A slope falling a block for each block east: every vein stays under the ground right above it
        IntBinaryOperator slope = (x, z) -> GROUND - x;
        for (long id = 0; id < 300; id++)
        {
            for (var vein : LeyVeins.around(SEED, node(id, 0, 0, LeyNodeKind.MAJOR_ANCHOR), slope))
                assertThat(vein.getY()).isLessThan(slope.applyAsInt(vein.getX(), vein.getZ()));
        }
    }

    @Test
    void everyVein_staysAsDeepUnderItsOwnColumn()
    {
        // Steep ground and a cliff right through the node: a block grown past a heart's column stays under its own
        IntBinaryOperator steep = (x, z) -> GROUND - 3 * x + (z > 0 ? -20 : 0);
        for (long id = 0; id < 300; id++)
        {
            for (var vein : LeyVeins.around(SEED, node(id, 0, 0, LeyNodeKind.values()[(int) (id % 4)]), steep))
                assertThat(vein.getY()).isLessThanOrEqualTo(steep.applyAsInt(vein.getX(), vein.getZ()) - LeyVeins.SHALLOWEST);
        }
    }

    @Test
    void eachNode_holdsEnoughStoneForAFewPearls()
    {
        for (long id = 0; id < 500; id++)
        {
            var kind = LeyNodeKind.values()[(int) (id % 4)];
            int blocks = LeyVeins.around(SEED, node(id, 0, 0, kind), FLAT).size();
            // Clusters may touch and share a block or two
            assertThat(blocks).isBetween(LeyVeins.clusters(kind) * LeyVeins.MIN_CLUSTER_SIZE - 2, LeyVeins.clusters(kind) * LeyVeins.MAX_CLUSTER_SIZE);
        }
    }

    @Test
    void veins_formAtMostOnePiecePerCluster()
    {
        for (long id = 0; id < 200; id++)
        {
            var kind = LeyNodeKind.values()[(int) (id % 4)];
            var veins = LeyVeins.around(SEED, node(id, 0, 0, kind), FLAT);
            assertThat(pieces(veins)).isBetween(1, LeyVeins.clusters(kind));
        }
    }

    private static int pieces(List<BlockPos> veins)
    {
        Set<BlockPos> left = new HashSet<>(veins);
        int pieces = 0;
        while (!left.isEmpty())
        {
            pieces++;
            var queue = new ArrayDeque<BlockPos>();
            var start = left.iterator().next();
            left.remove(start);
            queue.add(start);
            while (!queue.isEmpty())
            {
                var at = queue.poll();
                for (var direction : Direction.values())
                {
                    var next = at.relative(direction);
                    if (left.remove(next))
                        queue.add(next);
                }
            }
        }
        return pieces;
    }
}
