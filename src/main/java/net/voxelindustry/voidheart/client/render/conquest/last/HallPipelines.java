package net.voxelindustry.voidheart.client.render.conquest.last;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the last scene's hall is drawn with: what it is built of, and what lies beyond its windows. */
public final class HallPipelines
{
    static final String HALL_UNIFORM = "LastHall", BLOCKS_SAMPLER = "Blocks";

    private static final VertexFormat FORMAT = VertexFormat.builder(0)
            .addAttribute("Position", GpuFormat.RGB32_FLOAT)
            .addAttribute("Light", GpuFormat.RGBA8_UNORM)
            .addAttribute("Marks", GpuFormat.RGBA8_UINT)
            .build();

    private static final BindGroupLayout BUILT = BindGroupLayout.builder()
            .withUniform(HALL_UNIFORM, UniformType.UNIFORM_BUFFER)
            .withUniform(BLOCKS_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    static final RenderPipeline HALL = VoidHeartPipelines.register(through("last_hall", BUILT).withLocation(named("last_hall"))
            .withColorTargetState(ColorTargetState.DEFAULT).build());
    static final RenderPipeline SKY  = VoidHeartPipelines.register(through("last_sky", BindGroupLayout.builder()
            .withUniform(HALL_UNIFORM, UniformType.UNIFORM_BUFFER).build()).withLocation(named("last_sky")).withColorTargetState(ColorTargetState.DEFAULT).build());

    private HallPipelines()
    {
    }

    private static Identifier named(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "pipeline/" + name);
    }

    private static RenderPipeline.Builder through(String fragment, BindGroupLayout bindings)
    {
        return RenderPipeline.builder()
                .withBindGroupLayout(bindings)
                .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/last_hall"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/" + fragment))
                .withVertexBinding(0, FORMAT)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT)
                .withCull(false);
    }
}
