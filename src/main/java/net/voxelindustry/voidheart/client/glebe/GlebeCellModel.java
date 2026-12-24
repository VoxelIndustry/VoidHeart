package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Tint;
import net.voxelindustry.voidheart.common.content.glebe.HedgeCrossBlock;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * A glebe cell, its leaves painted as its strain's feed has them ({@link GlebeSheets}): its own by its state, the undergrowth round it by the carpet beside
 * it, and a hedge cross's two halves by the two strains it came up between.
 */
public class GlebeCellModel extends WrapperBlockStateModel
{
    public GlebeCellModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        emitter.pushTransform(new Painter(level, pos, state));
        try
        {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
        }
        finally
        {
            emitter.popTransform();
        }
    }

    /** What a cell looks like hangs on what grows beside it too, so its faces are never kept. */
    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random)
    {
        return null;
    }

    private static final class Painter implements QuadTransform
    {
        private static final int UNKNOWN = -1;

        private final BlockAndTintGetter level;
        private final BlockPos           pos;
        private final BlockState         state;
        private int                      under = UNKNOWN;

        Painter(BlockAndTintGetter level, BlockPos pos, BlockState state)
        {
            this.level = level;
            this.pos = pos;
            this.state = state;
        }

        @Override
        public boolean transform(MutableQuadView quad)
        {
            int layer = quad.tintIndex();
            boolean hedge = state.hasProperty(HedgeCrossBlock.MOTHER);
            if (layer == Tint.FEED.index)
                GlebeSheets.paint(quad, state.getValue(hedge ? HedgeCrossBlock.MOTHER : GlebeCellBlock.FEED));
            else if (layer == Tint.YIELD.index && hedge)
                GlebeSheets.paint(quad, state.getValue(HedgeCrossBlock.FATHER));
            else if (layer == Tint.UNDER.index)
            {
                if (under == UNKNOWN)
                    under = GlebeTints.feedBeside(level, pos);
                GlebeSheets.paint(quad, under);
            }
            return true;
        }
    }
}
