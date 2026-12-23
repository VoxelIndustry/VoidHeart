package net.voxelindustry.voidheart.client.render.voidtemple;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.voidtemple.MonolithGaze;
import net.voxelindustry.voidheart.common.content.voidtemple.WatchingMonolithBlock;
import net.voxelindustry.voidheart.common.content.voidtemple.WatchingMonolithTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The monolith's eye: a glowing iris laid in the hollow of its face, its slit turned toward the local player while the eye can see them, and dimmed and
 * drifting back to the middle once it can't. One quad a monolith, drawn as {@code eyes} so it glows in the dark temple, a hair in front of the face so the
 * two never fight. The client works out its own sight with the server's check, so nothing is synced.
 */
public class WatchingMonolithRender implements BlockEntityRenderer<WatchingMonolithTile, WatchingMonolithRender.State>
{
    private static final RenderType TYPE = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/block/watching_monolith_iris.png"));

    /** Half the quad's side, so the iris ring, three quarters of its texture across, is about five pixels of the face wide. */
    private static final float HALF_SIZE = 3.4F / 16;
    /** How far the quad stands out from the face. */
    private static final float FACE_OFFSET = 0.004F;
    /** How far the pupil turns at most, across and up the face. */
    private static final float MOST_ACROSS = 2F / 16;
    private static final float MOST_UP = 0.6F / 16;
    /** How much of the gap to the player's direction the eye closes each tick, and how fast it opens and dims. */
    private static final float TURN_RATE = 0.25F;
    private static final float OPEN_RATE = 0.2F;
    /** How bright the iris glows shut, while it sees no one, and open. */
    private static final float SHUT_GLOW = 0.3F;
    private static final float OPEN_GLOW = 1F;

    public static class State extends BlockEntityRenderState
    {
        public Direction facing = Direction.NORTH;
        public float across, up, open;
    }

    public WatchingMonolithRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WatchingMonolithTile tile, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var blockState = tile.getBlockState();
        state.facing = blockState.hasProperty(WatchingMonolithBlock.FACING) ? blockState.getValue(WatchingMonolithBlock.FACING) : Direction.NORTH;

        var level = tile.getLevel();
        var player = Minecraft.getInstance().player;
        double time = GameClock.exact(level.getGameTime(), partialTicks);
        double elapsed = Double.isNaN(tile.easedAt) ? 0 : Mth.clamp(time - tile.easedAt, 0, 20);
        tile.easedAt = time;

        float wantAcross = 0, wantUp = 0, wantOpen = 0;
        if (player != null && !player.isSpectator())
        {
            var target = player.getEyePosition(partialTicks);
            var pos = tile.getBlockPos();
            var eye = WatchingMonolithTile.eye(pos, state.facing);
            if (eye.distanceToSqr(target) <= MonolithGaze.RANGE * MonolithGaze.RANGE && WatchingMonolithTile.sees(level, pos, state.facing, target))
            {
                var toward = target.subtract(eye);
                var across = across(state.facing);
                double distance = Math.max(toward.length(), 1e-3);
                wantAcross = (float) Mth.clamp((toward.x * across.getStepX() + toward.z * across.getStepZ()) / distance * 2, -1, 1);
                wantUp = (float) Mth.clamp(toward.y / distance * 2, -1, 1);
                wantOpen = 1;
            }
        }
        float turn = (float) (1 - Math.pow(1 - TURN_RATE, elapsed));
        float opening = (float) (1 - Math.pow(1 - OPEN_RATE, elapsed));
        tile.lookAcross += (wantAcross - tile.lookAcross) * turn;
        tile.lookUp += (wantUp - tile.lookUp) * turn;
        tile.open += (wantOpen - tile.open) * opening;

        state.across = tile.lookAcross;
        state.up = tile.lookUp;
        state.open = tile.open;
    }

    /** The way across the face to the right of someone standing in front of it. */
    private static Direction across(Direction facing)
    {
        return facing.getCounterClockWise();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var facing = state.facing;
        var right = across(facing);
        float glow = Mth.lerp(state.open, SHUT_GLOW, OPEN_GLOW);
        int color = ARGB.colorFromFloat(1, glow, glow, glow);

        float centerX = 0.5F + facing.getStepX() * (0.5F + FACE_OFFSET) + right.getStepX() * state.across * MOST_ACROSS;
        float centerY = 0.5F + state.up * MOST_UP;
        float centerZ = 0.5F + facing.getStepZ() * (0.5F + FACE_OFFSET) + right.getStepZ() * state.across * MOST_ACROSS;
        float rx = right.getStepX() * HALF_SIZE;
        float rz = right.getStepZ() * HALF_SIZE;
        float nx = facing.getStepX();
        float nz = facing.getStepZ();

        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            // Counter-clockwise seen from in front: bottom left, bottom right, top right, top left
            vertex(pose, buffer, color, centerX - rx, centerY - HALF_SIZE, centerZ - rz, 0, 1, nx, nz);
            vertex(pose, buffer, color, centerX + rx, centerY - HALF_SIZE, centerZ + rz, 1, 1, nx, nz);
            vertex(pose, buffer, color, centerX + rx, centerY + HALF_SIZE, centerZ + rz, 1, 0, nx, nz);
            vertex(pose, buffer, color, centerX - rx, centerY + HALF_SIZE, centerZ - rz, 0, 0, nx, nz);
        });
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int color, float x, float y, float z, float u, float v, float nx, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, nx, 0, nz);
    }
}
