package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.trawler.HaulTear;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlPayloads;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A hauled bubble tearing apart, as those inside see it. A block coming loose shows a dark seam over its open faces for its last
 * {@link TrawlBalance#SEAM_TICKS}; gone from the world, it shrinks from its own texture in whole pixels into a one-pixel thread, which lifts straight up
 * and is gone after {@link TrawlBalance#THREAD_TICKS}.
 * <p>
 * Render types. Seams are decals in vanilla's {@link RenderTypes#crumbling} type, as cracks are drawn: multiplied over the block, pushed toward the
 * camera by its depth bias, writing no depth, so only their dark pixels show and nothing fights the block's face. Threads are boxes in
 * {@link RenderTypes#entityCutout} on the block atlas, opaque and writing depth, each face wound counter-clockwise seen from outside and textured by
 * the block's own pixels, never stretched; a thread starts a pixel inside its block's faces, so it never shares a plane with a block still there.
 * <p>
 * Per frame: only blocks within {@value #RANGE} blocks of the camera are kept, at most {@value #MAX_LOOSE}, the nearest kept first, each a box of six
 * faces or a seam on the faces open to the air as it is drawn, since a block inside rock is bared as its neighbours go. Nothing is cached beyond the
 * list.
 */
public final class HaulTearRender
{
    private static final Identifier SEAM_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/haul_seam.png");
    private static final RenderType SEAM_TYPE = RenderTypes.crumbling(SEAM_TEXTURE);
    private static final RenderType THREAD_TYPE = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);

    /** Only blocks this near the camera are drawn coming apart, and no more than this many at once; the rest just go. */
    private static final int RANGE = 40;
    private static final int MAX_LOOSE = 3000;
    /** The seam's frames, stacked in its texture, opening as the block's end nears. */
    private static final int SEAM_FRAMES = 4;

    // A block shrinks in steps of two pixels a side, from a pixel inside its faces, down to a thread one pixel across standing on its floor
    private static final int SHRINK_START = 14;
    private static final int SHRINK_STEP_TICKS = 2;
    private static final int SHRINK_HEIGHT_LOSS = 1;
    /** The thread's length once it stands alone, and how fast it lifts, in pixels a tick. */
    private static final int THREAD_LENGTH = 8;
    private static final int THREAD_RISE = 2;

    private record Loose(BlockPos pos, BlockState state, long removal, TextureAtlasSprite sprite, int tint)
    {
    }

    private static final List<Loose> LOOSE = new ArrayList<>();

    private HaulTearRender()
    {
    }

    /**
     * Cells of the bubble starting to go: their blocks near the camera are kept to be drawn seaming, then winding away, the farthest dropped past
     * {@value #MAX_LOOSE}.
     */
    public static void receive(TrawlPayloads.Loosen payload)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null)
            return;
        var camera = minecraft.gameRenderer.mainCamera().position();
        long now = level.getGameTime();
        var models = minecraft.getModelManager().getBlockStateModelSet();
        var origin = payload.origin();
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < payload.cells().size(); i++)
        {
            int packed = payload.cells().get(i);
            int cx = packed & 0xFF, cy = packed >> 8 & 0xFF, cz = packed >> 16 & 0xFF;
            int delay = payload.delays().get(i);
            for (int x = cx * HaulTear.CELL; x < (cx + 1) * HaulTear.CELL; x++)
            {
                for (int y = cy * HaulTear.CELL; y < (cy + 1) * HaulTear.CELL; y++)
                {
                    for (int z = cz * HaulTear.CELL; z < (cz + 1) * HaulTear.CELL; z++)
                    {
                        pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                        if (camera.distanceToSqr(Vec3.atCenterOf(pos)) > RANGE * RANGE)
                            continue;
                        var state = level.getBlockState(pos);
                        if (state.isAir())
                            continue;
                        var tintSource = minecraft.getBlockColors().getTintSource(state, 0);
                        int tint = tintSource == null ? 0xFFFFFFFF : ARGB.opaque(tintSource.colorAsTerrainParticle(state, level, pos));
                        LOOSE.add(new Loose(pos.immutable(), state, now + delay + HaulTear.jitter(x, y, z, payload.jitter()),
                                models.getParticleMaterial(state).sprite(), tint));
                    }
                }
            }
        }
        if (LOOSE.size() > MAX_LOOSE)
        {
            LOOSE.sort(java.util.Comparator.comparingDouble(loose -> camera.distanceToSqr(Vec3.atCenterOf(loose.pos()))));
            LOOSE.subList(MAX_LOOSE, LOOSE.size()).clear();
        }
    }

    /** Forgets every loose block, on leaving the world. */
    public static void clear()
    {
        LOOSE.clear();
    }

    private static int openFaces(ClientLevel level, BlockPos pos)
    {
        int open = 0;
        for (var direction : Direction.values())
        {
            var next = level.getBlockState(pos.relative(direction));
            if (next.isAir() || !next.canOcclude())
                open |= 1 << direction.ordinal();
        }
        return open;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (LOOSE.isEmpty())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null)
        {
            LOOSE.clear();
            return;
        }
        var levelState = context.levelState();
        long now = levelState.gameTime;
        float partial = levelState.worldPartialTicks;
        LOOSE.removeIf(loose -> now >= loose.removal() + TrawlBalance.THREAD_TICKS);
        if (LOOSE.isEmpty())
            return;

        var camera = levelState.cameraRenderState.pos;
        var seaming = new ArrayList<Loose>();
        var winding = new ArrayList<Loose>();
        for (var loose : LOOSE)
        {
            if (now >= loose.removal())
                winding.add(loose);
            else if (now >= loose.removal() - TrawlBalance.SEAM_TICKS)
                seaming.add(loose);
        }
        var collector = context.submitNodeCollector();
        var poseStack = context.poseStack();
        if (!seaming.isEmpty())
            collector.submitCustomGeometry(poseStack, SEAM_TYPE, (pose, buffer) ->
            {
                for (var loose : seaming)
                    seam(pose, buffer, level, loose, now, partial, camera);
            });
        if (!winding.isEmpty())
            collector.submitCustomGeometry(poseStack, THREAD_TYPE, (pose, buffer) ->
            {
                for (var loose : winding)
                    thread(pose, buffer, level, loose, now, partial, camera);
            });
    }

    /** The seam over each face of the block open to the air, its frame opening as the block's end nears. */
    private static void seam(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Loose loose, long now, float partial, Vec3 camera)
    {
        float progress = 1 - (loose.removal() - now - partial) / TrawlBalance.SEAM_TICKS;
        int frame = Math.clamp((int) (progress * SEAM_FRAMES), 0, SEAM_FRAMES - 1);
        float v0 = frame / (float) SEAM_FRAMES;
        float v1 = (frame + 1) / (float) SEAM_FRAMES;
        int open = openFaces(level, loose.pos());
        float x = (float) (loose.pos().getX() - camera.x);
        float y = (float) (loose.pos().getY() - camera.y);
        float z = (float) (loose.pos().getZ() - camera.z);
        int light = LightCoordsUtil.FULL_BRIGHT;
        for (var direction : Direction.values())
        {
            if ((open & 1 << direction.ordinal()) != 0)
                face(pose, buffer, x, y, z, 0, 0, 0, 16, 16, 16, direction, 0, v0, 1, v1, 0xFFFFFFFF, light);
        }
    }

    /**
     * The block winding away: narrowing two pixels a side every {@value #SHRINK_STEP_TICKS} ticks and settling a pixel as it does, from a pixel inside its
     * faces to one pixel across, then that thread lifting straight up as it shortens to nothing.
     */
    private static void thread(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Loose loose, long now, float partial, Vec3 camera)
    {
        int age = (int) (now - loose.removal() + partial);
        int steps = age / SHRINK_STEP_TICKS;
        int width = SHRINK_START - 2 * steps;
        int px0, px1, py0, py1;
        if (width >= 2)
        {
            int inset = (16 - width) / 2;
            px0 = inset;
            px1 = 16 - inset;
            py0 = 1;
            py1 = 1 + SHRINK_START - SHRINK_HEIGHT_LOSS * steps;
        }
        else
        {
            int lifted = age - (SHRINK_START / 2) * SHRINK_STEP_TICKS;
            int length = THREAD_LENGTH - lifted / 2;
            if (length <= 0)
                return;
            px0 = 7;
            px1 = 8;
            py0 = 1 + lifted * THREAD_RISE;
            py1 = py0 + length;
        }
        float x = (float) (loose.pos().getX() - camera.x);
        float y = (float) (loose.pos().getY() - camera.y);
        float z = (float) (loose.pos().getZ() - camera.z);
        int light = LightCoordsUtil.getLightCoords(level, loose.pos());
        var sprite = loose.sprite();
        for (var direction : Direction.values())
        {
            // Each face takes the block's pixels where it lies on the block, kept on the texture when the thread has lifted past the block's top
            float[] uv = faceUv(direction, px0, py0, px0, px1, py1, px1);
            face(pose, buffer, x, y, z, px0, py0, px0, px1, py1, px1, direction,
                    sprite.getU(uv[0]), sprite.getV(uv[1]), sprite.getU(uv[2]), sprite.getV(uv[3]), loose.tint(), light);
        }
    }

    /** Where a box's face falls on its block's texture, as fractions of it, a face running past the block's top taking its lowest pixels. */
    private static float[] faceUv(Direction direction, int x0, int y0, int z0, int x1, int y1, int z1)
    {
        int height = Math.min(16, y1 - y0);
        int top = Math.max(height, Math.min(16, y1));
        float vTop = (16 - top) / 16F;
        float vBottom = vTop + height / 16F;
        return switch (direction.getAxis())
        {
            case Y -> new float[] { x0 / 16F, z0 / 16F, x1 / 16F, z1 / 16F };
            case X -> new float[] { z0 / 16F, vTop, z1 / 16F, vBottom };
            case Z -> new float[] { x0 / 16F, vTop, x1 / 16F, vBottom };
        };
    }

    /**
     * One face of a box given in pixels within the block at x, y, z, wound counter-clockwise seen from outside, with its texture from (u0, v0) at its
     * top left as seen from outside to (u1, v1).
     */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int px0, int py0, int pz0, int px1, int py1, int pz1,
                             Direction direction, float u0, float v0, float u1, float v1, int color, int light)
    {
        float x0 = x + px0 / 16F, y0 = y + py0 / 16F, z0 = z + pz0 / 16F;
        float x1 = x + px1 / 16F, y1 = y + py1 / 16F, z1 = z + pz1 / 16F;
        Vector3f a, b, c, d;
        switch (direction)
        {
            case DOWN ->
            {
                a = new Vector3f(x0, y0, z0); b = new Vector3f(x1, y0, z0); c = new Vector3f(x1, y0, z1); d = new Vector3f(x0, y0, z1);
            }
            case UP ->
            {
                a = new Vector3f(x0, y1, z0); b = new Vector3f(x1, y1, z0); c = new Vector3f(x1, y1, z1); d = new Vector3f(x0, y1, z1);
            }
            case NORTH ->
            {
                a = new Vector3f(x1, y1, z0); b = new Vector3f(x0, y1, z0); c = new Vector3f(x0, y0, z0); d = new Vector3f(x1, y0, z0);
            }
            case SOUTH ->
            {
                a = new Vector3f(x0, y1, z1); b = new Vector3f(x1, y1, z1); c = new Vector3f(x1, y0, z1); d = new Vector3f(x0, y0, z1);
            }
            case WEST ->
            {
                a = new Vector3f(x0, y1, z0); b = new Vector3f(x0, y1, z1); c = new Vector3f(x0, y0, z1); d = new Vector3f(x0, y0, z0);
            }
            default ->
            {
                a = new Vector3f(x1, y1, z1); b = new Vector3f(x1, y1, z0); c = new Vector3f(x1, y0, z0); d = new Vector3f(x1, y0, z1);
            }
        }
        var normal = new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        TrawlAnchorRender.quad(pose, buffer, a, b, c, d, u0, v0, u1, v1, normal, color, light);
    }
}
