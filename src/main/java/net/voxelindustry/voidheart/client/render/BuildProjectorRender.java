package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.energy.LeapingArc;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.recollection.BuildProjectorBlock;
import net.voxelindustry.voidheart.common.content.recollection.BuildProjectorTile;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A projector: its Boundless Memoriam turning over the plinth, a faint thread of light from it to the building, and the building's missing blocks as a
 * pale memory of themselves standing where they go.
 * <p>
 * The ghost is each missing block's own model, washed violet-white and see-through, in {@link RenderTypes#translucentMovingBlock}, as the forge's preview
 * draws it. Only the faces that show are kept: none against another ghost block that hides them, nor against a solid block of the world, which would lie
 * in the same plane and fight it. A spot another block has taken is drawn as a thin red-orange outline instead, blended so it keeps its hue by day. The
 * faces kept are worked out again only when the projector looks again at what is missing, every {@value BuildProjectorTile#LOOK_TICKS} ticks; a hollow
 * house the full {@value net.voxelindustry.voidheart.common.content.recollection.BuildRecording#MAX_SIDE} blocks a side is about six thousand quads.
 */
public class BuildProjectorRender implements BlockEntityRenderer<BuildProjectorTile, BuildProjectorRender.State>
{
    private static final int   GHOST_RGB       = 0xE9E0FF;
    private static final float GHOST_ALPHA     = 0.35F;
    /** How far the shimmer lifts and dims a block's alpha, and how fast it runs. */
    private static final float SHIMMER         = 0.12F;
    private static final float SHIMMER_SPEED   = 0.06F;
    private static final float FADE_IN_TICKS   = 10;
    private static final int   CONFLICT_RGB    = 0xFF6A3D;
    private static final int   CONFLICT_ALPHA  = 200;
    private static final float CONFLICT_WIDTH  = 0.025F;
    private static final float CONFLICT_GROW   = 0.004F;
    private static final int   THREAD_RGB      = 0xD9C8FF;
    private static final int   THREAD_ALPHA    = 60;
    private static final float THREAD_WIDTH    = 0.02F;
    /** The memoriam over its plinth: how high it floats, how large it is, and how many degrees a tick it turns. */
    private static final float CRYSTAL_HEIGHT  = 0.78F;
    private static final float CRYSTAL_SCALE   = 0.55F;
    private static final float CRYSTAL_TURN    = 1.5F;

    private final ItemModelResolver itemModelResolver;
    private final Map<BuildProjectorTile, Faces> faces = new WeakHashMap<>();

    /** The faces of the missing blocks that show, worked out once for each look at what is missing. */
    private record Faces(List<BuildProjectorTile.Cell> lookedAt, List<Ghost> ghosts)
    {
    }

    private record Ghost(BlockPos offset, List<BakedQuad> quads, float phase)
    {
    }

    public static class State extends BlockEntityRenderState
    {
        public final ItemStackRenderState crystal = new ItemStackRenderState();
        public float              turn;
        public float              time;
        public float              fade;
        public List<Ghost>        ghosts    = List.of();
        public List<BlockPos>     conflicts = List.of();
        public @Nullable Vector3f threadTo;
    }

    public BuildProjectorRender(BlockEntityRendererProvider.Context context)
    {
        itemModelResolver = context.itemModelResolver();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(BuildProjectorTile projector, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(projector, state, partialTicks, cameraPosition, breakProgress);
        var level = projector.getLevel();
        long gameTime = level == null ? 0 : level.getGameTime();
        float time = GameClock.looping(gameTime, partialTicks);
        state.time = time;
        state.turn = time * CRYSTAL_TURN;
        itemModelResolver.updateForTopItem(state.crystal, new ItemStack(BoundlessContent.BOUNDLESS_MEMORIAM), ItemDisplayContext.FIXED, level, null,
                (int) projector.getBlockPos().asLong());

        var recording = projector.recording();
        state.fade = projector.shownAt() == Long.MIN_VALUE ? 0 : Math.clamp((gameTime - projector.shownAt() + partialTicks) / FADE_IN_TICKS, 0, 1);
        if (recording == null || level == null)
        {
            state.ghosts = List.of();
            state.conflicts = List.of();
            state.threadTo = null;
            return;
        }

        var origin = projector.getBlockPos();
        var known = faces.get(projector);
        if (known == null || known.lookedAt() != projector.missing())
        {
            known = new Faces(projector.missing(), ghosts(level, origin, projector.missing()));
            faces.put(projector, known);
        }
        state.ghosts = known.ghosts();
        var conflicts = new ArrayList<BlockPos>();
        for (var conflict : projector.conflicts())
            conflicts.add(conflict.subtract(origin));
        state.conflicts = conflicts;

        // The thread runs to the middle of the building's near row, right in front of the plinth or its Officiant, while anything is left to build
        var facing = projector.getBlockState().getValue(BuildProjectorBlock.FACING);
        float floor = projector.floorOrigin(level).getY() - origin.getY();
        state.threadTo = projector.missing().isEmpty() ? null : new Vector3f(facing.getStepX() + 0.5F, floor + 0.5F, facing.getStepZ() + 0.5F);
    }

    /** The faces of each missing block that show: none against another missing block that hides it, nor against a solid block of the world. */
    private static List<Ghost> ghosts(net.minecraft.world.level.Level level, BlockPos origin, List<BuildProjectorTile.Cell> missing)
    {
        var at = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var cell : missing)
            at.put(cell.pos(), cell.state());
        var ghosts = new ArrayList<Ghost>();
        for (var cell : missing)
        {
            var shown = new ArrayList<BakedQuad>();
            for (var quad : ForgePreviewRender.quadsOf(cell.state()))
            {
                var direction = quad.direction();
                var beside = cell.pos().relative(direction);
                var ghost = at.get(beside);
                if (ghost != null ? ghost.canOcclude() && cell.state().canOcclude() : level.getBlockState(beside).canOcclude())
                    continue;
                shown.add(quad);
            }
            if (!shown.isEmpty())
                ghosts.add(new Ghost(cell.pos().subtract(origin), shown, (cell.pos().hashCode() & 0xFF) / 255F * (float) Math.PI * 2));
        }
        return List.copyOf(ghosts);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, CRYSTAL_HEIGHT, 0.5F);
        poseStack.rotate(Axis.YP.rotationDegrees(state.turn));
        poseStack.scale(CRYSTAL_SCALE, CRYSTAL_SCALE, CRYSTAL_SCALE);
        state.crystal.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();

        if (state.fade <= 0)
            return;
        var ghosts = state.ghosts;
        if (!ghosts.isEmpty())
        {
            var instance = new QuadInstance();
            instance.setLightCoords(state.lightCoords);
            instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            float fade = state.fade;
            float time = state.time;
            collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
            {
                var moved = pose.copy();
                for (var ghost : ghosts)
                {
                    float shimmer = 1 + SHIMMER * (float) Math.sin(time * SHIMMER_SPEED + ghost.phase());
                    instance.setColor(ARGB.color(Math.round(255 * GHOST_ALPHA * fade * shimmer), GHOST_RGB));
                    var offset = ghost.offset();
                    moved.set(pose);
                    moved.translate(offset.getX(), offset.getY(), offset.getZ());
                    for (var quad : ghost.quads())
                        buffer.putBakedQuad(moved, quad, instance);
                }
            });
        }

        var conflicts = state.conflicts;
        if (!conflicts.isEmpty())
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                int color = ARGB.color(Math.round(CONFLICT_ALPHA * state.fade), CONFLICT_RGB);
                for (var conflict : conflicts)
                    outline(pose, buffer, conflict, color);
            });

        var threadTo = state.threadTo;
        if (threadTo != null)
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                var from = new Vector3f(0.5F, CRYSTAL_HEIGHT, 0.5F);
                var axis = new Vector3f(threadTo).sub(from).normalize();
                var side = new Vector3f(axis).cross(0, 1, 0);
                if (side.lengthSquared() < 1E-4F)
                    side.set(1, 0, 0);
                side.normalize();
                var up = new Vector3f(side).cross(axis).normalize();
                LeapingArc.ribbon(pose, buffer, from, threadTo, side, up, THREAD_WIDTH, ARGB.color(Math.round(THREAD_ALPHA * state.fade), THREAD_RGB));
            });
    }

    /** The twelve edges of a block's box, a hair larger than it so they never lie in its faces. */
    private static void outline(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, BlockPos at, int color)
    {
        float lo = -CONFLICT_GROW, hi = 1 + CONFLICT_GROW;
        float x = at.getX(), y = at.getY(), z = at.getZ();
        var xAxis = new Vector3f(1, 0, 0);
        var yAxis = new Vector3f(0, 1, 0);
        var zAxis = new Vector3f(0, 0, 1);
        for (float a : new float[] { lo, hi })
            for (float b : new float[] { lo, hi })
            {
                LeapingArc.ribbon(pose, buffer, new Vector3f(x + lo, y + a, z + b), new Vector3f(x + hi, y + a, z + b), yAxis, zAxis, CONFLICT_WIDTH, color);
                LeapingArc.ribbon(pose, buffer, new Vector3f(x + a, y + lo, z + b), new Vector3f(x + a, y + hi, z + b), xAxis, zAxis, CONFLICT_WIDTH, color);
                LeapingArc.ribbon(pose, buffer, new Vector3f(x + a, y + b, z + lo), new Vector3f(x + a, y + b, z + hi), xAxis, yAxis, CONFLICT_WIDTH, color);
            }
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        // The building stands well past the plinth's own block
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return 128;
    }
}
