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
    void aBurstWorksTheLayerBeforeItsSquareWidenedButNeverTheRunesOwnBlock()
    {
        var own = new BlockPos(0, 0, 0);
        var reached = TargetReach.blocks(BURST, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(own));
        int side = 1 + 2 * RuneBalance.TARGET_BURST_RADIUS;
        assertThat(reached).doesNotContain(own).hasSize(side * side).allMatch(pos -> pos.getY() == 1).first().isEqualTo(FRONT);
        assertThat(TargetReach.blocks(WARD, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of())).hasSize(side * side);
        assertThat(List.copyOf(reached)).isEqualTo(TargetReach.blocks(BURST, FRONT, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(own)));
    }

    @Test
    void aBurstReachesOnIntoTheNextLayerOnceTheNearerOnesAreEmpty()
    {
        // As a quarry digs: the two nearest layers are already open air
        var reached = TargetReach.blocks(BURST, FRONT, Direction.DOWN, pos -> pos.getY() <= -1, NO_WALLS, ANY, Set.of());
        assertThat(reached).isNotEmpty().allMatch(pos -> pos.getY() == -1).first().isEqualTo(new BlockPos(0, -1, 0));
        // Nothing past its length, and nothing past a layer that is wall all across
        assertThat(TargetReach.blocks(BURST, FRONT, Direction.DOWN, pos -> pos.getY() <= 1 - RuneBalance.TARGET_LINE_BLOCKS, NO_WALLS, ANY, Set.of()))
                .isEmpty();
        assertThat(TargetReach.blocks(BURST, FRONT, Direction.DOWN, pos -> pos.getY() <= -2, pos -> pos.getY() == 0, ANY, Set.of())).isEmpty();
    }

    @Test
    void aGreaterRuneReachesFromEveryFaceOfItsSquare()
    {
        var fronts = List.of(FRONT, FRONT.east(), FRONT.south(), FRONT.south().east());
        assertThat(TargetReach.blocks(TOUCH, fronts, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS))
                .containsExactlyElementsOf(fronts);
        assertThat(TargetReach.blocks(BEAM, fronts, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS))
                .hasSize(4 * RuneBalance.TARGET_BEAM_BLOCKS);
        int side = 2 + 2 * RuneBalance.TARGET_BURST_RADIUS;
        assertThat(TargetReach.blocks(BURST, fronts, Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS))
                .hasSize(side * side);
        // The nearest of the lanes' hits, wherever on the square it lies
        assertThat(TargetReach.blocks(BOLT, fronts, Direction.UP, pos -> pos.equals(FRONT.south().east().above(2)) || pos.getY() >= 6, NO_WALLS, ANY,
                Set.of(), RuneBalance.TARGET_LINE_BLOCKS)).containsExactly(FRONT.south().east().above(2));
    }

    @Test
    void aLongerReachRunsFurther()
    {
        int deep = Math.round(RuneBalance.TARGET_LINE_BLOCKS * RuneBalance.DEEP_RANGE);
        Predicate<BlockPos> far = pos -> pos.getY() == RuneBalance.TARGET_LINE_BLOCKS + 2;
        assertThat(TargetReach.blocks(BOLT, List.of(FRONT), Direction.UP, far, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS)).isEmpty();
        assertThat(TargetReach.blocks(BOLT, List.of(FRONT), Direction.UP, far, NO_WALLS, ANY, Set.of(), deep)).hasSize(1);
    }
    @Test
    void anAnsweringRuneSpreadsItsOwnFormFromWhatWasTouched()
    {
        var touched = new BlockPos(5, 1, 5);
        // A Touch takes only what was touched
        assertThat(TargetReach.from(TOUCH, List.of(touched, touched), Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS))
                .containsExactly(touched);
        // A Chain climbs the column above a block the rune upstream already emptied
        Predicate<BlockPos> column = pos -> pos.getX() == 5 && pos.getZ() == 5 && pos.getY() > 1 && pos.getY() <= 5;
        BiPredicate<BlockPos, BlockPos> sameColumn = (from, to) -> from.getX() == to.getX() && from.getZ() == to.getZ();
        assertThat(TargetReach.from(CHAIN, List.of(touched), Direction.UP, column, NO_WALLS, sameColumn, Set.of(), RuneBalance.TARGET_LINE_BLOCKS))
                .containsExactly(touched.above(), touched.above(2), touched.above(3), touched.above(4));
        // A Beam runs on from it the way the rune faces
        assertThat(TargetReach.from(BEAM, List.of(touched), Direction.EAST, pos -> true, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS))
                .hasSize(RuneBalance.TARGET_BEAM_BLOCKS).startsWith(touched).allMatch(pos -> pos.getY() == 1 && pos.getZ() == 5);
        assertThat(TargetReach.from(CHAIN, List.of(), Direction.UP, pos -> true, NO_WALLS, ANY, Set.of(), RuneBalance.TARGET_LINE_BLOCKS)).isEmpty();
    }
}
