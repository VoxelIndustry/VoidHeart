package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class TargetReachTest
{
    private static final BlockPos                        FRONT    = new BlockPos(0, 1, 0);
    private static final BiPredicate<BlockPos, BlockPos> ANY      = (from, to) -> true;
    private static final Predicate<BlockPos>             NO_WALLS = pos -> false;

    @Test
    void aTouchReachesOnlyTheBlockInFront()
    {
        assertThat(TargetReach.blocks(TOUCH, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of())).containsExactly(FRONT);
        assertThat(TargetReach.blocks(TOUCH, FRONT, Direction.UP, pos -> false, NO_WALLS, ANY, Set.of())).isEmpty();
    }

    @Test
    void aBoltTakesTheFirstBlockOutAndABeamSeveral()
    {
        var wall = new BlockPos(0, 4, 0);
        assertThat(TargetReach.blocks(BOLT, FRONT, Direction.UP, pos -> pos.getY() >= 4, NO_WALLS, ANY, Set.of())).containsExactly(wall);
        var beam = TargetReach.blocks(BEAM, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of());
        assertThat(beam).hasSize(RuneBalance.TARGET_BEAM_BLOCKS).startsWith(FRONT).allMatch(pos -> pos.getX() == 0 && pos.getZ() == 0);
        assertThat(TargetReach.blocks(BOLT, FRONT, Direction.UP, pos -> pos.getY() > RuneBalance.TARGET_LINE_BLOCKS + 1, NO_WALLS, ANY, Set.of())).isEmpty();
    }

    @Test
    void aBoltOrBeamStopsAtAWallItCannotActOn()
    {
        Predicate<BlockPos> wallAtThree = pos -> pos.getY() == 3;
        assertThat(TargetReach.blocks(BOLT, FRONT, Direction.UP, pos -> pos.getY() == 5, wallAtThree, ANY, Set.of())).isEmpty();
        assertThat(TargetReach.blocks(BEAM, FRONT, Direction.UP, pos -> pos.getY() != 3, wallAtThree, ANY, Set.of())).containsExactly(FRONT, FRONT.above());
    }

    @Test
    void aChainFollowsLikeBlocksOnlyAndStopsAtItsLength()
    {
        // A vein running east from the front, beside blocks of another kind
        BiPredicate<BlockPos, BlockPos> vein = (from, to) -> to.getY() == 1 && to.getZ() == 0;
        var reached = TargetReach.blocks(CHAIN, FRONT, Direction.UP, pos -> true, NO_WALLS, vein, Set.of());
        assertThat(reached).allMatch(pos -> pos.getY() == 1 && pos.getZ() == 0).hasSize(RuneBalance.TARGET_CHAIN_BLOCKS).first().isEqualTo(FRONT);
    }

    @Test
    void aBurstTakesWhatIsAroundButNeverTheRunesOwnBlock()
    {
        var own = new BlockPos(0, 0, 0);
        var reached = TargetReach.blocks(BURST, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(own));
        assertThat(reached).doesNotContain(own).hasSize(18).first().isEqualTo(FRONT);
        assertThat(reached).noneMatch(pos -> Math.abs(pos.getX()) + Math.abs(pos.getY() - 1) + Math.abs(pos.getZ()) == 3);
        assertThat(TargetReach.blocks(WARD, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of())).hasSize(19);
        assertThat(List.copyOf(reached)).isEqualTo(TargetReach.blocks(BURST, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(own)));
    }
}
