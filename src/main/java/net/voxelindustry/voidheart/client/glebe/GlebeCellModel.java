package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Tint;
import net.voxelindustry.voidheart.common.content.glebe.HedgeCrossBlock;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * A glebe cell, its leaves painted as its strain's feed has them ({@link GlebeSheets}): its own by its state, the undergrowth round it by the carpet beside
 * it, and a hedge cross's two halves by the two strains it came up between. Of the marks its model bears, one set for every temper, only those of its own
 * strain's are drawn ({@link ShownTempers}).
 */
public class GlebeCellModel extends WrapperBlockStateModel
{
    /** What is laid over a cell's leaves, gathered while they are drawn: a chunk is drawn on several threads at once, each with its own. */
    private static final ThreadLocal<MutableMesh> OVER = ThreadLocal.withInitial(() -> Renderer.get().mutableMesh());

    public GlebeCellModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        var over = OVER.get();
        over.clear();
        emitter.pushTransform(new Painter(level, pos, state, over));
        try
        {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
        }
        finally
        {
            emitter.popTransform();
        }
        if (over.size() > 0)
            over.outputTo(emitter);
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
        private final MutableMesh        over;
        private int                      under = UNKNOWN;
        private boolean                  told;
        private @Nullable Allele         temper;
        private @Nullable Tint           mark;

        Painter(BlockAndTintGetter level, BlockPos pos, BlockState state, MutableMesh over)
        {
            this.over = over;
            this.level = level;
            this.pos = pos;
            this.state = state;
        }

        @Override
        public boolean transform(MutableQuadView quad)
        {
            int layer = quad.tintIndex();
            if (layer > GlebeSheets.PAINTED)
                return marks(quad, layer);
            boolean hedge = state.hasProperty(HedgeCrossBlock.MOTHER);
            if (layer == Tint.FEED.index)
                GlebeSheets.paint(quad, state.getValue(hedge ? HedgeCrossBlock.MOTHER : GlebeCellBlock.FEED), over);
            else if (layer == Tint.YIELD.index && hedge)
                GlebeSheets.paint(quad, state.getValue(HedgeCrossBlock.FATHER), over);
            else if (layer == Tint.UNDER.index)
            {
                if (under == UNKNOWN)
                    under = GlebeTints.feedBeside(level, pos);
                GlebeSheets.paint(quad, under, over);
            }
            return true;
        }

        /** Leaves out the marks of every temper but the cell's own, which has its colours drawn on it, or an addon's laid over it. */
        private boolean marks(MutableQuadView quad, int layer)
        {
            if (!told)
            {
                told = true;
                temper = ShownTempers.at(level, pos);
                mark = temper == null ? null : Tint.of(temper);
            }
            if (mark == null || mark.index != layer)
                return false;
            quad.tintIndex(GlebeSheets.PAINTED);
            if (mark == Tint.BROUGHT)
                for (int i = 0; i < 4; i++)
                    quad.color(i, ARGB.multiply(quad.color(i), StrainSketch.temperColour(temper)));
            return true;
        }
    }
}
