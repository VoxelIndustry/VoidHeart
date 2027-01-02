package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.WarGround;
import net.voxelindustry.voidheart.client.render.conquest.WarPipelines;
import net.voxelindustry.voidheart.client.scene.ConquestCue;
import net.voxelindustry.voidheart.client.scene.SceneFrame.ShownConquest;
import net.voxelindustry.voidheart.common.content.conquest.haul.Haul;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateLook;
import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Draws a research scene's portal as {@link GateDoors} draws one in the world. A scene has no perspective, so what lies beyond is first laid on the
 * opening's plane as an eye standing before it would see it, which the portal's own shaders then take for a view like any other.
 */
public final class GateStage implements AutoCloseable
{
    private static final float EYE_OUT = 9, EYE_UP = 3.2F, MOST_ASIDE = 0.75F;
    /** How far behind its plane all that is seen through it may lie, in blocks, and the pixels a stage's depth spans. */
    private static final float SLACK = 0.06F, DEPTH = 2000;
    /** How much of a body's own depth is left once it is laid on the plane. */
    private static final float FLAT = 0.004F;

    private Door.@Nullable Beyond                                     beyond;
    private @Nullable FarGround                                       ground;
    private @Nullable Shards                                          shards;
    private @Nullable DynamicGpuDataStorageMapped<GateDoors.DoorData> ubos;
    private @Nullable GpuBuffer                                       sheet;
    private GateDoors.@Nullable Shown                                 shown;
    private Door.@Nullable Seen                                       seen;
    private Vector3f                                                  eye = new Vector3f();

    /** Readies it. No render pass may be open. Nothing is shown of it for null. */
    public void prepare(Matrix4fc stage, Vector3f toViewer, @Nullable ShownConquest now)
    {
        shown = null;
        seen = null;
        if (now == null)
        {
            forget();
            return;
        }
        var cue = (ConquestCue.Door) now.cue();
        var opens = new Door.Beyond(cue.world(), cue.shape().wide(), cue.shape().tall());
        if (!opens.equals(beyond))
        {
            forget();
            beyond = opens;
            ground = new FarGround(opens);
            shards = new Shards(cue.shape().wide(), cue.shape().tall(), cue.world().seed());
        }
        float open = now.since(cue.opens());
        if (open < 0 || now.since(cue.falls()) >= DoorLook.DARKENS)
            return;
        if (ubos == null)
        {
            ubos = new DynamicGpuDataStorageMapped<>("Conquest stage door UBO", GateDoors.UBO, GpuBuffer.USAGE_UNIFORM, 2);
            sheet = WarGround.buffer(GateDoors.sheet(), "Conquest stage door sheet");
        }
        ubos.endFrame();
        ground.upload(Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS), false);

