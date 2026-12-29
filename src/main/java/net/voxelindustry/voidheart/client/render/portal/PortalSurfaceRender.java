package net.voxelindustry.voidheart.client.render.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.portalframe.PortalFrameVeinModel;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFormerState;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameBlock;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSight;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws every portal's surface and the pulses running along its frame's veins.
 * <p>
 * The surface is one quad over the opening, through the middle of its interior blocks, which {@code portal_surface.fsh} fills: opaque and writing depth
 * like a solid face, never culled, so either side shows it and whatever crosses it is cut at the threshold. The interior blocks draw nothing meanwhile
 * (see {@link net.voxelindustry.voidheart.client.model.portalframe.PortalInteriorBakedModel}), so nothing lies on the quad's plane to fight it.
 * <p>
 * Vein pulses are the frame's own vein sprites added over its faces a hair out, with {@link VoidHeartRenderTypes#radiant}, never writing depth, so they
 * only brighten the baked veins under them. Powered, a pulse leaves the core every two seconds or so and runs round the frame both ways; weakly powered,
 * slower and flickering; dark, the veins stay dimly lit throughout.
 * <p>
 * Per frame: a quad per portal on screen, and at most one pulse quad per visible face of each frame block of a linked portal.
 */
public final class PortalSurfaceRender
{
    private static final Identifier NO_SIGHT = Identifier.fromNamespaceAndPath(MODID, "textures/block/portal/portal_backface.png");

