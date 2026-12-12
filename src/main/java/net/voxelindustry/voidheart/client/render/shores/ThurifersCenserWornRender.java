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

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Thurifer's Censer as carried: a small gold censer hung on a short chain from the belt at the front of the left hip, its pierced lid over a wider
 * bowl, embers glowing through the lid's holes. It follows the body through {@link HumanoidModel#body}, standing off a chestplate when one is worn, and
 * ends at the body's bottom so the legs swing clear of it. Per frame: four boxes for each carrier in view, drawn twice, the second pass the embers.
 */
public final class ThurifersCenserWornRender implements TrinketRenderer
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "thurifers_censer"), "main");

    private static final RenderType TYPE      = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/thurifers_censer.png"));
    private static final RenderType GLOW_TYPE = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/thurifers_censer_glow.png"));

    /** How far before the body's middle the censer's middle hangs, in body pixels: clear of the jacket layer, or of a chestplate. */
    private static final float BARE_Z  = -4.3F;
    private static final float ARMED_Z = -5.3F;
    /** Where its chain hangs from, toward the left hip, and how far it swings out from straight down. */
    private static final float HANG_X  = 2;
    private static final float HANG_Y  = 8;
    private static final float SWING   = -0.1F;
    /** How much its cap and lid are drawn in, so neither lies on the box under it. */
    private static final float GAP     = 0.01F;

    private final ModelPart root;

    public ThurifersCenserWornRender(EntityRendererProvider.Context context)
    {
        root = context.bakeLayer(LAYER);
    }

    /** Its chain rises along -y from the cap, the lid and the bowl hanging along +y under it. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("censer",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F))
                        .texOffs(6, 0).addBox(-1, 0, -1, 2, 1, 2, new CubeDeformation(-GAP))
                        .texOffs(0, 6).addBox(-1.5F, 1, -1.5F, 3, 1, 3, new CubeDeformation(-GAP))
                        .texOffs(0, 12).addBox(-2, 2, -2, 4, 2, 4),
                PartPose.offsetAndRotation(HANG_X, HANG_Y, BARE_Z, SWING, 0, 0));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void submit(ItemStack stack, TrinketSlotAccess slotReference, EntityModel<? extends LivingEntityRenderState> contextModel, PoseStack poseStack,
                       SubmitNodeCollector submit, int light, LivingEntityRenderState state, float limbAngle, float limbDistance)
    {
        // A Void Armor frame covers the hips
        if (state.isInvisible || VoidArmorLook.framed(state) || !(contextModel instanceof HumanoidModel<?> humanoid))
            return;

        boolean armed = state instanceof HumanoidRenderState humanoidState && !humanoidState.chestEquipment.isEmpty();
        poseStack.pushPose();
        humanoid.root().translateAndRotate(poseStack);
        humanoid.body.translateAndRotate(poseStack);
        // Its part is shared by every carrier and drawn later, so it is stood off a chestplate here rather than by moving it
        if (armed)
            poseStack.translate(0, 0, (ARMED_Z - BARE_Z) / 16F);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        submit.submitModelPart(root, poseStack, TYPE, light, overlay, null);
        submit.submitModelPart(root, poseStack, GLOW_TYPE, light, overlay, null);
        poseStack.popPose();
    }
}
