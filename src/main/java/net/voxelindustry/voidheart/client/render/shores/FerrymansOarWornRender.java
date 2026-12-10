package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import eu.pb4.trinkets.api.TrinketSlotAccess;
import eu.pb4.trinkets.api.client.TrinketRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Ferryman's Oar as carried: slung across the back from the left hip to over the right shoulder, its stained blade standing up behind the head. A
 * shorter cut of the Ferryman's own oar, from its texture, its boxes keeping their sides so each face takes the same corner of it. It follows the body
 * through {@link HumanoidModel#body}, standing off the back, or off a chestplate when one is worn. Per frame: six boxes for each carrier in view.
 */
public final class FerrymansOarWornRender implements TrinketRenderer
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "ferrymans_oar"), "main");

    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/ferryman_oar.png"));

    /** How far behind the body's middle its shaft runs, in body pixels: clear of the jacket layer, or of a chestplate. */
    private static final float BARE_Z   = 3.6F;
    private static final float ARMED_Z  = 4.6F;
    /** How far from straight up it leans, toward the right shoulder, and where along the back it crosses. */
    private static final float LEAN     = 0.62F;
    private static final float CROSS_Y  = 6;

    private final ModelPart root;

    public FerrymansOarWornRender(EntityRendererProvider.Context context)
    {
        root = context.bakeLayer(LAYER);
    }

    /** Its shaft runs along +y toward its blade, thin across x as the Ferryman holds it; turned, the blade lies flat to the back, its end up. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("oar",
                CubeListBuilder.create()
                        .texOffs(10, 0).addBox(-1.5F, -12, -1.5F, 3, 2, 3, new CubeDeformation(-0.3F))
                        .texOffs(0, 0).addBox(-1, -10, -1, 2, 22, 2, new CubeDeformation(-0.25F))
                        .texOffs(10, 6).addBox(-1.5F, 12, -1.5F, 3, 1, 3, new CubeDeformation(-0.3F))
                        .texOffs(24, 0).addBox(-0.5F, 13, -2, 1, 3, 4, ModelBoxes.SUNK)
                        .texOffs(24, 10).addBox(-0.5F, 16, -3.5F, 1, 9, 7)
                        .texOffs(24, 32).addBox(-0.5F, 25, -3, 1, 1, 6, ModelBoxes.SUNK),
                // Blade up, its end over the right shoulder, its broad faces to the back
                PartPose.offsetAndRotation(0, CROSS_Y, BARE_Z, 0, Mth.HALF_PI, Mth.PI + LEAN));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void submit(ItemStack stack, TrinketSlotAccess slotReference, EntityModel<? extends LivingEntityRenderState> contextModel, PoseStack poseStack,
                       SubmitNodeCollector submit, int light, LivingEntityRenderState state, float limbAngle, float limbDistance)
    {
        // A Void Armor frame covers the back
        if (state.isInvisible || VoidArmorLook.framed(state) || !(contextModel instanceof HumanoidModel<?> humanoid))
            return;

        boolean armed = state instanceof HumanoidRenderState humanoidState && !humanoidState.chestEquipment.isEmpty();
        poseStack.pushPose();
        humanoid.root().translateAndRotate(poseStack);
        humanoid.body.translateAndRotate(poseStack);
        // Its part is shared by every carrier and drawn later, so it is stood off a chestplate here rather than by moving it
        if (armed)
            poseStack.translate(0, 0, (ARMED_Z - BARE_Z) / 16F);
        submit.submitModelPart(root, poseStack, TYPE, light, LivingEntityRenderer.getOverlayCoords(state, 0), null);
        poseStack.popPose();
    }
}
