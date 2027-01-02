package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the far side of a conquest portal is drawn with: its land and sky as meshes of their own, and bodies through {@link #body}. */
public final class GatePipelines
{
    static final String DOOR_UNIFORM = "ConquestDoor", BLOCKS_SAMPLER = "Blocks";
    /** How many portals may show bodies at once. */
    static final int    SLOTS        = 4;

    private static final VertexFormat FORMAT = VertexFormat.builder(0)
            .addAttribute("Position", GpuFormat.RGB32_FLOAT)
            .addAttribute("Tint", GpuFormat.RGBA8_UNORM)
            .addAttribute("Marks", GpuFormat.RGBA8_UINT)
            .addAttribute("Own", GpuFormat.R32_FLOAT)
            .addAttribute("Sprite", GpuFormat.RGBA16_UNORM)
            .build();

    static final RenderPipeline LAND = over("conquest_door_land", BindGroupLayout.builder()
            .withUniform(DOOR_UNIFORM, UniformType.UNIFORM_BUFFER)
            .withUniform(BLOCKS_SAMPLER, UniformType.COMBINED_IMAGE_SAMPLER)
            .build());

    static final RenderPipeline SKY = over("conquest_door_sky", BindGroupLayout.builder()
            .withUniform(DOOR_UNIFORM, UniformType.UNIFORM_BUFFER)
            .build());

    private static final RenderPipeline BODY = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/conquest_door_body"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/conquest_door_body"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/conquest_door_body"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    /** What each slot's bodies are told of their portal, read as they are drawn later in the frame. */
    private static final Matrix4f[]                    DOORS  = new Matrix4f[SLOTS];
    private static final Map<Identifier, RenderType[]> BODIES = new HashMap<>();

    private GatePipelines()
    {
    }

    private static RenderPipeline over(String shader, BindGroupLayout bindings)
    {
        return VoidHeartPipelines.register(RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/" + shader))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(bindings)
                .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/" + shader))
                .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/" + shader))
                .withVertexBinding(0, FORMAT)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT)
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withCull(false)
                .build());
    }

    static void tell(int slot, Matrix4f door)
    {
        DOORS[slot] = door;
    }

    /** Draws a texture on whoever is beyond the portal of a slot. */
    static @Nullable RenderType body(@Nullable Identifier texture, int slot)
    {
        if (texture == null)
            return null;
        var types = BODIES.computeIfAbsent(texture, key -> new RenderType[SLOTS]);
        if (types[slot] == null)
            types[slot] = RenderType.create(MODID + "_conquest_door_body", RenderSetup.builder(BODY)
                    .withTexture("Sampler0", texture)
                    .setTextureTransform(new TextureTransform("voidheart_conquest_door_" + slot, () -> new Matrix4f(DOORS[slot])))
                    .createRenderSetup());
        return types[slot];
    }
}
