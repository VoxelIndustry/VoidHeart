package net.voxelindustry.voidheart.common.content.shatterforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamWorldView;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ShatterForgeLayoutTest
{
    private static final BlockPos FORGE = new BlockPos(0, 64, 0);

    private FakeView view;
    private ForgeFrame frame;

    private void setUp(ForgeFrame frame)
    {
        this.frame = frame;
        view = new FakeView(frame);
        view.kinds.put(FORGE, BeamNodeKind.FORGE);
    }

    private void build(Direction d, int pairs, boolean withPillar)
    {
        for (var block : ShatterForgeLayout.expected(FORGE, d, pairs, frame))
        {
            if (block.part() != ShatterForgeLayout.Part.PILLAR || withPillar)
                view.kinds.put(block.pos(), block.kind());
        }
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void expected_givenBuiltLayout_thenResolverAcceptsIt(ForgeFrame frame)
    {
        setUp(frame);
        build(Direction.SOUTH, 3, true);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.totalPairs()).isEqualTo(3);
        assertThat(resolution.itemSources()).containsExactly(ShatterForgeLayout.endSlot(FORGE, Direction.SOUTH, 3, frame));
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void optionalCollectors_givenCollectorOnEachSpot_thenResolverRetunesWithIt(ForgeFrame frame)
    {
        setUp(frame);
        build(Direction.SOUTH, 3, true);

        for (var collectorPos : ShatterForgeLayout.optionalCollectors(FORGE, Direction.SOUTH, 3, frame))
        {
            view.kinds.put(collectorPos, BeamNodeKind.COLLECTOR);

            var resolution = BeamResolver.resolve(view, FORGE);

            assertThat(resolution.error()).isEmpty();
            assertThat(resolution.structureBlocks()).contains(collectorPos);
            view.kinds.remove(collectorPos);
        }
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void branch_givenBuiltOffAFocus_thenResolverTakesItsPairs(ForgeFrame frame)
    {
        for (var pairs : new int[]{0, 2})
        {
            setUp(frame);
            build(Direction.SOUTH, 1, false);
            // The test view turns every focus north, back toward the forge
            var focus = ShatterForgeLayout.endSlot(FORGE, Direction.SOUTH, 1, frame);
            view.kinds.put(focus, BeamNodeKind.FOCUS);
            for (var block : ShatterForgeLayout.branch(focus, Direction.EAST, pairs, frame))
                view.kinds.put(block.pos(), block.kind());

            var resolution = BeamResolver.resolve(view, FORGE);

            assertThat(resolution.error()).isEmpty();
            assertThat(resolution.totalPairs()).isEqualTo(1 + pairs);
            assertThat(resolution.itemSources()).containsExactly(ShatterForgeLayout.endSlot(focus, Direction.EAST, pairs, frame));
        }
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void pairs_givenBranchesOffAFocus_thenEachStandsBetweenItsColumnsNearestFirst(ForgeFrame frame)
    {
        setUp(frame);
        build(Direction.SOUTH, 1, false);
        var focus = ShatterForgeLayout.endSlot(FORGE, Direction.SOUTH, 1, frame);
        view.kinds.put(focus, BeamNodeKind.FOCUS);
        for (var block : ShatterForgeLayout.branch(focus, Direction.EAST, 2, frame))
            view.kinds.put(block.pos(), block.kind());
        // One item alone is all an old forge takes, so its other branch starts from a collector
        for (var block : ShatterForgeLayout.branch(focus, Direction.WEST, 1, frame))
        {
            if (block.part() == ShatterForgeLayout.Part.PILLAR)
                view.kinds.put(block.pos().above(), BeamNodeKind.COLLECTOR);
            else
                view.kinds.put(block.pos(), block.kind());
        }

        var resolution = BeamResolver.resolve(view, FORGE);
        assertThat(resolution.error()).isEmpty();
        var pairs = ShatterForgeLayout.pairs(FORGE, Direction.Axis.Z, resolution.tracks());

        var pitch = frame.pitch();
        assertThat(pairs).hasSize(resolution.totalPairs() + 1);
        assertThat(pairs.subList(0, 2)).containsExactly(new ShatterForgeLayout.Pair(FORGE, Direction.Axis.Z),
                new ShatterForgeLayout.Pair(FORGE.south(pitch), Direction.Axis.Z));
        assertThat(pairs.subList(2, 4)).containsExactlyInAnyOrder(new ShatterForgeLayout.Pair(focus.east(pitch), Direction.Axis.X),
                new ShatterForgeLayout.Pair(focus.west(pitch), Direction.Axis.X));
        assertThat(pairs.getLast()).isEqualTo(new ShatterForgeLayout.Pair(focus.east(pitch * 2), Direction.Axis.X));
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void inferDirection_givenNothingBuilt_thenFront(ForgeFrame frame)
    {
        setUp(frame);
        assertThat(ShatterForgeLayout.inferDirection(view, FORGE, Direction.Axis.Z, frame)).isEqualTo(Direction.NORTH);
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void inferDirection_givenPartialTrackBehind_thenBack(ForgeFrame frame)
    {
        setUp(frame);
        view.kinds.put(FORGE.below().south(), BeamNodeKind.CONDUIT);
        view.kinds.put(FORGE.below().south(2), BeamNodeKind.CONDUIT);

        assertThat(ShatterForgeLayout.inferDirection(view, FORGE, Direction.Axis.Z, frame)).isEqualTo(Direction.SOUTH);
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void completeSegments_givenTwoPairsOpen_thenTwoAndNotClosed(ForgeFrame frame)
    {
        setUp(frame);
        build(Direction.NORTH, 2, false);

        assertThat(ShatterForgeLayout.completeSegments(view, FORGE, Direction.NORTH, frame)).isEqualTo(2);
        assertThat(ShatterForgeLayout.isEmitter(view, ShatterForgeLayout.endSlot(FORGE, Direction.NORTH, 2, frame))).isFalse();
    }

    @ParameterizedTest
    @EnumSource(ForgeFrame.class)
    void isEmitter_givenCollectorAboveSlot_thenClosed(ForgeFrame frame)
    {
        setUp(frame);
        build(Direction.NORTH, 1, false);
        view.kinds.put(ShatterForgeLayout.endSlot(FORGE, Direction.NORTH, 1, frame).above(), BeamNodeKind.COLLECTOR);

        assertThat(ShatterForgeLayout.isEmitter(view, ShatterForgeLayout.endSlot(FORGE, Direction.NORTH, 1, frame))).isTrue();
    }

    private static class FakeView implements BeamWorldView
    {
        final ForgeFrame frame;
        final Map<BlockPos, BeamNodeKind> kinds = new HashMap<>();

        FakeView(ForgeFrame frame)
        {
            this.frame = frame;
        }

        @Override
        public ForgeFrame forgeFrame(BlockPos pos)
        {
            return frame;
        }

        @Override
        public BeamNodeKind kindAt(BlockPos pos)
        {
            return kinds.getOrDefault(pos, BeamNodeKind.OTHER);
        }

        @Override
        public EssenceType collectorAspect(BlockPos pos)
        {
            return null;
        }

        @Override
        public Direction focusFacing(BlockPos pos)
        {
            return Direction.NORTH;
        }

        @Override
        public Direction.Axis forgeAxis(BlockPos pos)
        {
            return Direction.Axis.Z;
        }
    }
}
