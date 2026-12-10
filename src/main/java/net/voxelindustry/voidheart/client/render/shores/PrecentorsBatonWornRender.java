package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import eu.pb4.trinkets.api.TrinketSlotAccess;
import eu.pb4.trinkets.api.client.TrinketRenderer;
import net.minecraft.client.Minecraft;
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
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.shores.BatonHud;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Precentor's Baton as carried: a short black rod like the Precentor's own staff, thrust slantwise through the belt across the front of the body, its
 * knob up toward the left hip, two pale bands round it whose green inlay glows faintly and brightens on each beat it keeps for its carrier. It follows
 * the body through {@link HumanoidModel#body}, standing off a chestplate when one is worn, and keeps inside the body's breadth so the arms swing clear of
 * it. Per frame: five boxes for each carrier in view, drawn twice, the second pass the bands' light.
 */
public final class PrecentorsBatonWornRender implements TrinketRenderer
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "precentors_baton"), "main");

    private static final RenderType TYPE      = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/precentors_baton.png"));
    private static final RenderType GLOW_TYPE = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/precentors_baton_glow.png"));

    /** How far before the body's middle the rod's middle lies, in body pixels: clear of the jacket layer, or of a chestplate. */
    private static final float BARE_Z  = -3.4F;
    private static final float ARMED_Z = -4.4F;
    /** Where its middle crosses the belt, and how far it slants from upright, its knob toward the left hip. */
    private static final float CROSS_X = 0.3F;
    private static final float CROSS_Y = 9.2F;
    private static final float SLANT   = 0.7F;
    /** How much its knob, bands and ferrule are drawn in, so none lies on the rod's own faces. */
    private static final float GAP     = 0.01F;
    /** Its bands and ferrule drawn in to a little wider than the rod they close round, losing a sliver of their height. */
    private static final CubeDeformation BAND = new CubeDeformation(-0.3F, -0.05F, -0.3F);
    /** How faintly its bands glow between beats, and at full on one. */
    private static final float REST    = 0.35F;

    private final ModelPart root;

    public PrecentorsBatonWornRender(EntityRendererProvider.Context context)
    {
        root = context.bakeLayer(LAYER);
    }

    /** Its rod runs along +y from its knob at the top to its ferrule, its middle at the part's origin. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("baton",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -3, -0.5F, 1, 8, 1)
                        .texOffs(6, 0).addBox(-1, -5, -1, 2, 2, 2, new CubeDeformation(-GAP))
                        .texOffs(6, 6).addBox(-1, -2, -1, 2, 1, 2, BAND)
                        .texOffs(6, 6).addBox(-1, 1, -1, 2, 1, 2, BAND)
                        .texOffs(16, 0).addBox(-1, 4, -1, 2, 2, 2, BAND),
                PartPose.offsetAndRotation(CROSS_X, CROSS_Y, BARE_Z, 0, 0, SLANT));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void submit(ItemStack stack, TrinketSlotAccess slotReference, EntityModel<? extends LivingEntityRenderState> contextModel, PoseStack poseStack,
                       SubmitNodeCollector submit, int light, LivingEntityRenderState state, float limbAngle, float limbDistance)
    {
        // A Void Armor frame covers the belt
        if (state.isInvisible || VoidArmorLook.framed(state) || !(contextModel instanceof HumanoidModel<?> humanoid))
            return;

        boolean armed = state instanceof HumanoidRenderState humanoidState && !humanoidState.chestEquipment.isEmpty();
        float pulse = state instanceof AvatarRenderState avatar
                ? BatonHud.pulse(avatar.id, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)) : 0;
        poseStack.pushPose();
        humanoid.root().translateAndRotate(poseStack);
        humanoid.body.translateAndRotate(poseStack);
        // Its part is shared by every carrier and drawn later, so it is stood off a chestplate here rather than by moving it
        if (armed)
            poseStack.translate(0, 0, (ARMED_Z - BARE_Z) / 16F);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        submit.submitModelPart(root, poseStack, TYPE, light, overlay, null);
        submit.submitModelPart(root, poseStack, GLOW_TYPE, light, overlay, null, ARGB.color(Math.round(255 * Mth.lerp(pulse, REST, 1)), 0xFFFFFF));
        poseStack.popPose();
    }
}
