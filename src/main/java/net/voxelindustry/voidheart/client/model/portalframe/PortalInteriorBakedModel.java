package net.voxelindustry.voidheart.client.model.portalframe;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceRender;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * A portal's interior blocks draw nothing in the world while {@link PortalSurfaceRender} draws the whole opening as one surface. Under a shader pack,
 * which cannot run that surface's shader, they fall back to their textured model. Pictures such as research scenes, which build the model against an
 * empty world, always show it.
 */
public class PortalInteriorBakedModel extends WrapperBlockStateModel
{
    public PortalInteriorBakedModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter blockView, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        if (blockView == BlockAndTintGetter.EMPTY || !PortalSurfaceRender.drawsSurfaces())
            super.emitQuads(emitter, blockView, pos, state, random, cullTest);
    }
}
