package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Draws worlds adrift, farthest first, each as its sky, its land over that and the rim of its globe over both. */
final class AdriftRender
{
    private static final int    GLOBE_UBO     = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get();
    /** How much of its globe a land fills. */
    private static final float  FILLS         = 0.95F;
    static final float          SKY_PIXEL     = 1 / 80F;
    private static final double CLOUD_SECONDS = 260;
    /** Radii from its middle within which an eye is too close to be shown its sky. */
    private static final double TOO_CLOSE     = 1.15;

    private static final List<Shown> FRAME = new ArrayList<>();

    private static @Nullable DynamicGpuDataStorageMapped<GlobeData> globeUbos;
    private static @Nullable GpuBuffer                              sheet;

    private AdriftRender()
    {
    }

    private record Shown(AdriftGlobe globe, GpuBufferSlice uniform, double away, boolean sky)
    {
    }

    private record GlobeData(Matrix4fc modelView, float radius, float brightness, float there, float turn, float cell, float clouds, float skyPixel, AdriftLand land,
                             float seconds, Vec3 eye, float steeped, AdriftSky sky) implements DynamicGpuDataStorage.DynamicGpuData
    {
        @Override
        public void write(ByteBuffer buffer)
        {
            Std140Builder.intoBuffer(buffer).putMat4f(modelView)
                    .putVec4(radius, brightness, there, skyPixel)
                    .putVec4((float) Math.cos(turn), (float) Math.sin(turn), cell, clouds)
                    .putVec4(land.middleX, land.middleY, land.middleZ, seconds)
                    .putVec4((float) eye.x, (float) eye.y, (float) eye.z, steeped)
                    .putVec4(part(sky.horizon(), 16), part(sky.horizon(), 8), part(sky.horizon(), 0), 0)
                    .putVec4(part(sky.zenith(), 16), part(sky.zenith(), 8), part(sky.zenith(), 0), 0);
        }

        private static float part(int rgb, int shift)
        {
            return (rgb >> shift & 0xFF) / 255F;
        }
    }

    /** No render pass may be open. */
    static void begin()
    {
        FRAME.clear();
        if (globeUbos != null)
            globeUbos.endFrame();
    }

    /** No render pass may be open. The most quads any of their meshes has is returned. */
    static int prepare(OculusFootprint footprint, AdriftScene scene, float presence, CameraRenderState camera, float seconds, float partial)
    {
        int most = 1;
        for (var globe : scene.globes())
        {
            var eye = camera.pos.subtract(AdriftScene.middle(footprint, globe, camera.pos, seconds, partial));
            var modelView = new Matrix4f(camera.viewRotationMatrix).translate((float) -eye.x, (float) -eye.y, (float) -eye.z);
            most = Math.max(most, prepare(globe, modelView, eye, AdriftScene.radius(footprint, globe), SKY_PIXEL, globe.there(partial) * presence, seconds));
        }
        return most;
    }

    /**
     * Readies one globe hung before the eye as it would look in the middle of the view, which would stretch it toward its edges. No render pass may be open.
     *
     * @param ahead of the eye to its middle, in blocks
     */
    static int prepareAhead(AdriftGlobe globe, Vec3 ahead, float whole, float skyPixel, float there, CameraRenderState camera, float seconds)
    {
        var seen = camera.viewRotationMatrix.transformDirection(ahead.toVector3f());
        var eye = new Matrix4f(camera.viewRotationMatrix).invert().transformDirection(new Vector3f(0, 0, -seen.z));
        var modelView = new Matrix4f().m20(seen.x / seen.z).m21(seen.y / seen.z).translate(0, 0, seen.z).mul(camera.viewRotationMatrix);
        return prepare(globe, modelView, new Vec3(eye), whole, skyPixel, there, seconds);
    }

    /** @param eye from the globe's middle, and {@code skyPixel} how wide a pixel of its sky is, in blocks */
    static int prepare(AdriftGlobe globe, Matrix4fc modelView, Vec3 eye, float whole, float skyPixel, float there, float seconds)
    {
        if (globeUbos == null)
        {
            globeUbos = new DynamicGpuDataStorageMapped<>("Conquest world adrift UBO", GLOBE_UBO, GpuBuffer.USAGE_UNIFORM, Adrift.WORLDS * 2);
            sheet = WarGround.buffer(new int[] { 0, -1, 1, -1, 1 | 1 << 8, -1, 1 << 8, -1 }, "Conquest world adrift sky");
        }
        globe.upload();
        var land = globe.land();
        if (land == null || globe.mesh() == null || there <= 0)
            return 0;
        float radius = whole * there;
        var data = new GlobeData(modelView, radius, AdriftPlaces.brightness(globe.world.size()), Math.min(1, there * 1.5F),
                (float) (AdriftPlaces.turn(globe.place, seconds) % (2 * Math.PI)), radius * FILLS / land.farthest,
                (float) (seconds / CLOUD_SECONDS * 2 * Math.PI % (2 * Math.PI)), skyPixel, land, seconds, eye, globe.steeped(), AdriftSky.of(globe.world.land()));
        FRAME.add(new Shown(globe, globeUbos.writeData(data), eye.length(), eye.length() > radius * TOO_CLOSE));
        return globe.quads();
    }

    static boolean idle()
    {
        return FRAME.isEmpty();
    }

    static void draw(RenderPass pass, GpuBuffer indices, IndexType indexType)
    {
        FRAME.sort(Comparator.comparingDouble(Shown::away).reversed());
        for (var shown : FRAME)
        {
            if (shown.sky)
                quads(pass, WarPipelines.SKY, shown, sheet, 1, indices, indexType);
            quads(pass, WarPipelines.ADRIFT, shown, shown.globe.mesh(), shown.globe.quads(), indices, indexType);
            if (shown.sky)
                quads(pass, WarPipelines.RIM, shown, sheet, 1, indices, indexType);
        }
        FRAME.clear();
    }

    private static void quads(RenderPass pass, RenderPipeline pipeline, Shown shown, GpuBuffer vertices, int quads, GpuBuffer indices, IndexType indexType)
    {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        pass.setUniform(WarPipelines.ADRIFT_UNIFORM, shown.uniform);
        pass.setVertexBuffer(0, vertices.slice());
        pass.setIndexBuffer(indices, indexType);
        pass.drawIndexed(quads * 6, 1, 0, 0, 0);
    }
}
