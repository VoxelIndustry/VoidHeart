package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MeshView;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhase;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.mixin.client.RenderSetupTexturesAccessor;
import net.voxelindustry.voidheart.mixin.client.RenderTypeStateAccessor;
import net.voxelindustry.voidheart.mixin.client.TextureBindingAccessor;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Function;

/**
 * Passes a body's submits on, with every textured model, model part, item and custom geometry swapped to a render type of its caller's for the texture it
 * draws. What the caller has none for, such as glints and outlines, is left out.
 */
public class RetypingCollector implements SubmitNodeCollector
{
    private final SubmitNodeCollector                        root;
    private final OrderedSubmitNodeCollector                 delegate;
    private final Function<RenderType, @Nullable RenderType> types;
    private final boolean                                    bare;

    /** @param bare whether a body's shadow, name, flames and leashes are left out as well */
    public RetypingCollector(SubmitNodeCollector root, boolean bare, Function<RenderType, @Nullable RenderType> types)
    {
        this(root, root, bare, types);
    }

    private RetypingCollector(SubmitNodeCollector root, OrderedSubmitNodeCollector delegate, boolean bare, Function<RenderType, @Nullable RenderType> types)
    {
        this.root = root;
        this.delegate = delegate;
        this.bare = bare;
        this.types = types;
    }

    /** The texture a render type draws a body with, or null for a glint, an outline or one without any. */
    public static @Nullable Identifier textureOf(RenderType type)
    {
        if (type.isOutline() || type.pipeline().getLocation().getPath().contains("glint"))
            return null;
        var setup = (RenderSetupTexturesAccessor) (Object) ((RenderTypeStateAccessor) type).voidheart$state();
        var binding = setup.voidheart$textures().get("Sampler0");
        if (binding == null)
            return null;
        var texture = ((TextureBindingAccessor) binding).voidheart$location();
        return texture.getPath().contains("glint") ? null : texture;
    }

    @Override
    public OrderedSubmitNodeCollector order(int order)
    {
        return new RetypingCollector(root, root.order(order), bare, types);
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
                                int tintedColor, @Nullable UvMapping uvMapping, int outlineColor)
    {
        var swapped = types.apply(renderType);
        if (swapped != null)
            delegate.submitModel(model, state, poseStack, swapped, lightCoords, overlayCoords, tintedColor, uvMapping, 0);
    }

