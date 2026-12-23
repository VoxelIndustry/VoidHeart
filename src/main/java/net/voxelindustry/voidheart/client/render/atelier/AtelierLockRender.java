package net.voxelindustry.voidheart.client.render.atelier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockBlock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The astrolabe on the lock's face: a brass plate, two banded rings turning slowly over it, and the socket in the middle, its Core's outline
 * drawn on it while it waits. A Core set in it glows violet for good, and the rings come round into line with it and stop. About sixty boxes.
 */
public class AtelierLockRender implements BlockEntityRenderer<AtelierLockTile, AtelierLockRender.State>
{
    private static final Identifier PLATE_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/astrolabe.png");
    private static final Identifier RING_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/brass_0.png");
    private static final Identifier SOCKET_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/socket.png");
    private static final Identifier CORE_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/block/atelier/core.png");

    private static final float PIXEL = 1 / 16F;
    private static final float PLATE_HALF = 7 * PIXEL, PLATE_DEPTH = PIXEL;
    private static final float[] RING_RADII = { 6 * PIXEL, 4.6F * PIXEL };
    private static final float[] RING_HALVES = { 0.5F * PIXEL, 0.45F * PIXEL };
    private static final float[] RING_FRONTS = { 2 * PIXEL, 2.6F * PIXEL };
    private static final int[] RING_LINKS = { 16, 12 };
    /** Every so many links a ring is banded thicker, which shows it turning. */
    private static final int[] RING_BANDS = { 4, 6 };
    private static final float BAND_GROWTH = 1.6F;
    /** Radians a tick each ring turns while it waits, the inner the other way. */
    private static final float[] RING_SPEEDS = { 0.01F, -0.016F };
    private static final float ALIGN_TICKS = 40;
    private static final float SOCKET_HALF = 3 * PIXEL, SOCKET_FRONT = 1.5F * PIXEL;
    private static final float CORE_HALF = 2 * PIXEL, CORE_FRONT = 3 * PIXEL;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int CORE_COLOR = 0xFFE0CCFF;

    public static class State extends BlockEntityRenderState
    {
        Direction facing = Direction.SOUTH;
        final float[] angles = new float[2];
        boolean core;
        int faceLight;
    }

    public AtelierLockRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(AtelierLockTile lock, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(lock, state, partialTicks, cameraPosition, breakProgress);
        state.facing = lock.getBlockState().getValue(AtelierLockBlock.FACING);
        var level = lock.getLevel();
        double now = level == null ? 0 : GameClock.exact(level.getGameTime(), partialTicks);
        state.core = lock.hasCore();
        float settle = state.core ? Mth.clamp((float) (now - lock.getCoreSince()) / ALIGN_TICKS, 0, 1) : 0;
        float eased = settle * settle * (3 - 2 * settle);
        double turnedFor = state.core ? lock.getCoreSince() : now;
        for (int ring = 0; ring < 2; ring++)
            state.angles[ring] = (float) (turnedFor * RING_SPEEDS[ring] % Mth.TWO_PI) * (1 - eased);
        // The block is solid, so it is lit by the air its face looks into
        state.faceLight = level == null ? state.lightCoords : LightCoordsUtil.getLightCoords(level, lock.getBlockPos().relative(state.facing));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        poseStack.translate(0, 0, 0.5);
        int light = state.faceLight;

        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(PLATE_TEXTURE),
                (pose, buffer) -> AtelierGeometry.box(pose, buffer, -PLATE_HALF, -PLATE_HALF, 0, PLATE_HALF, PLATE_HALF, PLATE_DEPTH, WHITE, light, true));
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(RING_TEXTURE), (pose, buffer) ->
        {
            for (int ring = 0; ring < 2; ring++)
            {
                int links = RING_LINKS[ring];
                for (int link = 0; link < links; link++)
                {
                    float from = state.angles[ring] + link * Mth.TWO_PI / links;
                    float half = RING_HALVES[ring] * (link % RING_BANDS[ring] == 0 ? BAND_GROWTH : 1);
                    AtelierGeometry.link(pose, buffer, from, from + Mth.TWO_PI / links, RING_RADII[ring], half, SOCKET_FRONT, RING_FRONTS[ring], WHITE, light);
                }
            }
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(SOCKET_TEXTURE),
                (pose, buffer) -> AtelierGeometry.box(pose, buffer, -SOCKET_HALF, -SOCKET_HALF, PLATE_DEPTH, SOCKET_HALF, SOCKET_HALF, SOCKET_FRONT, WHITE, light, true));
        if (state.core)
        {
            RenderType glow = RenderTypes.eyes(CORE_TEXTURE);
            collector.submitCustomGeometry(poseStack, glow, (pose, buffer) ->
                    AtelierGeometry.box(pose, buffer, -CORE_HALF, -CORE_HALF, SOCKET_FRONT, CORE_HALF, CORE_HALF, CORE_FRONT, CORE_COLOR, LightCoordsUtil.FULL_BRIGHT, true));
        }
        poseStack.popPose();
    }
}