    private static final RenderPipeline PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/portal_surface"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/portal_surface"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/portal_surface"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    /**
     * A door's surface is seen from both sides, each showing what lies out of the far door that way, so each side is its own quad. They share a plane,
     * so each is culled from behind, never fighting the other.
     */
    private static final RenderPipeline DOOR_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/door_surface"))
            // A thinner rim and fainter inner glow, to suit a doorway's size
            .withShaderDefine("DOOR")
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/portal_surface"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/portal_surface"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(true)
            .build());

    private static final RenderType BLIND = surfaceType(NO_SIGHT);
    static final RenderType DOOR_BLIND = doorSurfaceType(NO_SIGHT);
    private static final RenderType VEIN_TYPE = VoidHeartRenderTypes.radiant(TextureAtlas.LOCATION_BLOCKS);

    /** Its sizes go to the shader in 64ths of a block, the core's place in quarters from two blocks before the opening, each in a short. */
    private static final int SIZE_UNITS = 64;
    private static final int CORE_UNITS = 4;

    private static final float VEIN_LIFT          = 0.003F;
    private static final float PULSE_EVERY        = 40;
    private static final float PULSE_JITTER       = 18;
    private static final float PULSE_SPEED        = 0.4F;
    private static final float PULSE_LENGTH       = 3F;
    private static final float PULSE_ALPHA        = 0.85F;
    private static final float WEAK_EVERY         = 70;
    private static final float WEAK_SPEED         = 0.3F;
    private static final float WEAK_ALPHA         = 0.55F;
    /** Weakly powered pulses drop to this share of their light on flickering ticks, which come this often. */
    private static final float WEAK_FLICKER       = 0.3F;
    private static final float WEAK_FLICKER_SHARE = 0.35F;
    private static final float DARK_ALPHA         = 0.22F;
    /** How far from the core a pulse fades out, as a share of half the frame's way round. */
    private static final float PULSE_REACH        = 1.05F;

    private PortalSurfaceRender()
    {
    }

    static RenderType surfaceType(Identifier sight)
    {
        return RenderType.create(MODID + "_portal_surface", RenderSetup.builder(PIPELINE).withTexture("Sampler0", sight).createRenderSetup());
    }

    static RenderType doorSurfaceType(Identifier sight)
    {
        return RenderType.create(MODID + "_door_surface", RenderSetup.builder(DOOR_PIPELINE).withTexture("Sampler0", sight).createRenderSetup());
    }

    /**
     * Whether portals draw as surfaces, rather than as their interior blocks' fallback model. Not under a shader pack, which cannot run the surface.
     */
    public static boolean drawsSurfaces()
    {
        return !IrisCompat.shaderPackInUse();
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null)
            return;
        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();

        if (drawsSurfaces())
        {
            for (var surface : PortalSurfaces.SURFACES.values())
            {
                var look = surface.look(partialTicks);
                var sight = surface.sight;
                var type = sight.ready() ? sight.renderType() : BLIND;
                collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> surface(pose, buffer, surface, look, camera));
            }
        }

        float time = PortalSurfaces.ticks() + partialTicks;
        for (var core : PortalFrameCoreTile.CLIENT_CORES)
        {
            if (core.isRemoved() || core.getLevel() != level || !core.isLinked() || !core.isFormed())
                continue;
            collector.submitCustomGeometry(poseStack, VEIN_TYPE, (pose, buffer) -> veins(pose, buffer, level, core, camera, time));
        }
    }

    private static void surface(PoseStack.Pose pose, VertexConsumer buffer, PortalSurfaces.Surface surface, PortalSurfaceTimeline.Look look, Vec3 camera)
    {
        var shape = surface.shape;
        var facing = shape.getFacing();
        var middle = PortalSight.middle(shape);
        var right = PortalSight.rightLookingIn(facing);
        var up = PortalSight.up(facing);
        float width = PortalSight.openWidth(shape), height = PortalSight.openHeight(shape);

        // The rim traces and the void spreads from the core; a tear starts where the frame broke
        var origin = surface.phase == PortalSurfaceTimeline.Phase.TEARING ? surface.tearFrom : surface.core;
        var core = PortalSight.onPlane(shape, Vec3.atCenterOf(origin));
        int coreU = Mth.clamp(Math.round((float) (core[0] + width / 2 + 2) * CORE_UNITS), 0, Short.MAX_VALUE);
        int coreV = Mth.clamp(Math.round((float) (core[1] + height / 2 + 2) * CORE_UNITS), 0, Short.MAX_VALUE);
        boolean seen = surface.sight.ready();
        int size = Math.round(width * SIZE_UNITS) | Math.round(height * SIZE_UNITS) << 16;
        float sightShown = seen ? look.sight() : 0;

        for (int corner = 0; corner < 4; corner++)
        {
            float u = corner == 1 || corner == 2 ? width : 0;
            float v = corner >= 2 ? height : 0;
            double across = u - width / 2D, upward = v - height / 2D;
            double x = middle.x + right.getStepX() * across + up.getStepX() * upward - camera.x;
            double y = middle.y + right.getStepY() * across + up.getStepY() * upward - camera.y;
            double z = middle.z + right.getStepZ() * across + up.getStepZ() * upward - camera.z;
            buffer.addVertex(pose, (float) x, (float) y, (float) z)
                    .setColor(look.rim(), look.spread(), sightShown, look.tear())
                    .setUv(u, v)
                    .setUv1(coreU, coreV)
                    .setLight(size)
                    .setNormal(pose, facing.getStepX(), facing.getStepY(), facing.getStepZ());
        }
    }

    private static void veins(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, PortalFrameCoreTile core, Vec3 camera, float time)
    {
        var shape = core.getPortalState();
        float width = PortalSight.openWidth(shape) + 2, height = PortalSight.openHeight(shape) + 2;
        float loop = 2 * (width + height);
        var corePlane = PortalSight.onPlane(shape, Vec3.atCenterOf(core.getBlockPos()));
        float coreAlong = around(corePlane, width, height);

        var power = core.getPairPower();
        boolean dark = core.isDark();
        boolean weak = power == MachinePower.WEAK;
        float every = weak ? WEAK_EVERY : PULSE_EVERY;
        float speed = weak ? WEAK_SPEED : PULSE_SPEED;
        float peak = weak ? WEAK_ALPHA : PULSE_ALPHA;
        float flicker = weak && hash(Mth.floor(time / 3)) < WEAK_FLICKER_SHARE ? WEAK_FLICKER : 1;
        long seed = core.getBlockPos().asLong();

        for (var framePos : core.getLinkedFrames())
            frameBlock(pose, buffer, level, framePos, camera, shape, width, height, loop, coreAlong, dark, every, speed, peak * flicker, seed, time);
        frameBlock(pose, buffer, level, core.getBlockPos(), camera, shape, width, height, loop, coreAlong, dark, every, speed, peak * flicker, seed, time);
    }

    private static void frameBlock(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, BlockPos pos, Vec3 camera, PortalFormerState shape,
                                   float width, float height, float loop, float coreAlong, boolean dark, float every, float speed, float peak, long seed, float time)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PortalFrameBlock))
            return;

        float alpha;
        if (dark)
            alpha = DARK_ALPHA;
        else
        {
            float along = around(PortalSight.onPlane(shape, Vec3.atCenterOf(pos)), width, height);
            float fromCore = Math.abs(along - coreAlong);
            fromCore = Math.min(fromCore, loop - fromCore);
            alpha = peak * pulse(fromCore, loop * 0.5F * PULSE_REACH, every, speed, seed, time);
        }
        if (alpha < 0.01F)
            return;

        int variant = PortalFrameVeinModel.variantAt(pos);
        int color = ARGB.white(alpha);
        for (var face : Direction.values())
        {
            var material = PortalFrameVeinModel.getSpriteForState(state, face, variant);
            if (material == null || level.getBlockState(pos.relative(face)).isSolidRender())
                continue;
            face(pose, buffer, pos, face, material.sprite(), camera, color);
        }
    }

    /**
     * How bright the pulses are this far round the frame from the core: each leaves the core at its own uneven moment and fades as it goes.
     */
    private static float pulse(float fromCore, float reach, float every, float speed, long seed, float time)
    {
        float brightest = 0;
        int newest = Mth.floor(time / every);
        for (int index = newest; index > newest - 4; index--)
        {
            float leftAt = index * every + hash(seed + index) * PULSE_JITTER;
            float head = (time - leftAt) * speed;
            if (head < 0 || head > reach + PULSE_LENGTH)
                continue;
            float behind = head - fromCore;
            if (behind < 0 || behind > PULSE_LENGTH)
                continue;
            float shape = 1 - behind / PULSE_LENGTH;
            brightest = Math.max(brightest, shape * shape * (1 - fromCore / reach * 0.6F));
        }
        return brightest;
    }

    /**
     * Where a point lies round the frame's middle line, counted from its bottom left corner, the way {@code portal_surface.fsh} counts round the opening.
     */
    private static float around(double[] plane, float width, float height)
    {
        float x = (float) plane[0] + width / 2, y = (float) plane[1] + height / 2;
        float left = x, right = width - x, bottom = y, top = height - y;
        float nearest = Math.min(Math.min(left, right), Math.min(bottom, top));
        if (nearest == bottom)
            return Mth.clamp(x, 0, width);
        if (nearest == right)
            return width + Mth.clamp(y, 0, height);
        if (nearest == top)
            return width + height + width - Mth.clamp(x, 0, width);
        return 2 * width + height + height - Mth.clamp(y, 0, height);
    }

    private static float hash(long value)
    {
        long mixed = value * 0x9E3779B97F4A7C15L;
        mixed ^= mixed >>> 31;
        mixed *= 0xBF58476D1CE4E5B9L;
        mixed ^= mixed >>> 29;
        return (mixed >>> 40) / (float) (1L << 24);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, BlockPos pos, Direction face, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite,
                             Vec3 camera, int color)
    {
        // The face's corners counter-clockwise seen from outside, lifted a hair off it
        var normal = face.getUnitVec3i();
        double cx = pos.getX() + 0.5 + normal.getX() * (0.5 + VEIN_LIFT) - camera.x;
        double cy = pos.getY() + 0.5 + normal.getY() * (0.5 + VEIN_LIFT) - camera.y;
        double cz = pos.getZ() + 0.5 + normal.getZ() * (0.5 + VEIN_LIFT) - camera.z;
        Direction uDir, vDir;
        if (face.getAxis() == Direction.Axis.Y)
        {
            uDir = Direction.EAST;
            vDir = face == Direction.UP ? Direction.NORTH : Direction.SOUTH;
        }
        else
        {
            uDir = face.getCounterClockWise();
            vDir = Direction.UP;
        }
        float[][] corners = { { -0.5F, -0.5F }, { 0.5F, -0.5F }, { 0.5F, 0.5F }, { -0.5F, 0.5F } };
        for (var corner : corners)
        {
            double x = cx + uDir.getStepX() * corner[0] + vDir.getStepX() * corner[1];
            double y = cy + uDir.getStepY() * corner[0] + vDir.getStepY() * corner[1];
            double z = cz + uDir.getStepZ() * corner[0] + vDir.getStepZ() * corner[1];
            buffer.addVertex(pose, (float) x, (float) y, (float) z)
                    .setColor(color)
                    .setUv(sprite.getU(corner[0] + 0.5F), sprite.getV(0.5F - corner[1]))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, normal.getX(), normal.getY(), normal.getZ());
        }
    }
}