    @Override
    public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer renderer)
    {
        var swapped = types.apply(renderType);
        if (swapped != null)
            delegate.submitCustomGeometry(poseStack, swapped, renderer);
    }

    @Override
    public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor,
                           int[] tintLayers, ItemQuads quads, ItemStackRenderState.FoilType foilType)
    {
        submitItemQuads(poseStack, lightCoords, overlayCoords, tintLayers, quads.all());
    }

    private void submitItemQuads(PoseStack poseStack, int lightCoords, int overlayCoords, int[] tintLayers, List<BakedQuad> quads)
    {
        var byType = new LinkedHashMap<RenderType, List<BakedQuad>>();
        for (var quad : quads)
        {
            var swapped = types.apply(quad.materialInfo().itemRenderType());
            if (swapped != null)
                byType.computeIfAbsent(swapped, key -> new ArrayList<>()).add(quad);
        }
        for (var entry : byType.entrySet())
        {
            var group = entry.getValue();
            delegate.submitCustomGeometry(poseStack, entry.getKey(), (pose, buffer) ->
            {
                var instance = new QuadInstance();
                instance.setLightCoords(lightCoords);
                instance.setOverlayCoords(overlayCoords);
                for (var quad : group)
                {
                    var material = quad.materialInfo();
                    int tint = material.isTinted() && material.tintIndex() >= 0 && material.tintIndex() < tintLayers.length ? tintLayers[material.tintIndex()] : -1;
                    instance.setColor(tint);
                    buffer.putBakedQuad(pose, quad, instance);
                }
            });
        }
    }

    @Override
    public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor,
                           int[] tintLayers, ItemQuads quads, MeshView mesh, ItemStackRenderState.FoilType foilType)
    {
        if (mesh.size() == 0)
        {
            submitItem(poseStack, displayContext, lightCoords, overlayCoords, outlineColor, tintLayers, quads, foilType);
            return;
        }
        submitItemQuads(poseStack, lightCoords, overlayCoords, tintLayers, quads.all());

        // Geometry a model emits through Fabric can be absent from the vanilla quads. It is copied, since the view only lives for this call,
        // lit and tinted as the item's own quads are, then written straight out so its vertex colours survive
        var copy = Renderer.get().mutableMesh();
        mesh.outputTo(copy.emitter());
        var drawn = new LinkedHashSet<RenderType>();
        copy.forEachMutable(quad ->
        {
            quad.minLightmap(quad.emissive() ? LightCoordsUtil.FULL_BRIGHT : lightCoords);
            int tint = quad.tintIndex();
            if (tint >= 0 && tint < tintLayers.length)
                quad.multiplyColor(tintLayers[tint]);
            drawn.add(quad.itemRenderType());
        });
        var held = copy.immutableCopy();
        for (var type : drawn)
        {
            var swapped = types.apply(type);
            if (swapped == null)
                continue;
            delegate.submitCustomGeometry(poseStack, swapped, (pose, buffer) -> held.forEach(quad ->
            {
                if (quad.itemRenderType() == type)
                    quad.buffer(overlayCoords, pose, buffer);
            }));
        }
    }

    @Override
    public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords,
                                           int overlayCoords, int tintedColor, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay)
    {
        delegate.submitCrumblingOverlay(model, state, poseStack, renderType, lightCoords, overlayCoords, tintedColor, crumblingOverlay);
    }

    @Override
    public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces)
    {
        if (!bare)
            delegate.submitShadow(poseStack, radius, pieces);
    }

    @Override
    public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough, int lightCoords,
                              CameraRenderState camera)
    {
        if (!bare)
            delegate.submitNameTag(poseStack, nameTagAttachment, offset, name, seeThrough, lightCoords, camera);
    }

    @Override
    public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode,
                           int lightCoords, int color, int backgroundColor, int outlineColor)
    {
        delegate.submitText(poseStack, x, y, string, dropShadow, displayMode, lightCoords, color, backgroundColor, outlineColor);
    }

    @Override
    public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode displayMode, int lightCoords)
    {
        delegate.submitTextBackground(poseStack, x0, y0, x1, y1, color, displayMode, lightCoords);
    }

    @Override
    public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation)
    {
        if (!bare)
            delegate.submitFlame(poseStack, renderState, rotation);
    }

    @Override
    public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState)
    {
        if (!bare)
            delegate.submitLeash(poseStack, leashState);
    }

    @Override
    public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState, int outlineColor)
    {
        delegate.submitMovingBlock(poseStack, movingBlockRenderState, outlineColor);
    }

    @Override
    public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords,
                                 int overlayCoords, int outlineColor)
    {
        delegate.submitBlockModel(poseStack, renderType, parts, tintLayers, lightCoords, overlayCoords, outlineColor);
    }

    @Override
    public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean isBlockTranslucent)
    {
        delegate.submitBreakingBlockModel(poseStack, parts, progress, isBlockTranslucent);
    }

    @Override
    public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain)
    {
        delegate.submitShapeOutline(poseStack, shape, renderType, color, width, afterTerrain);
    }

    @Override
    public void submitQuadParticleGroup(QuadParticleRenderState particles)
    {
        delegate.submitQuadParticleGroup(particles);
    }

    @Override
    public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop)
    {
        delegate.submitGizmoPrimitives(group, camera, onTop);
    }

    @Override
    public <T extends SubmitNode> void submitCustom(SubmitRenderPhase<T> phase, T node)
    {
        delegate.submitCustom(phase, node);
    }
}
