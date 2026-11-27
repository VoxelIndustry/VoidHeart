package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLattices;
import net.voxelindustry.voidheart.common.content.atelier.TubeLattice;
import net.voxelindustry.voidheart.common.content.atelier.TubeLatticeBlock;
import net.voxelindustry.voidheart.common.content.atelier.TubeLatticeTile;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a whole tube door or gate from its master block: gunmetal tubes, brass collars and the brass boss, solid and lit by the world, so the
 * tubes hide what lies behind them and each other where they cross. Its blocks draw nothing themselves.
 * <p>
 * The Atelier Door is about two hundred boxes, a gate about fifty, rebuilt each frame from the time; a still lattice reuses one list of pieces.
 */
public class TubeLatticeRender implements BlockEntityRenderer<TubeLatticeTile, TubeLatticeRender.State>
{
    private static final Identifier TUBE_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/tube.png");
    private static final Identifier COLLAR_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/brass_0.png");
    private static final Identifier BOSS_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/brass_1.png");

    private static final int WHITE         = 0xFFFFFFFF;
    /** The boss a shade darker than the collars, so it reads as one heavy part. */
    private static final int BOSS_TINT     = 0xFFC8BEB0;
    private static final int VIEW_DISTANCE = 96;

    private static final Map<TubeLattice, List<TubeLattice.Piece>> STILL = new IdentityHashMap<>();

    public static class State extends BlockEntityRenderState
    {
        @Nullable List<TubeLattice.Piece> pieces;
        Direction facing = Direction.SOUTH;
    }

    public TubeLatticeRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(TubeLatticeTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var lattice = tile.lattice();
        state.facing = tile.getBlockState().getValue(TubeLatticeBlock.FACING);
        if (tile.getMotion() == TubeLatticeTile.Motion.STILL || tile.getLevel() == null)
            state.pieces = STILL.computeIfAbsent(lattice, still -> still.pieces(0));
        else
            state.pieces = lattice.pieces(tile.progress(tile.getLevel().getGameTime() - tile.getSince() + partialTicks));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.pieces == null || state.pieces.isEmpty())
            return;
        draw(state, poseStack, collector, TubeLattice.Part.TUBE, RenderTypes.entitySolid(TUBE_TEXTURE), WHITE);
        draw(state, poseStack, collector, TubeLattice.Part.COLLAR, RenderTypes.entitySolid(COLLAR_TEXTURE), WHITE);
        draw(state, poseStack, collector, TubeLattice.Part.BOSS, RenderTypes.entitySolid(BOSS_TEXTURE), BOSS_TINT);
    }

    private static void draw(State state, PoseStack poseStack, SubmitNodeCollector collector, TubeLattice.Part part, RenderType type, int color)
    {
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) ->
        {
            for (var piece : state.pieces)
            {
                if (piece.part() != part)
                    continue;
                var a = AtelierLattices.world(BlockPos.ZERO, state.facing, piece.x0(), piece.y0(), piece.z0());
                var b = AtelierLattices.world(BlockPos.ZERO, state.facing, piece.x1(), piece.y1(), piece.z1());
                AtelierGeometry.box(pose, buffer, (float) Math.min(a.x, b.x), (float) Math.min(a.y, b.y), (float) Math.min(a.z, b.z),
                        (float) Math.max(a.x, b.x), (float) Math.max(a.y, b.y), (float) Math.max(a.z, b.z), color, state.lightCoords);
            }
        });
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
