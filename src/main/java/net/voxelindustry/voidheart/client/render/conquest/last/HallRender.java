package net.voxelindustry.voidheart.client.render.conquest.last;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.conquest.WarGround;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

/** The last scene's hall, filling the screen it is shown on. It keeps its own camera and nothing of the world is in it, so a shader pack leaves it be. */
public final class HallRender extends PictureInPictureRenderer<HallRender.State>
{
    private static final int      UBO     = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().get()
            + (HallStuff.ALL.length * 2 + SeatPlan.MOST_GLOBES) * 16;
    private static final float    NEAR    = 0.1F, FAR = 400;
    /** From the bottom of the screen to its top, in degrees. */
    public static final float     FOV     = 66;
    private static final float    TICKS_A_SECOND = 20;
    /** The dark body beyond the glass, always seen right behind the top of the seat's back, and how wide it is, from its middle. */
    private static final float    HOLE_Z = 178, HOLE_R = 9.5F, BEHIND = HallPlan.DAIS_TOP + 24.5F;

    /** @param ticks since the hall was first seen */
    public record State(LastHall hall, double ticks, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState
    {
        public State(LastHall hall, double ticks, int wide, int high)
        {
            this(hall, ticks, 0, 0, wide, high, PictureInPictureRenderState.getBounds(0, 0, wide, high, null));
        }

        @Override
        public float scale()
        {
            return 1;
        }

        @Override
        public @Nullable ScreenRectangle scissorArea()
        {
            return null;
        }
    }

    private record HallData(Matrix4f view, LastWay.Eye eye, double ticks, LastHall hall) implements DynamicGpuDataStorage.DynamicGpuData
    {
        @Override
        public void write(ByteBuffer buffer)
        {
            float middle = LastWay.pane(2, ticks), seat = LastWay.seat(ticks);
            float[] panes = { LastWay.pane(0, ticks), LastWay.pane(1, ticks), LastWay.pane(3, ticks), LastWay.pane(4, ticks) };
            var std = Std140Builder.intoBuffer(buffer).putMat4f(view)
                    .putVec4(0, (float) eye.y(), (float) eye.z(), 0)
                    .putVec4(middle, (panes[0] + panes[1]) / 2, (panes[2] + panes[3]) / 2, seat)
                    .putVec4(panes[0], panes[1], panes[2], panes[3])
                    .putVec4((float) ticks / TICKS_A_SECOND, LastWay.hall(ticks), seat, 0)
                    .putVec4(0, behindSeat(eye), HOLE_Z, HOLE_R);
            var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            for (var stuff : HallStuff.ALL)
                for (var texture : new String[] { stuff.side, stuff.end })
                {
                    var sprite = atlas.getSprite(Identifier.withDefaultNamespace("block/" + texture));
                    std.putVec4(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
                }
            for (int globe = 0; globe < SeatPlan.MOST_GLOBES; globe++)
            {
                int hue = globe < hall.hues.size() ? hall.hues.get(globe) : 0;
                std.putVec4((hue >> 16 & 0xFF) / 255F, (hue >> 8 & 0xFF) / 255F, (hue & 0xFF) / 255F, 0);
            }
        }
    }

    private static float behindSeat(LastWay.Eye eye)
    {
        return (float) (eye.y() + (HOLE_Z - eye.z()) * (BEHIND - eye.y()) / (HallPlan.SEAT_Z - eye.z()));
    }

    private @Nullable DynamicGpuDataStorageMapped<HallData> uniforms;
    private @Nullable GpuBuffer                             beyond;

    @Override
    public Class<State> getRenderStateClass()
    {
        return State.class;
    }

    @Override
    protected String getTextureLabel()
    {
        return "voidheart last hall";
    }

    @Override
    protected void renderToTexture(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var hall = state.hall();
        if (!hall.upload() || textureView == null)
            return;
        if (uniforms == null)
        {
            uniforms = new DynamicGpuDataStorageMapped<>("Last hall UBO", UBO, GpuBuffer.USAGE_UNIFORM, 2);
            beyond = WarGround.buffer(HallMesh.sheet(-HallPlan.ROOM_SIDE, 0, HallPlan.ROOM_SIDE, HallPlan.ROOM_TOP, HallPlan.GLASS + 0.5), "Last hall beyond");
        }
        uniforms.endFrame();
        var eye = LastWay.eye(state.ticks());
        double pitch = Math.toRadians(eye.pitch());
        // From afar it is seen through the wall it is come in by
        float before = (float) Math.max(0, HallPlan.COMES_IN - eye.z());
        boolean toOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        var view = new Matrix4f().setPerspective((float) Math.toRadians(FOV), (float) state.x1() / state.y1(), FAR + before, NEAR + before, toOne)
                .lookAt(0, (float) eye.y(), (float) eye.z(), 0, (float) (eye.y() + Math.sin(pitch)), (float) (eye.z() + Math.cos(pitch)), 0, 1, 0);
        var shown = uniforms.writeData(new HallData(view, eye, state.ticks(), hall));
        var order = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var indices = order.getBuffer(hall.quads() * 6);
        var type = order.type();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Last hall", textureView, Optional.empty(), depthTextureView, OptionalDouble.empty()))
        {
            quads(pass, HallPipelines.HALL, shown, hall.built(), hall.quads(), indices, type);
            quads(pass, HallPipelines.SKY, shown, beyond, 1, indices, type);
        }
    }

    private static void quads(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniform, @Nullable GpuBuffer vertices, int quads, GpuBuffer indices, IndexType type)
    {
        if (vertices == null)
            return;
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        pass.setUniform(HallPipelines.HALL_UNIFORM, uniform);
        if (pipeline != HallPipelines.SKY)
            pass.setUniform(HallPipelines.BLOCKS_SAMPLER, Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true));
        pass.setVertexBuffer(0, vertices.slice());
        pass.setIndexBuffer(indices, type);
        pass.drawIndexed(quads * 6, 1, 0, 0, 0);
    }

    @Override
    public void close()
    {
        super.close();
        if (uniforms != null)
            uniforms.close();
        if (beyond != null)
            beyond.close();
    }
}
