package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.client.render.oculus.OculusHologramPipeline;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a war is drawn on the table with: its void floor, its land, the mist over it, and whoever stands on it. */
public final class WarPipelines
{
    static final String TABLE_UNIFORM = "WarTable";
    static final String CELLS_SAMPLER = "Cells";
    static final String CHAIN_SAMPLER = "Chain";
    static final String ADRIFT_UNIFORM = "Adrift";

    private static final BindGroupLayout TABLE = BindGroupLayout.builder()
            .withUniform(TABLE_UNIFORM, UniformType.UNIFORM_BUFFER)
            .build();

    private static final BindGroupLayout TABLE_AND_LAND = BindGroupLayout.builder()
            .withUniform(TABLE_UNIFORM, UniformType.UNIFORM_BUFFER)
            .withUniform(CELLS_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform(CHAIN_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    private static final BindGroupLayout GLOBE = BindGroupLayout.builder()
            .withUniform(ADRIFT_UNIFORM, UniformType.UNIFORM_BUFFER)
            .build();

    static final RenderPipeline LAND = VoidHeartPipelines.register(over("war_land", TABLE_AND_LAND)
            .withLocation(location("war_land"))
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build());

    /** What tears loose under a land as it is hauled up. */
    static final RenderPipeline ROOTS = VoidHeartPipelines.register(over("war_land", TABLE_AND_LAND)
            .withLocation(location("war_roots"))
            .withShaderDefine("ROOTS")
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build());

    static final RenderPipeline FLOOR = VoidHeartPipelines.register(over("war_land", TABLE_AND_LAND)
            .withLocation(location("war_floor"))
            .withShaderDefine("VOID_FLOOR")
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build());

    static final RenderPipeline MIST = VoidHeartPipelines.register(over("war_mist", TABLE)
            .withLocation(location("war_mist"))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .build());

    static final RenderPipeline ADRIFT = VoidHeartPipelines.register(over("adrift_land", GLOBE)
            .withLocation(location("adrift_land"))
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build());

    /** The far side of a world's globe, under its land, and the near one over it. Neither hides anything drawn later. */
    static final RenderPipeline SKY = VoidHeartPipelines.register(over("adrift_sky", GLOBE)
            .withLocation(location("adrift_sky"))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .build());

    static final RenderPipeline RIM = VoidHeartPipelines.register(over("adrift_sky", GLOBE)
            .withLocation(location("adrift_rim"))
            .withShaderDefine("NEAR_SIDE")
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .build());

    /** Plain colours that neither blend nor take the world's light, for the small things that stand on the land under its own sun. */
    public static final RenderType FIGURES = RenderType.create(MODID + "_war_figures", RenderSetup.builder(VoidHeartPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(location("war_figures"))
                    .withDepthStencilState(DepthStencilState.DEFAULT)
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withCull(true)
                    .build())).createRenderSetup());

    private WarPipelines()
    {
    }

    private static Identifier location(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "pipeline/" + name);
    }

    private static RenderPipeline.Builder over(String shader, BindGroupLayout bindings)
    {
        return RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(bindings)
                .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/" + shader))
                .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/" + shader))
                .withVertexBinding(0, OculusHologramPipeline.VERTEX_FORMAT)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(true);
    }
}
