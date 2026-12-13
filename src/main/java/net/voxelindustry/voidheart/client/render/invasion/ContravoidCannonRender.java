package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.invasion.cannon.ContravoidCannonTile;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Contravoid Cannon's yoke and barrel over its base, turned to where its tile points, and its beam while it fires: a narrow dark core of Contravoid
 * from the muzzle to its target, a lilac glow laid a hair in front of it toward the eye. The yoke and barrel are solid boxes of polished voidstone and
 * bronze-inlaid voidstone, their faces cut at the block grid so the sprites keep a texel to a block pixel; the core is a camera-facing strip of
 * {@link VoidHeartRenderTypes#MARKER}, the glow of {@link VoidHeartRenderTypes#GLOW}, which writes no depth and adds. About thirty quads a cannon, and two
 * for its beam.
 */
public class ContravoidCannonRender implements BlockEntityRenderer<ContravoidCannonTile, ContravoidCannonRender.State>
{
    private static final RenderType SOLID = RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS);

    // The yoke's two cheeks either side of the barrel, and the barrel: how wide, how long and how far behind the pivot its breech sits
    private static final float CHEEK_THICK = 0.2F;
    private static final float CHEEK_APART = 0.36F;
    private static final float CHEEK_LOW   = 0.86F;
    private static final float BARREL_WIDE = 0.46F;
    private static final float BARREL_LONG = 3.4F;
    private static final float BREECH      = 0.8F;
    // The beam: its core's and glow's width, their colours, and how far toward the eye the glow lies off the core
    private static final float CORE_WIDTH  = 0.18F;
    private static final float GLOW_WIDTH  = 0.6F;
    private static final int   CORE_COLOR  = 0xFF1A0A26;
    private static final int   GLOW_COLOR  = 0xB88BF0;
    private static final int   GLOW_ALPHA  = 150;
    private static final float GLOW_LIFT   = 0.03F;
    private static final int   VIEW_DISTANCE = 256;

    public static class State extends BlockEntityRenderState
    {
        float yaw;
        float pitch;
        boolean firing;
        @Nullable Vec3 aim;
        Vec3 pivot = Vec3.ZERO;
    }

    public ContravoidCannonRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ContravoidCannonTile tile, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.yaw = tile.yaw(partialTicks);
        state.pitch = tile.pitch(partialTicks);
        state.firing = tile.isFiring();
        state.aim = tile.aimAt();
        state.pivot = tile.pivot().subtract(Vec3.atLowerCornerOf(tile.getBlockPos()));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var stone = atlas.getSprite(Identifier.fromNamespaceAndPath(MODID, "block/voidstone_polished"));
        var inlay = atlas.getSprite(Identifier.fromNamespaceAndPath(MODID, "block/bronze_inlaid_voidstone"));
        int light = state.lightCoords;

        poseStack.pushPose();
        poseStack.translate(state.pivot.x, state.pivot.y, state.pivot.z);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        collector.submitCustomGeometry(poseStack, SOLID, (pose, buffer) ->
        {
            // The yoke's cheeks, turning with the barrel's yaw
            for (int side : new int[] { -1, 1 })
            {
                float x0 = side * CHEEK_APART - CHEEK_THICK / 2;
                box(pose, buffer, stone, light, x0, -CHEEK_LOW, -0.3F, x0 + CHEEK_THICK, 0.25F, 0.3F);
            }
        });
        poseStack.rotate(Axis.XP.rotationDegrees(-state.pitch));
        collector.submitCustomGeometry(poseStack, SOLID, (pose, buffer) ->
        {
            float half = BARREL_WIDE / 2;
            box(pose, buffer, inlay, light, -half, -half, -BREECH, half, half, BARREL_LONG - BREECH);
        });
        poseStack.popPose();

        if (!state.firing || state.aim == null)
            return;
        // From the muzzle to its target, in the block's own frame
        double yaw = Math.toRadians(state.yaw), pitch = Math.toRadians(state.pitch);
        var dir = new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        var muzzle = state.pivot.add(dir.scale(BARREL_LONG - BREECH));
        var origin = Vec3.atLowerCornerOf(state.blockPos);
        var to = state.aim.subtract(origin);
        var eye = camera.pos.subtract(origin);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) -> strip(pose, buffer, muzzle, to, eye, CORE_WIDTH, 0, CORE_COLOR));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW,
                (pose, buffer) -> strip(pose, buffer, muzzle, to, eye, GLOW_WIDTH, GLOW_LIFT, ARGB.color(GLOW_ALPHA, GLOW_COLOR)));
    }

    /**
     * A strip from one point to another, turned to face the eye and lifted toward it so far, wound to face it.
     */
    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, Vec3 eye, float width, float lift, int color)
    {
        var along = to.subtract(from);
        var middle = from.add(along.scale(0.5));
        var toEye = eye.subtract(middle).normalize();
        var side = along.cross(toEye);
        if (side.lengthSqr() < 1e-8)
            return;
        side = side.normalize().scale(width / 2);
        var up = toEye.scale(lift);
        Vec3[] corners = { from.add(side).add(up), from.subtract(side).add(up), to.subtract(side).add(up), to.add(side).add(up) };
        // Facing the eye, counter-clockwise
        var normal = corners[1].subtract(corners[0]).cross(corners[2].subtract(corners[1]));
        if (normal.dot(toEye) < 0)
            corners = new Vec3[] { corners[3], corners[2], corners[1], corners[0] };
        for (var corner : corners)
            buffer.addVertex(pose, (float) corner.x, (float) corner.y, (float) corner.z).setColor(color).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xF000F0).setNormal(pose, (float) toEye.x, (float) toEye.y, (float) toEye.z);
    }

    /**
     * A box in the pose's frame, each face cut into block cells so the sprite keeps a texel to a block pixel, wound counter-clockwise seen from outside.
     */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, float x0, float y0, float z0, float x1,
            float y1, float z1)
    {
        face(pose, buffer, sprite, light, 0, 1, 0, x0, x1, z0, z1, y1);
        face(pose, buffer, sprite, light, 0, -1, 0, x0, x1, z0, z1, y0);
        face(pose, buffer, sprite, light, 0, 0, -1, x0, x1, y0, y1, z0);
        face(pose, buffer, sprite, light, 0, 0, 1, x0, x1, y0, y1, z1);
        face(pose, buffer, sprite, light, -1, 0, 0, z0, z1, y0, y1, x0);
        face(pose, buffer, sprite, light, 1, 0, 0, z0, z1, y0, y1, x1);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int nx, int ny, int nz, float a0, float a1,
            float b0, float b1, float at)
    {
        for (float a = a0; a < a1 - 1e-4F; a = (float) Math.floor(a) + 1)
        {
            float aEnd = Math.min(a1, (float) Math.floor(a) + 1);
            for (float c = b0; c < b1 - 1e-4F; c = (float) Math.floor(c) + 1)
            {
                float cEnd = Math.min(b1, (float) Math.floor(c) + 1);
                cell(pose, buffer, sprite, light, nx, ny, nz, a, aEnd, c, cEnd, at);
            }
        }
    }

    private static void cell(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, int nx, int ny, int nz, float a0, float a1,
            float c0, float c1, float at)
    {
        float base = (float) Math.floor(a0), cBase = (float) Math.floor(c0);
        float u0 = sprite.getU(a0 - base), u1 = sprite.getU(a1 - base);
        float v0 = sprite.getV(1 - (c1 - cBase)), v1 = sprite.getV(1 - (c0 - cBase));
        float[][] corners;
        float[][] uv;
        if (ny != 0)
        {
            corners = new float[][] { { a0, at, c0 }, { a0, at, c1 }, { a1, at, c1 }, { a1, at, c0 } };
            uv = new float[][] { { u0, v1 }, { u0, v0 }, { u1, v0 }, { u1, v1 } };
            if (ny < 0)
                reverse(corners, uv);
        }
        else if (nz != 0)
        {
            corners = new float[][] { { a1, c1, at }, { a1, c0, at }, { a0, c0, at }, { a0, c1, at } };
            uv = new float[][] { { u1, v0 }, { u1, v1 }, { u0, v1 }, { u0, v0 } };
            if (nz > 0)
                reverse(corners, uv);
        }
        else
        {
            corners = new float[][] { { at, c1, a0 }, { at, c0, a0 }, { at, c0, a1 }, { at, c1, a1 } };
            uv = new float[][] { { u0, v0 }, { u0, v1 }, { u1, v1 }, { u1, v0 } };
            if (nx > 0)
                reverse(corners, uv);
        }
        var normal = pose.transformNormal(nx, ny, nz, new Vector3f());
        for (int i = 0; i < 4; i++)
            buffer.addVertex(pose, corners[i][0], corners[i][1], corners[i][2]).setColor(-1).setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(normal.x, normal.y, normal.z);
    }

    private static void reverse(float[][] corners, float[][] uv)
    {
        for (int i = 0; i < 2; i++)
        {
            var c = corners[i];
            corners[i] = corners[3 - i];
            corners[3 - i] = c;
            var t = uv[i];
            uv[i] = uv[3 - i];
            uv[3 - i] = t;
        }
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
