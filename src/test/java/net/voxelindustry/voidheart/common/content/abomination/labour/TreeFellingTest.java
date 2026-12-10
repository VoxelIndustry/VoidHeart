package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TreeFellingTest
{
    /** A patch of world: soil at y 0 and below, logs and leaves where set. */
    private static final class Patch implements TreeFelling.Ground
    {
        final Set<BlockPos> logs         = new HashSet<>();
        final Set<BlockPos> leaves       = new HashSet<>();
        final Set<BlockPos> placedLeaves = new HashSet<>();
        final Set<BlockPos> stone        = new HashSet<>();

        Patch log(int x, int y, int z)
        {
            logs.add(new BlockPos(x, y, z));
            return this;
        }

        Patch trunk(int x, int z, int height)
        {
            for (int y = 1; y <= height; y++)
                log(x, y, z);
            return this;
        }

        /** A crown of leaves around and over the top log. */
        Patch crown(int x, int top, int z, boolean grown)
        {
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    for (int y = top - 1; y <= top + 1; y++)
                    {
                        var pos = new BlockPos(x + dx, y, z + dz);
                        if (!logs.contains(pos))
                            (grown ? leaves : placedLeaves).add(pos);
                    }
            return this;
        }

        @Override
        public boolean log(BlockPos pos)
        {
            return logs.contains(pos);
        }

        @Override
        public boolean grownLeaves(BlockPos pos)
        {
            return leaves.contains(pos);
        }

        @Override
        public boolean soil(BlockPos pos)
        {
            return pos.getY() <= 0 && !stone.contains(pos);
        }

        @Override
        public boolean rests(BlockPos pos)
        {
            var below = pos.below();
            return (below.getY() <= 0 || stone.contains(below)) && !logs.contains(below) && !leaves.contains(below) && !placedLeaves.contains(below);
        }
    }

    @Test
    void find_givenGrownOak_thenTakesEveryLogLowestFirstWithOneStump()
    {
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, true);

        var tree = TreeFelling.find(patch, new BlockPos(0, 1, 0));

        assertThat(tree).isNotNull();
        assertThat(tree.logs()).hasSize(5).first().isEqualTo(new BlockPos(0, 1, 0));
        assertThat(tree.stumps()).containsExactly(new BlockPos(0, 1, 0));
    }

    @Test
    void find_givenTwoByTwoTrunkWithBranches_thenTakesItWholeWithFourStumps()
    {
        var patch = new Patch().trunk(0, 0, 8).trunk(1, 0, 8).trunk(0, 1, 8).trunk(1, 1, 8)
                .log(2, 6, 0).log(3, 7, -1).log(-1, 7, 2)
                .crown(0, 8, 0, true);

        var tree = TreeFelling.find(patch, new BlockPos(1, 1, 1));

        assertThat(tree).isNotNull();
        assertThat(tree.size()).isEqualTo(35);
        assertThat(tree.stumps()).containsExactlyInAnyOrder(new BlockPos(0, 1, 0), new BlockPos(1, 1, 0), new BlockPos(0, 1, 1), new BlockPos(1, 1, 1));
    }

    @Test
    void find_givenPlacedLeavesOnly_thenLeavesItStanding()
    {
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, false);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenBareTrunk_thenLeavesItStanding()
    {
        var patch = new Patch().trunk(0, 0, 5);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenTreeTouchingLogWall_thenLeavesBothStanding()
    {
        // A wall of logs standing on the ground beside a grown tree, joined to it at a corner
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, true);
        for (int x = 1; x <= 6; x++)
            patch.trunk(x, 1, 3);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenNeighbouringTreeGrownInto_thenLeavesBothStanding()
    {
        var patch = new Patch().trunk(0, 0, 5).trunk(3, 0, 5).log(1, 5, 0).log(2, 5, 0).crown(0, 5, 0, true).crown(3, 5, 0, true);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenLogOnStone_thenNoTreeFoot()
    {
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, true);
        patch.stone.add(new BlockPos(0, 0, 0));

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenLogAboveFoot_thenNoTreeFoot()
    {
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, true);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 3, 0))).isNull();
    }

    @Test
    void find_givenTrunkTallerThanATree_thenLeavesItStanding()
    {
        var patch = new Patch().trunk(0, 0, AbominationBalance.TREE_MAX_HEIGHT + 1).crown(0, AbominationBalance.TREE_MAX_HEIGHT + 1, 0, true);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenBranchReachingPastSpread_thenLeavesItStanding()
    {
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, true);
        for (int x = 1; x <= AbominationBalance.TREE_MAX_SPREAD + 1; x++)
            patch.log(x, 5, 0);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void find_givenLogBelowFoot_thenLeavesItStanding()
    {
        // Something built down from the trunk into a pit
        var patch = new Patch().trunk(0, 0, 5).crown(0, 5, 0, true).log(1, 0, 0);

        assertThat(TreeFelling.find(patch, new BlockPos(0, 1, 0))).isNull();
    }

    @Test
    void chopTicks_givenLargerTree_thenTakesLonger()
    {
        assertThat(TreeFelling.chopTicks(30)).isGreaterThan(TreeFelling.chopTicks(5));
        assertThat(TreeFelling.chopTicks(0)).isEqualTo(AbominationBalance.CHOP_TICKS_BASE);
    }
}