        stand(stage, toViewer, cue);
        boolean dark = now.since(cue.falls()) >= 0;
        float steeped = now.level(cue.steeped());
        var look = new GateLook(Optional.of(cue.world()), Math.round(Math.min(1, steeped) * GateLook.STEPS), 0, Storming.NONE, 0, GateLook.OPEN, false, List.of(), Haul.NOT_BEGUN);
        float landing = DoorLook.steepedTo(look) * Math.min(1, steeped) * GateLook.STEPS / Math.max(1, look.landing()), rest = Math.max(0, steeped - 1);
        var land = FarLand.of(cue.world().land());
        var view = new Matrix4f(stage).mul(seen.fromDoor()).mul(laidOnPlane(new Matrix4f(stage).mul(seen.fromDoor())));
        var core = seen.on(Vec3.atCenterOf(cue.core()));
        float[] heart = { Math.clamp(core[0], -seen.half(), seen.half()), Math.clamp(core[1], 0, seen.tall()) };
        var data = new GateDoors.DoorData(view, seen, heart, DoorLook.openedFor(open, (float) Math.hypot(seen.half() * 2, seen.tall())), now.ticks() / 20,
                landing + rest * rest * 460, dark ? 0 : 1 - 0.85F * rest, 0, DoorLook.eased(steeped * 1.6F), land.haze(), land.zenith(), FarFold.of(-1), new float[0][]);
        shown = new GateDoors.Shown(dark || ground.mesh() == null ? null : ground, ubos.writeData(data), new int[4]);
    }

    /** Where the opening lies and where the eye before it stands, aside as far as the scene is looked at from aside. */
    private void stand(Matrix4fc stage, Vector3f toViewer, ConquestCue.Door cue)
    {
        var shape = cue.shape();
        var out = shape.outward(new Vec3(toViewer).dot(shape.outward(1)));
        var right = new Vec3(out.z, 0, -out.x);
        var sill = shape.at(shape.wide() / 2D, 0, 0);
        var fromDoor = new Matrix4f((float) right.x, 0, (float) right.z, 0, 0, 1, 0, 0, (float) out.x, 0, (float) out.z, 0, (float) sill.x, (float) sill.y, (float) sill.z, 1);
        float deep = stage.transformDirection(new Vector3f(toViewer)).length() * SLACK / DEPTH;
        seen = new Door.Seen(fromDoor, shape.wide() / 2F, shape.tall(), deep, sill, right);
        float aside = (float) (new Vec3(toViewer).dot(right) / Math.max(0.2, new Vec3(toViewer).dot(out)));
        eye.set(Math.clamp(aside, -MOST_ASIDE, MOST_ASIDE) * EYE_OUT, EYE_UP, EYE_OUT);
    }

    /** Lays a place on the plane where the line from the eye to it crosses, its eye sent off along the way a scene is looked at. */
    private Matrix4f laidOnPlane(Matrix4f fromDoor)
    {
        var way = fromDoor.invert(new Matrix4f()).transformDirection(new Vector3f(0, 0, 1));
        return new Matrix4f(1, 0, 0, 0, 0, 1, 0, 0, (way.x - eye.x) / eye.z, (way.y - eye.y) / eye.z, way.z / eye.z, -1 / eye.z, 0, 0, 0, 1);
    }

    /** How a body standing at a place beyond it is laid on its plane, or nothing with no portal open. */
    public @Nullable Matrix4f image(Vec3 at)
    {
        if (seen == null || shown == null || at.z >= 0)
            return null;
        float size = (float) (eye.z / (eye.z - at.z));
        float off = (float) (SLACK * at.z / (eye.z - at.z));
        return new Matrix4f(seen.fromDoor()).translate(eye.x + (float) (at.x - eye.x) * size, eye.y + (float) (at.y - eye.y) * size, off).scale(size, size, size * FLAT);
    }

    /** Its land and sky, which hide whatever lies behind it, drawn before the scene's blocks. */
    public void under(RenderPass pass)
    {
        if (shown == null)
            return;
        var mesh = shown.ground() == null ? null : shown.ground().mesh();
        if (mesh != null)
            quads(pass, GatePipelines.LAND, mesh, shown.ground().quads());
        quads(pass, GatePipelines.SKY, sheet, 1);
    }

    private void quads(RenderPass pass, RenderPipeline pipeline, GpuBuffer vertices, int quads)
    {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        pass.setUniform(GatePipelines.DOOR_UNIFORM, shown.uniform());
        if (pipeline == GatePipelines.LAND)
            pass.setUniform(GatePipelines.BLOCKS_SAMPLER, Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true));
        var sequence = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setVertexBuffer(0, vertices.slice());
        pass.setIndexBuffer(sequence.getBuffer(quads * 6), sequence.type());
        pass.drawIndexed(quads * 6, 1, 0, 0, 0);
    }

    /** What is left of it as it comes down. */
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, Vector3f toViewer, ShownConquest now)
    {
        var cue = (ConquestCue.Door) now.cue();
        float falling = now.since(cue.falls()) - DoorLook.DARKENS;
        if (falling < 0 || falling >= DoorLook.FALLS || shards == null)
            return;
        stand(new Matrix4f(), toViewer, cue);
        poseStack.pushPose();
        poseStack.mulPose(seen.fromDoor());
        seen = null;
        var coming = shards;
        collector.submitCustomGeometry(poseStack, WarPipelines.FIGURES, (pose, buffer) -> coming.draw(pose, buffer, falling, 0));
        poseStack.popPose();
    }

    private void forget()
    {
        if (ground != null)
            ground.close();
        ground = null;
        beyond = null;
        shards = null;
    }

    @Override
    public void close()
    {
        forget();
        if (ubos != null)
            ubos.close();
        if (sheet != null)
            sheet.close();
        ubos = null;
        sheet = null;
    }
}
