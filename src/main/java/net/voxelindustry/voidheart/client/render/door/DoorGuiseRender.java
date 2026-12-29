package net.voxelindustry.voidheart.client.render.door;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the void door over each door turning into one or back, through {@code door_guise.fsh}, which shows it only on its side of the front.
 * <p>
 * Render type: vanilla's entity pipeline with the guise's own shaders on the block atlas, opaque, writing depth and culling back faces, as the chunk
 * draws a door. Its quads are the void door's own, each lifted a hair off the door's along its face, so where the void door shows it lies just in front of
 * the door beneath and never fights it, and faces against the floor or a lintel sink into it out of sight. Where the front hasn't reached, the shader
 * discards, and the door's own look shows through.
 * <p>
 * Per frame: the void door's quads, two halves of a door model, for each door turning: a dozen or so quads, only during the second and a half it turns.
 * Under a shader pack, which may not run the pipeline, nothing is drawn and doors switch at once.
 */
public final class DoorGuiseRender
{
    private static final RenderPipeline PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/door_guise"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/door_guise"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/door_guise"))
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
            .withCull(true)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build());

    private static final RenderType TYPE = RenderType.create(MODID + "_door_guise", RenderSetup.builder(PIPELINE)
            .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
            .useLightmap()
            .useOverlay()
            .createRenderSetup());

    /** How far the void door's faces stand off the door's, in blocks. */
    private static final float LIFT  = 0.002F;
    /** How far inward a vertex's place in the door is taken, so a face's pixels belong to its own block. */
    private static final float INSET = 0.01F;

    private DoorGuiseRender()
    {
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (DoorGuise.SHIFTS.isEmpty() || IrisCompat.shaderPackInUse())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;

        for (var entry : DoorGuise.SHIFTS.entrySet())
        {
            var door = entry.getKey();
            var shift = entry.getValue();
            var lowerState = level.getBlockState(door);
            var upperState = level.getBlockState(door.above());
            if (!DoorGuise.turns(lowerState) || !DoorGuise.isLower(lowerState) || !DoorGuise.turns(upperState))
                continue;
            float front = DoorGuise.front(shift.in(), shift.age(partialTicks));
            var lowerQuads = ForgePreviewRender.quadsOf(DoorGuise.voidStateOf(lowerState));
            var upperQuads = ForgePreviewRender.quadsOf(DoorGuise.voidStateOf(upperState));
            int lowerLight = LightCoordsUtil.getLightCoords(level, door);
            int upperLight = LightCoordsUtil.getLightCoords(level, door.above());
            int touchXZ = pixel(shift.touch().x, 16) | pixel(shift.touch().z, 16) << 5;
            int touchY = pixel(shift.touch().y, 32) | (shift.in() ? 0 : 1) << 6;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
            {
                half(pose, buffer, door, 0, lowerQuads, lowerLight, front, touchXZ, touchY, camera);
                half(pose, buffer, door, 1, upperQuads, upperLight, front, touchXZ, touchY, camera);
            });
        }
    }

    private static int pixel(double blocks, int most)
    {
        return Mth.clamp((int) Math.round(blocks * 16), 0, most);
    }

    private static void half(PoseStack.Pose pose, VertexConsumer buffer, BlockPos door, int rise, List<BakedQuad> quads, int light, float front, int touchXZ,
                             int touchY, Vec3 camera)
    {
        int alpha = Math.round(front * 255);
        for (var quad : quads)
        {
            var normal = quad.direction().getUnitVec3i();
            for (int corner = 0; corner < 4; corner++)
            {
                var at = quad.position(corner);
                float x = at.x(), y = at.y() + rise, z = at.z();
                // Its place in the door, over one block across, two up and one deep
                int red = colour(x - normal.getX() * INSET, 1);
                int green = colour(y - normal.getY() * INSET, 2);
                int blue = colour(z - normal.getZ() * INSET, 1);
                buffer.addVertex(pose,
                                (float) (door.getX() + x + normal.getX() * LIFT - camera.x),
                                (float) (door.getY() + y + normal.getY() * LIFT - camera.y),
                                (float) (door.getZ() + z + normal.getZ() * LIFT - camera.z))
                        .setColor(red, green, blue, alpha)
                        .setUv(UVPair.unpackU(quad.packedUV(corner)), UVPair.unpackV(quad.packedUV(corner)))
                        .setUv1(touchXZ, touchY)
                        .setLight(light)
                        .setNormal(pose, normal.getX(), normal.getY(), normal.getZ());
            }
        }
    }

    private static int colour(float value, float span)
    {
        return Mth.clamp(Math.round(value / span * 255), 0, 255);
    }
}
