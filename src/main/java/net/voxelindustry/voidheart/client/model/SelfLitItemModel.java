package net.voxelindustry.voidheart.client.model;

import com.google.common.base.Suppliers;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/** An item drawn in its own colours wherever it is. A model's {@code light_emission} spares it the dark, but not the shade its faces turn into. */
public final class SelfLitItemModel implements ItemModel
{
    private final ItemQuads             quads;
    private final ModelRenderProperties properties;
    private final Matrix4fc             transformation;
    private final Supplier<Vector3fc[]> extents;

    private SelfLitItemModel(List<BakedQuad> quads, ModelRenderProperties properties, Matrix4fc transformation)
    {
        this.quads = ItemQuads.split(quads);
        this.properties = properties;
        this.transformation = transformation;
        this.extents = Suppliers.memoize(() -> CuboidItemModelWrapper.computeExtents(quads));
    }

    static ItemModel of(ItemModel model, ModelModifier.AfterBakeItem.Context context)
    {
        if (!(context.sourceModel() instanceof CuboidItemModelWrapper.Unbaked source))
            return model;
        var baker = context.bakingContext().blockModelBaker();
        var resolved = baker.getModel(source.model());
        var slots = resolved.getTopTextureSlots();
        var quads = resolved.bakeTopGeometry(slots, baker, BlockModelRotation.IDENTITY).getAll().stream().map(SelfLitItemModel::lit).toList();
        return new SelfLitItemModel(quads, ModelRenderProperties.fromResolvedModel(baker, resolved, slots), context.transformation());
    }

    private static BakedQuad lit(BakedQuad quad)
    {
        var from = quad.materialInfo();
        var lit = new BakedQuad.MaterialInfo(from.sprite(), from.layer(), VoidHeartRenderTypes.selfLit(from.sprite().atlasLocation()), from.itemGlintRenderType(),
                from.itemGlintSpecialRenderType(), from.tintIndex(), from.shadeDirectionOverride(), from.lightEmission());
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), quad.packedUV0(), quad.packedUV1(), quad.packedUV2(),
                quad.packedUV3(), quad.direction(), lit);
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext, @Nullable ClientLevel level,
                       @Nullable ItemOwner owner, int seed)
    {
        output.appendModelIdentityElement(this);
        var layer = output.newLayer();
        layer.setExtents(extents);
        layer.setLocalTransform(transformation);
        properties.applyToLayer(layer, displayContext);
        layer.setQuads(quads);
    }
}
