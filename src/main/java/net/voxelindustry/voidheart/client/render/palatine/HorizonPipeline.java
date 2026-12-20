package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The halls' far cells, the Seat and the abyss behind them, drawn opaque with the solid terrain. Positions are drawn
 * nearer than they lie so the far plane never cuts them, and the fragment shader writes the depth their true distance
 * gives, the same as the terrain's out to where the land ends, so terrain always stands in front and far masses hide each
 * other in the right order. Both faces are drawn: what is seen of a cell through its open side is its inner face.
 */
public final class HorizonPipeline
{
    /** Position in blocks or units from the mesh's origin with the face, then the light step in red: twelve bytes a vertex. */
    public static final VertexFormat VERTEX_FORMAT = VertexFormat.builder(0)
            .addAttribute("Position", GpuFormat.RGBA16_SINT)
            .addAttribute("Color", GpuFormat.RGBA8_UNORM)
            .build();
    public static final int VERTEX_BYTES = 12;

    public static final String FRAME_UNIFORM = "HorizonFrame";
    public static final String DRAW_UNIFORM = "HorizonDraw";

    private static final BindGroupLayout BINDINGS = BindGroupLayout.builder()
            .withUniform(FRAME_UNIFORM, UniformType.UNIFORM_BUFFER)
            .withUniform(DRAW_UNIFORM, UniformType.UNIFORM_BUFFER)
            .build();

    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/palatine_horizon"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BINDINGS)
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/palatine_horizon"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/palatine_horizon"))
            .withVertexBinding(0, VERTEX_FORMAT)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build();

    private HorizonPipeline()
    {
    }
}
