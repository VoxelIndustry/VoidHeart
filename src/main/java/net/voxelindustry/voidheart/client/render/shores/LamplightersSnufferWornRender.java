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
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Lamplighter's Snuffer as carried: tucked slantwise through the belt at the back, its knob behind the right shoulder blade and its bell hanging past
 * the left hip, mouth down. Leaned a little out from the back toward the bell, so the bell clears the legs as they swing. It follows the body through
 * {@link HumanoidModel#body}, standing off a chestplate when one is worn. Per frame: five boxes for each carrier in view.
 */
public final class LamplightersSnufferWornRender implements TrinketRenderer
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "lamplighters_snuffer"), "main");

    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/lamplighters_snuffer.png"));

    /** How far behind the body's middle its rod's middle runs, in body pixels: clear of the jacket layer, or of a chestplate. */
    private static final float BARE_Z  = 3.8F;
    private static final float ARMED_Z = 4.8F;
    /** Where along the back its middle crosses, a little right of the spine, and how far it leans from straight down, toward the left hip. */
    private static final float CROSS_X = -0.5F;
    private static final float CROSS_Y = 7.5F;
    private static final float LEAN    = 0.55F;
    /** How far its bell end stands further out from the back than its knob end. */
    private static final float TILT    = 0.1F;

    private final ModelPart root;

    public LamplightersSnufferWornRender(EntityRendererProvider.Context context)
    {
        root = context.bakeLayer(LAYER);
    }

    /** Its rod runs along +y from the knob to the bell, whose mouth is its +y end. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("snuffer",
                CubeListBuilder.create()
                        .texOffs(4, 0).addBox(-1, -7.5F, -1, 2, 2, 2, new CubeDeformation(-0.2F))
                        .texOffs(0, 0).addBox(-0.5F, -5.5F, -0.5F, 1, 9, 1, ModelBoxes.SUNK)
                        .texOffs(12, 0).addBox(-1, 3.5F, -1, 2, 1, 2)
                        .texOffs(0, 16).addBox(-1.5F, 4.5F, -1.5F, 3, 2, 3, ModelBoxes.SUNK)
                        .texOffs(12, 16).addBox(-2, 6.5F, -2, 4, 1, 4),
                PartPose.offsetAndRotation(CROSS_X, CROSS_Y, BARE_Z, TILT, 0, -LEAN));
        return LayerDefinition.create(mesh, 32, 32);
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
