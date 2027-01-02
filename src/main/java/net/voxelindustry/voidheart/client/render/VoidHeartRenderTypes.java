package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartRenderTypes
{
    /**
     * With Improved Transparency on, every blended render type is drawn in the order independent pass and must carry these, or the game crashes.
     * Additive ones say so to the shader, and the ones seen through terrain drop the depth test.
     */
    /**
     * Vanilla's {@code OIT_ENTITY_SNIPPET} without its 0.1 alpha cutout, which would clip the faint edges of textures our pipelines blend in full.
     */
    public static final RenderPipeline.Snippet OIT_ENTITY_SOFT_SNIPPET = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.LIGHTING)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .buildSnippet();

    private static final OitPipelineSet OIT_GLOW            = lightningOit("glow", true, false);
    private static final OitPipelineSet OIT_GLOW_THROUGH    = lightningOit("glow_through", true, true);
    private static final OitPipelineSet OIT_MARKER          = lightningOit("marker", false, false);
    private static final OitPipelineSet OIT_RADIANT         = VoidHeartPipelines.registerOit(eyesOit("radiant", true, false).build());
    private static final OitPipelineSet OIT_RADIANT_THROUGH = VoidHeartPipelines.registerOit(eyesOit("radiant_through", true, false).withoutDepthTest().build());
    private static final OitPipelineSet OIT_TINT            = VoidHeartPipelines.registerOit(eyesOit("tint", false, false).build());
    private static final OitPipelineSet OIT_SHIELD_RUNES    = VoidHeartPipelines.registerOit(eyesOit("shield_runes", true, true).build());
    private static final OitPipelineSet OIT_SILHOUETTE      = VoidHeartPipelines.registerOit(withDepth(eyesOit("silhouette", true, true),
            new DepthStencilState(CompareOp.LESS_THAN, false, 3.0F, 30.0F)).build());
    private static final OitPipelineSet OIT_SILHOUETTE_SEEN = VoidHeartPipelines.registerOit(eyesOit("silhouette_seen", false, true).withoutDepthTest().build());

    public static OitPipelineSet lightningOit(String name, boolean additive, boolean throughTerrain)
    {
        var base = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET).withCull(false);
        if (additive)
            base.withShaderDefine("OIT_ADDITIVE");
        var builder = OitPipelineSet.builder(MODID + "_" + name, base);
        if (throughTerrain)
            builder.withoutDepthTest();
        return VoidHeartPipelines.registerOit(builder.build());
    }

    private static OitPipelineSet.Builder eyesOit(String name, boolean additive, boolean cull)
    {
        var base = RenderPipeline.builder(OIT_ENTITY_SOFT_SNIPPET, RenderPipelines.EYES_SNIPPET).withCull(cull);
        if (additive)
            base.withShaderDefine("OIT_ADDITIVE");
        return OitPipelineSet.builder(MODID + "_" + name, base);
    }

    private static OitPipelineSet.Builder withDepth(OitPipelineSet.Builder builder, DepthStencilState depth)
    {
        return builder.withDepthBoundsModifier(stage -> stage.withDepthStencilState(depth))
                .withTransmittanceModifier(stage -> stage.withDepthStencilState(depth))
                .withAccumulateModifier(stage -> stage.withDepthStencilState(depth));
    }
    /**
     * Vanilla lightning (additive, position + color quads) without depth writes or culling.
     * Additive blending is order independent, so overlapping glow can't flicker as the camera moves
     * and quads re-sort, while terrain still hides it through the depth test.
     */
    private static final RenderPipeline GLOW_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());

    public static final RenderType GLOW = RenderType.create(MODID + "_glow", RenderSetup.builder(GLOW_PIPELINE).setOitPipelines(OIT_GLOW).createRenderSetup());

    /**
     * {@link #GLOW} that a place's fog thins only a third as fast, so a light carries further through it than the stone around it: the Still Depths'
     * Colony, followed by its glow down a fogged trench. The render distance's fog still ends it.
     */
    private static final Identifier FOG_PIERCING_SHADER = Identifier.fromNamespaceAndPath(MODID, "core/fog_piercing_glow");
    private static final RenderPipeline FOG_PIERCING_GLOW_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/fog_piercing_glow"))
            .withFragmentShader(FOG_PIERCING_SHADER)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());
    private static final OitPipelineSet OIT_FOG_PIERCING_GLOW = VoidHeartPipelines.registerOit(OitPipelineSet.builder(MODID + "_fog_piercing_glow",
            RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET).withFragmentShader(FOG_PIERCING_SHADER).withCull(false).withShaderDefine("OIT_ADDITIVE")).build());

    public static final RenderType FOG_PIERCING_GLOW = RenderType.create(MODID + "_fog_piercing_glow",
            RenderSetup.builder(FOG_PIERCING_GLOW_PIPELINE).setOitPipelines(OIT_FOG_PIERCING_GLOW).createRenderSetup());

    /**
     * {@link #FOG_PIERCING_GLOW} that the render distance's fog doesn't end, thinned only by a place's own fog and that slowly: a light seen from far
     * past the land that is drawn, as the Shores' thrones' sight is from the strand. The far plane, four times the render distance, still ends it.
     */
    private static final Identifier THRONE_LIGHT_SHADER = Identifier.fromNamespaceAndPath(MODID, "core/throne_light");
    private static final RenderPipeline THRONE_LIGHT_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/throne_light"))
            .withFragmentShader(THRONE_LIGHT_SHADER)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());
    private static final OitPipelineSet OIT_THRONE_LIGHT = VoidHeartPipelines.registerOit(OitPipelineSet.builder(MODID + "_throne_light",
            RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET).withFragmentShader(THRONE_LIGHT_SHADER).withCull(false).withShaderDefine("OIT_ADDITIVE")).build());

    public static final RenderType THRONE_LIGHT = RenderType.create(MODID + "_throne_light",
            RenderSetup.builder(THRONE_LIGHT_PIPELINE).setOitPipelines(OIT_THRONE_LIGHT).createRenderSetup());

    /**
     * Particles added to what is behind them instead of laid over it, so a cloud of them glows brighter where it is thick, as burning gas does,
     * and needs no sorting. They test depth without writing it.
     */
    private static final RenderPipeline GLOW_PARTICLE_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.PARTICLE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/glow_particle"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build());
    private static final OitPipelineSet OIT_GLOW_PARTICLE = VoidHeartPipelines.registerOit(OitPipelineSet.builder(MODID + "_glow_particle",
            RenderPipeline.builder(RenderPipelines.OIT_PARTICLE_SNIPPET).withShaderDefine("OIT_ADDITIVE")).build());

    public static final net.minecraft.client.particle.SingleQuadParticle.Layer GLOW_PARTICLES = new net.minecraft.client.particle.SingleQuadParticle.Layer(true,
            net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_PARTICLES, GLOW_PARTICLE_PIPELINE, OIT_GLOW_PARTICLE);

    /** Same glow, seen through terrain: for what is hidden by definition, such as a relay link a wall blocks. */
    private static final RenderPipeline GLOW_THROUGH_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/glow_through"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .build());

    public static final RenderType GLOW_THROUGH = RenderType.create(MODID + "_glow_through", RenderSetup.builder(GLOW_THROUGH_PIPELINE).setOitPipelines(OIT_GLOW_THROUGH).createRenderSetup());

    /**
     * Same quads blended over what is behind instead of added to it, so their hue survives on bright backgrounds.
     */
    private static final RenderPipeline MARKER_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/marker"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());

    public static final RenderType MARKER = RenderType.create(MODID + "_marker", RenderSetup.builder(MARKER_PIPELINE).setOitPipelines(OIT_MARKER).sortOnUpload().createRenderSetup());

    /**
     * Vanilla's emissive entity translucency, but writing depth: the walls of a Wraith Veil tunnel stand in for the stone they hide, so whatever is
     * behind them is hidden too and shows only as an Insight silhouette. Nearly opaque, so sorting barely matters.
     */
    private static final RenderPipeline SHADOW_REALM_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/shadow_realm"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("PER_FACE_LIGHTING")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .build());

    public static RenderType shadowRealm(Identifier texture)
    {
        return RenderType.create(MODID + "_shadow_realm", RenderSetup.builder(SHADOW_REALM_PIPELINE).setOitPipelines(RenderPipelines.OIT_ENTITY_EMISSIVE).withTexture("Sampler0", texture).useOverlay().sortOnUpload().createRenderSetup());
    }

    /**
     * The same walls opaque. Improved Transparency blends {@link #shadowRealm} by depth, so a nearly opaque wall would cover an Insight silhouette behind
     * it, where without it the silhouette is drawn over the wall afterwards. Fully shown walls use this instead: drawn in the solid pass, they write the
     * depth the silhouette tests against and leave it in front of them in the blend.
     */
    private static final RenderPipeline SHADOW_REALM_SOLID_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/shadow_realm_solid"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("PER_FACE_LIGHTING")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    public static RenderType shadowRealmSolid(Identifier texture)
    {
        return RenderType.create(MODID + "_shadow_realm_solid", RenderSetup.builder(SHADOW_REALM_SOLID_PIPELINE).withTexture("Sampler0", texture).useOverlay().createRenderSetup());
    }

    /**
     * Vanilla eyes, added rather than blended and drawn only where something nearer already covers it, so a mob shows through stone and nowhere else.
     * Depth is reversed in 26.3, so "behind" is LESS_THAN. The bias pulls the fragments toward the camera, so the mob's own body doesn't let its copy through.
     */
    private static final RenderPipeline SILHOUETTE_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/silhouette"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN, false, 3.0F, 30.0F))
            .build());

    /**
     * Wraith ink, a mark that spreads by time rather than by scale, see {@code wraith_ink.fsh}. Vanilla's entity vertex stage, opaque and
     * writing depth, with the timing mask beside the texture as vanilla's dissolve does. The ink takes world light, the glowing fronts and the
     * realm seen through its hole do not.
     */
    private static final RenderPipeline WRAITH_INK_PIPELINE = wraithInkPipeline("wraith_ink", false);

    /**
     * The other side of a wraith ink hole, seen from inside a Wraith Veil tunnel: the realm's wall around it.
     */
    private static final RenderPipeline WRAITH_MOUTH_PIPELINE = wraithInkPipeline("wraith_mouth", true);

    private static final Map<Identifier, RenderType> WRAITH_INK   = new HashMap<>();
    private static final Map<Identifier, RenderType> WRAITH_MOUTH = new HashMap<>();

    private static RenderPipeline wraithInkPipeline(String name, boolean mouth)
    {
        var builder = RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/" + name))
                .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/wraith_ink"))
                .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
                .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
                .withShaderDefine("NO_OVERLAY")
                .withShaderDefine("NO_CARDINAL_LIGHTING")
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withCull(false);
        if (mouth)
            builder.withShaderDefine("MOUTH");
        return VoidHeartPipelines.register(builder.build());
    }

    public static RenderType wraithInk(Identifier texture, Identifier mask)
    {
        return WRAITH_INK.computeIfAbsent(mask, key -> RenderType.create(MODID + "_wraith_ink",
                RenderSetup.builder(WRAITH_INK_PIPELINE).withTexture("Sampler0", texture).withTexture("DissolveMaskSampler", mask).useLightmap().createRenderSetup()));
    }

    public static RenderType wraithMouth(Identifier texture, Identifier mask)
    {
        return WRAITH_MOUTH.computeIfAbsent(mask, key -> RenderType.create(MODID + "_wraith_mouth",
                RenderSetup.builder(WRAITH_MOUTH_PIPELINE).withTexture("Sampler0", texture).withTexture("DissolveMaskSampler", mask).useLightmap().createRenderSetup()));
    }

    private static final RenderPipeline SELF_LIT_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/self_lit_item"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build());

    private static final Map<Identifier, RenderType> SELF_LIT = new HashMap<>();

    /** An item's quads in the colours of its texture, shaded by neither the world nor the way they face. */
    public static synchronized RenderType selfLit(Identifier atlas)
    {
        return SELF_LIT.computeIfAbsent(atlas, key -> RenderType.create(MODID + "_self_lit_item",
                RenderSetup.builder(SELF_LIT_PIPELINE).withTexture("Sampler0", atlas).setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE).createRenderSetup()));
    }

    /**
     * The view through a temple door's hole into its sanctum, see {@code sanctum_window.fsh}. Its own vertex stage hands the fragments their view ray
     * and place on the door; the ink's mask keeps it to the hole. Opaque and writing depth, lit by its own braziers rather than the world.
     */
    private static final RenderPipeline SANCTUM_WINDOW_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/sanctum_window"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/sanctum_window"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/sanctum_window"))
            .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    /**
     * A raised wraith's husk, see {@code wraith_husk.fsh}: any mob's model and texture refilled with wraith ink, smoke from the Wraith Veil's realm
     * drifting inside. Opaque cutout writing depth, ignoring world light. Its own vertex stage hands the fragments the view, the normal and the body's
     * feet and height, the last two carried in the overlay coordinates.
     */
    private static final RenderPipeline WRAITH_HUSK_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/wraith_husk"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/wraith_husk"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/wraith_husk"))
            .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    private static final Map<Identifier, RenderType> WRAITH_HUSK = new HashMap<>();

    public static RenderType wraithHusk(Identifier texture)
    {
        return WRAITH_HUSK.computeIfAbsent(texture, key -> RenderType.create(MODID + "_wraith_husk",
                RenderSetup.builder(WRAITH_HUSK_PIPELINE).withTexture("Sampler0", key).withTexture("DissolveMaskSampler", WraithInk.SMOKE).createRenderSetup()));
    }

    /**
     * The channels of Chthonian and Firmament armour, see {@code armour_void.fsh}: the void held to the screen in them, and Firmament's power lines.
     * Drawn over the armour's own pass on the same model, so it tests depth without writing it, and takes the armour's view offset so the two meet
     * exactly. Opaque and lit by no world light; unculled, as armour is.
     */
    private static final RenderPipeline ARMOUR_VOID_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/armour_void"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/armour_void"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/armour_void"))
            .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());

    private static final Map<Identifier, RenderType> ARMOUR_VOID = new HashMap<>();

    public static RenderType armourVoid(Identifier channels)
    {
        return ARMOUR_VOID.computeIfAbsent(channels, key -> RenderType.create(MODID + "_armour_void",
                RenderSetup.builder(ARMOUR_VOID_PIPELINE).withTexture("Sampler0", key)
                        .withTexture("DissolveMaskSampler", AbstractEndPortalRenderer.END_PORTAL_LOCATION)
                        .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).createRenderSetup()));
    }

    /**
     * The skin a player stepped out of, see {@code shed_skin.fsh}: vanilla's entity cutout, lit and opaque, with holes that open as it is torn. Unculled, as
     * its inside is seen through them.
     */
    private static final RenderPipeline SHED_SKIN_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/shed_skin"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/second_heart_dissolve"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/shed_skin"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
            .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    private static final Map<Identifier, RenderType> SHED_SKIN = new HashMap<>();

    public static RenderType shedSkin(Identifier skin)
    {
        return SHED_SKIN.computeIfAbsent(skin, key -> RenderType.create(MODID + "_shed_skin", RenderSetup.builder(SHED_SKIN_PIPELINE)
                .withTexture("Sampler0", key)
                .withTexture("DissolveMaskSampler", Identifier.fromNamespaceAndPath(MODID, "textures/entity/body/shed_skin_holes.png"))
                .useLightmap().useOverlay().createRenderSetup()));
    }

    /**
     * What grows at the Seat's foot, see {@code quickening_void.fsh}: its body a hole of stars held to the screen with a pale rim along its edges, its crystal
     * black facets with a sheen. Both light themselves, since it is fought in the dark; opaque and unculled, its dissolving cut out.
     */
    private static final RenderPipeline QUICKENING_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/quickening_void"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/quickening_void"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/quickening_void"))
            .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    public static final RenderType QUICKENING = RenderType.create(MODID + "_quickening_void",
            RenderSetup.builder(QUICKENING_PIPELINE).withTexture("Sampler0", Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/quickening.png"))
                    .withTexture("DissolveMaskSampler", AbstractEndPortalRenderer.END_PORTAL_LOCATION).createRenderSetup());

    private static final Identifier SANCTUM_HALL = Identifier.fromNamespaceAndPath(MODID, "textures/misc/sanctum_window.png");
    private static final Map<Identifier, RenderType> SANCTUM_WINDOW = new HashMap<>();

    public static RenderType sanctumWindow(Identifier mask)
    {
        return SANCTUM_WINDOW.computeIfAbsent(mask, key -> RenderType.create(MODID + "_sanctum_window",
                RenderSetup.builder(SANCTUM_WINDOW_PIPELINE).withTexture("Sampler0", SANCTUM_HALL).withTexture("DissolveMaskSampler", mask).createRenderSetup()));
    }

    /**
     * An Abyss Well's mirror, see {@code abyss_well.fsh}: the abyss traced behind it, the picture drawn on it, and once open the threshold it leads to.
     * The window's own vertex stage hands the fragments their view ray and place from the mirror's middle. Opaque, writing depth and lit by nothing.
     */
    private static final RenderPipeline ABYSS_WELL_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/abyss_well"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/sanctum_window"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/abyss_well"))
            .withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    private static final Identifier PALATINE_VIEW = Identifier.fromNamespaceAndPath(MODID, "textures/misc/palatine_threshold.png");

    /** A mirror's render type, made once with the picture it shows. */
    public static RenderType abyssWell(Identifier picture)
    {
        return RenderType.create(MODID + "_abyss_well",
                RenderSetup.builder(ABYSS_WELL_PIPELINE).withTexture("Sampler0", PALATINE_VIEW).withTexture("DissolveMaskSampler", picture).createRenderSetup());
    }

    /**
     * A nursery's mouth with its star alight, see {@code star_mouth.fsh}. Its own vertex stage unpacks what the star is from the vertices, whose usual
     * meanings none of it keeps, so it reads no texture. Opaque, writing depth and lit by nothing.
     */
    public static final RenderType STAR_MOUTH = RenderType.create(MODID + "_star_mouth", RenderSetup.builder(
            VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/star_mouth"))
                    .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/star_mouth"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/star_mouth"))
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withCull(false)
                    .build())).withTexture("Sampler0", AbstractEndPortalRenderer.END_PORTAL_LOCATION).createRenderSetup());

    /** {@link #STAR_MOUTH} torn open in the air, standing any way round and seen from both sides. */
    public static final RenderType STAR_MOUTH_TORN = RenderType.create(MODID + "_star_mouth_torn", RenderSetup.builder(
            VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/star_mouth_torn"))
                    .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/star_mouth"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/star_mouth"))
                    .withShaderDefine("TORN")
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withCull(false)
                    .build())).withTexture("Sampler0", AbstractEndPortalRenderer.END_PORTAL_LOCATION).createRenderSetup());

    /**
     * What runs under a nursery's glass, see {@code star_thread.vsh}: solid, at the depth of the glass it is seen through, so it shows over {@link #STAR_MOUTH}
     * whichever of the two is drawn first.
     */
    public static final RenderType STAR_THREAD = RenderType.create(MODID + "_star_thread", RenderSetup.builder(
            VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/star_thread"))
                    .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/star_thread"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/star_thread"))
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withCull(false)
                    .build())).withTexture("Sampler0", AbstractEndPortalRenderer.END_PORTAL_LOCATION).createRenderSetup());

    /** Where the eye stands from the middle of the glass {@link #STAR_MOUTH_STAGED} draws next. */
    private static final Vector3f STAR_STAGE_EYE = new Vector3f();

    /**
     * {@link #STAR_MOUTH} in a picture of a screen, where a place is given in pixels and there is no camera to trace from: the eye comes as the texture
     * transform's translation, set by {@link #stageStar} for each picture before it is drawn.
     */
    public static final RenderType STAR_MOUTH_STAGED = RenderType.create(MODID + "_star_mouth_staged", RenderSetup.builder(
            VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/star_mouth_staged"))
                    .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/star_mouth"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/star_mouth"))
                    .withShaderDefine("STAGED")
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withCull(false)
                    .build())).withTexture("Sampler0", AbstractEndPortalRenderer.END_PORTAL_LOCATION)
            .setTextureTransform(new TextureTransform(MODID + "_star_stage", () -> new Matrix4f().translation(STAR_STAGE_EYE))).createRenderSetup());

    /** Has {@link #STAR_MOUTH_STAGED} seen from here, in blocks from the middle of its glass. One picture is drawn before the next is laid out. */
    public static void stageStar(float eyeX, float eyeY, float eyeZ)
    {
        STAR_STAGE_EYE.set(eyeX, eyeY, eyeZ);
    }

    private static final Identifier SILHOUETTE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/insight_silhouette.png");

    public static final RenderType SILHOUETTE = RenderType.create(MODID + "_silhouette",
            RenderSetup.builder(SILHOUETTE_PIPELINE).setOitPipelines(OIT_SILHOUETTE).withTexture("Sampler0", SILHOUETTE_TEXTURE).createRenderSetup());

    private static final RenderPipeline SILHOUETTE_SEEN_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/silhouette_seen"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build());

    /** {@link #SILHOUETTE} wherever the mob stands, walls or not, for one the game draws nothing of, as an invisible one: blended, so the sky can't wash it white. */
    public static final RenderType SILHOUETTE_SEEN = RenderType.create(MODID + "_silhouette_seen",
            RenderSetup.builder(SILHOUETTE_SEEN_PIPELINE).setOitPipelines(OIT_SILHOUETTE_SEEN).withTexture("Sampler0", SILHOUETTE_TEXTURE).createRenderSetup());

    /**
     * Vanilla eyes added rather than blended: vanilla's translucent eyes darken what is behind a tile's faint ground, where runes should only ever brighten.
     * Back faces stay culled, so a convex hull of these never overlaps itself.
     */
    private static final RenderPipeline SHIELD_RUNES_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/shield_runes"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build());

    /**
     * A texture added to what is behind it, never writing depth and never culled: the corona, halo and cover of a Klein Star. Like {@link #GLOW} with a
     * texture, so its layers cross and overlap in any order without flicker, and its vertex alpha fades it.
     */
    private static final RenderPipeline RADIANT_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/radiant"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());

    private static final Map<Identifier, RenderType> RADIANT = new HashMap<>();

    public static RenderType radiant(Identifier texture)
    {
        return RADIANT.computeIfAbsent(texture, key -> RenderType.create(MODID + "_radiant",
                RenderSetup.builder(RADIANT_PIPELINE).setOitPipelines(OIT_RADIANT).withTexture("Sampler0", key).createRenderSetup()));
    }

    /**
     * {@link #radiant} seen through terrain, for what shows faintly behind walls, such as ley lines revealed by a divining rod.
     */
    private static final RenderPipeline RADIANT_THROUGH_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/radiant_through"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .build());

    private static final Map<Identifier, RenderType> RADIANT_THROUGH = new HashMap<>();

    public static RenderType radiantThrough(Identifier texture)
    {
        return RADIANT_THROUGH.computeIfAbsent(texture, key -> RenderType.create(MODID + "_radiant_through",
                RenderSetup.builder(RADIANT_THROUGH_PIPELINE).setOitPipelines(OIT_RADIANT_THROUGH).withTexture("Sampler0", key).createRenderSetup()));
    }

    /**
     * {@link #radiant} blended over what is behind instead of added to it, so a dark tint under a glow keeps its hue against a bright sky.
     */
    private static final RenderPipeline TINT_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/tint"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());

    private static final Map<Identifier, RenderType> TINT = new HashMap<>();

    public static RenderType tint(Identifier texture)
    {
        return TINT.computeIfAbsent(texture, key -> RenderType.create(MODID + "_tint",
                RenderSetup.builder(TINT_PIPELINE).setOitPipelines(OIT_TINT).withTexture("Sampler0", key).sortOnUpload().createRenderSetup()));
    }

    /**
     * The sphere of a void energy field, see {@code field_shell.fsh}: blended over what is behind, never writing depth, seen from inside and out. Its own
     * vertex stage reads its place on the sphere from the texture coordinates and its radius and drift from the overlay's.
     */
    private static final Identifier FIELD_SHELL_SHADER = Identifier.fromNamespaceAndPath(MODID, "core/field_shell");
    private static final RenderPipeline FIELD_SHELL_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/field_shell"))
            .withVertexShader(FIELD_SHELL_SHADER)
            .withFragmentShader(FIELD_SHELL_SHADER)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());
    private static final OitPipelineSet OIT_FIELD_SHELL = VoidHeartPipelines.registerOit(OitPipelineSet.builder(MODID + "_field_shell",
            RenderPipeline.builder(OIT_ENTITY_SOFT_SNIPPET, RenderPipelines.EYES_SNIPPET).withVertexShader(FIELD_SHELL_SHADER).withFragmentShader(FIELD_SHELL_SHADER)
                    .withCull(false)).build());

    /** The shader reads no texture; the pipeline's sampler still has to be given one. */
    public static final RenderType FIELD_SHELL = RenderType.create(MODID + "_field_shell", RenderSetup.builder(FIELD_SHELL_PIPELINE).setOitPipelines(OIT_FIELD_SHELL)
            .withTexture("Sampler0", AbstractEndPortalRenderer.END_PORTAL_LOCATION).createRenderSetup());

    private static final RenderPipeline FIELD_SHELL_STAGED_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/field_shell_staged"))
            .withVertexShader(FIELD_SHELL_SHADER)
            .withFragmentShader(FIELD_SHELL_SHADER)
            .withShaderDefine("STAGED")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());
    private static final OitPipelineSet OIT_FIELD_SHELL_STAGED = VoidHeartPipelines.registerOit(OitPipelineSet.builder(MODID + "_field_shell_staged",
            RenderPipeline.builder(OIT_ENTITY_SOFT_SNIPPET, RenderPipelines.EYES_SNIPPET).withVertexShader(FIELD_SHELL_SHADER).withFragmentShader(FIELD_SHELL_SHADER)
                    .withShaderDefine("STAGED").withCull(false)).build());

    /** {@link #FIELD_SHELL} in a research scene's picture, which has no perspective and no fog: each vertex's normal is the way to the viewer. */
    public static final RenderType FIELD_SHELL_STAGED = RenderType.create(MODID + "_field_shell_staged", RenderSetup.builder(FIELD_SHELL_STAGED_PIPELINE)
            .setOitPipelines(OIT_FIELD_SHELL_STAGED).withTexture("Sampler0", AbstractEndPortalRenderer.END_PORTAL_LOCATION).createRenderSetup());

    /**
     * The vision over the Shores' sea, see {@code throne_vision.fsh}: a sheet drawn far past the land that no fog thins, shown texel by texel as its
     * mask says the haze parts, the vertex alpha carrying how far it has. The body is blended over the sky, haze still clinging at the parting's front,
     * and its light added over it.
     */
    private static final Identifier THRONE_VISION_SHADER = Identifier.fromNamespaceAndPath(MODID, "core/throne_vision");

    private enum VisionLayer
    {
        BODY,
        LIGHT,
        HAZE
    }

    private static RenderPipeline throneVisionPipeline(String name, VisionLayer layer)
    {
        var builder = RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET, RenderPipelines.EYES_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/" + name))
                .withFragmentShader(THRONE_VISION_SHADER)
                .withColorTargetState(new ColorTargetState(layer == VisionLayer.LIGHT ? BlendFunction.LIGHTNING : BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                .withCull(false);
        visionLayer(builder, layer);
        return VoidHeartPipelines.register(builder.build());
    }

    private static OitPipelineSet throneVisionOit(String name, VisionLayer layer)
    {
        var base = RenderPipeline.builder(OIT_ENTITY_SOFT_SNIPPET, RenderPipelines.EYES_SNIPPET)
                .withFragmentShader(THRONE_VISION_SHADER)
                .withCull(false);
        visionLayer(base, layer);
        if (layer == VisionLayer.LIGHT)
            base.withShaderDefine("OIT_ADDITIVE");
        return VoidHeartPipelines.registerOit(OitPipelineSet.builder(MODID + "_" + name, base).build());
    }

    private static void visionLayer(RenderPipeline.Builder builder, VisionLayer layer)
    {
        if (layer == VisionLayer.HAZE)
            builder.withShaderDefine("NO_MASK");
        else
            builder.withBindGroupLayout(BindGroupLayouts.DISSOLVE_MASK_SAMPLER);
        if (layer == VisionLayer.BODY)
            builder.withShaderDefine("HAZE_FRINGE");
    }

    private static final RenderPipeline THRONE_VISION_PIPELINE       = throneVisionPipeline("throne_vision", VisionLayer.BODY);
    private static final RenderPipeline THRONE_VISION_LIGHT_PIPELINE = throneVisionPipeline("throne_vision_light", VisionLayer.LIGHT);
    private static final RenderPipeline THRONE_VISION_HAZE_PIPELINE  = throneVisionPipeline("throne_vision_haze", VisionLayer.HAZE);
    private static final OitPipelineSet OIT_THRONE_VISION            = throneVisionOit("throne_vision", VisionLayer.BODY);
    private static final OitPipelineSet OIT_THRONE_VISION_LIGHT      = throneVisionOit("throne_vision_light", VisionLayer.LIGHT);
    private static final OitPipelineSet OIT_THRONE_VISION_HAZE       = throneVisionOit("throne_vision_haze", VisionLayer.HAZE);

    /** The haze's banks over the vision, blended over it and faded by their vertex alpha. */
    public static RenderType throneVisionHaze(Identifier texture)
    {
        return RenderType.create(MODID + "_throne_vision_haze", RenderSetup.builder(THRONE_VISION_HAZE_PIPELINE).setOitPipelines(OIT_THRONE_VISION_HAZE)
                .withTexture("Sampler0", texture).sortOnUpload().createRenderSetup());
    }

    public static RenderType throneVision(Identifier texture, Identifier mask)
    {
        return RenderType.create(MODID + "_throne_vision", RenderSetup.builder(THRONE_VISION_PIPELINE).setOitPipelines(OIT_THRONE_VISION)
                .withTexture("Sampler0", texture).withTexture("DissolveMaskSampler", mask).createRenderSetup());
    }

    public static RenderType throneVisionLight(Identifier texture, Identifier mask)
    {
        return RenderType.create(MODID + "_throne_vision_light", RenderSetup.builder(THRONE_VISION_LIGHT_PIPELINE).setOitPipelines(OIT_THRONE_VISION_LIGHT)
                .withTexture("Sampler0", texture).withTexture("DissolveMaskSampler", mask).createRenderSetup());
    }

    private static final Identifier SHIELD_RUNES_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shield_runes.png");

    public static final RenderType SHIELD_RUNES = RenderType.create(MODID + "_shield_runes",
            RenderSetup.builder(SHIELD_RUNES_PIPELINE).setOitPipelines(OIT_SHIELD_RUNES).withTexture("Sampler0", SHIELD_RUNES_TEXTURE).createRenderSetup());
}
