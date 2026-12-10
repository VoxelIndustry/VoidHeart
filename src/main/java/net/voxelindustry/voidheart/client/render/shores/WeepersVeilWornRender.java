package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import eu.pb4.trinkets.api.TrinketSlotAccess;
import eu.pb4.trinkets.api.client.TrinketRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Weeper's Veil as worn: the pilgrim's black lace hung from the brow over the face, a little past the chin, with a track of blood under each eye. It
 * follows the head through {@link HumanoidModel#head}. One face in entity cutout, so the lace's holes show the face through and it takes the world's
 * light; it stands before the hat layer, or before a helmet when one is worn. Per frame: one quad for each wearer in view.
 */
public final class WeepersVeilWornRender implements TrinketRenderer
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "weepers_veil"), "main");

    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/weepers_veil_worn.png"));

    /** Where its face stands, in head pixels, -z being the front: before the hat layer's front at -4.5, or a helmet's at -5. */
    private static final float BARE_Z   = -4.75F;
    private static final float HELMED_Z = -5.25F;

    private final ModelPart root;

    public WeepersVeilWornRender(EntityRendererProvider.Context context)
    {
        root = context.bakeLayer(LAYER);
    }

    /** Nine pixels wide over the head's eight, from half a pixel over its crown to a pixel and a half under its chin. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("veil", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.5F, 0, 9, 10, 0, ModelBoxes.FRONT), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public void submit(ItemStack stack, TrinketSlotAccess slotReference, EntityModel<? extends LivingEntityRenderState> contextModel, PoseStack poseStack,
                       SubmitNodeCollector submit, int light, LivingEntityRenderState state, float limbAngle, float limbDistance)
    {
        // A Void Armor frame hides the face
        if (state.isInvisible || VoidArmorLook.framed(state) || !(contextModel instanceof HumanoidModel<?> humanoid))
            return;

        boolean helmed = state instanceof HumanoidRenderState humanoidState && !humanoidState.headEquipment.isEmpty();
        poseStack.pushPose();
        humanoid.root().translateAndRotate(poseStack);
        humanoid.head.translateAndRotate(poseStack);
        poseStack.translate(0, 0, (helmed ? HELMED_Z : BARE_Z) / 16F);
        submit.submitModelPart(root, poseStack, TYPE, light, LivingEntityRenderer.getOverlayCoords(state, 0), null);
        poseStack.popPose();
    }
}
