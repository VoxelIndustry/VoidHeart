package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationBlock;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** What draws the moving parts of a station, in blocks from the middle of its floor with its front to the south. */
abstract class StationRender<T extends StationTile, S extends StationRender.State> implements BlockEntityRenderer<T, S>
{
    /** Longer than anything on a line takes to settle after a beat. */
    static final float SETTLED = 1000;

    static class State extends BlockEntityRenderState
    {
        final Matrix4f station = new Matrix4f();
    }

    /** Where a station stands and the line it is on, null for one on none. */
    record Stand(@Nullable LineLook line, BlockPos foot, Direction front)
    {
        static Stand of(StationTile tile, Level level, float partialTicks)
        {
            var drum = tile.drum();
            return new Stand(drum == null ? null : LineLook.of(drum, level, partialTicks), tile.getBlockPos(), tile.getBlockState().getValue(StationBlock.FRONT));
        }

        LinePath.@Nullable Stop stop()
        {
            return line == null ? null : line.path().stopAtFoot(foot);
        }

        @Nullable Hung hung()
        {
            var stop = stop();
            var body = stop == null ? null : line.at(stop);
            if (body == null)
                return null;
            var before = line.before().apply(body);
            return new Hung(body, before, before.equals(body) ? SETTLED : line.since(), east());
        }

        /** Whether the chain goes through toward its east, as it does with no chain in it. */
        boolean east()
        {
            var stop = stop();
            return stop == null || line.path().way(stop.cell()) == StationGeometry.along(front);
        }

        void lay(State state, int light)
        {
            state.station.translation(0.5F, 0, 0.5F).rotateY(-Mth.HALF_PI * StationGeometry.turns(front));
            state.lightCoords = light;
        }
    }

    /** What hangs in a station, as it is and as it was a beat ago, how long ago that beat was, and whether the chain goes through toward the east. */
    record Hung(HungBody body, HungBody before, float since, boolean east)
    {
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public void extractRenderState(T tile, S state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        if (level == null)
            return;
        var stand = Stand.of(tile, level, partialTicks);
        stand.lay(state, LightCoordsUtil.getLightCoords(level, tile.getBlockPos().above(2)));
        extract(tile, stand, state, level, partialTicks);
    }

    abstract void extract(T tile, Stand stand, S state, Level level, float partialTicks);

    /** From a station's pixels, across or into it, to blocks from its middle. */
    static float px(float pixels)
    {
        return pixels / 16 - 1.5F;
    }
}
