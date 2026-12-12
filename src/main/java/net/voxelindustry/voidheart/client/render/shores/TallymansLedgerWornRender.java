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
 * The Tallyman's Ledger as carried: a small book slung at the small of the back from a short chain off the belt, a little to one side of the spine, its
 * board's count facing out. It follows the body through {@link HumanoidModel#body}, standing off a chestplate when one is worn. Per frame: two boxes for
 * each carrier in view.
 */
public final class TallymansLedgerWornRender implements TrinketRenderer
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "tallymans_ledger"), "main");

    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/tallymans_ledger.png"));

    /** How far behind the body's middle the book's middle hangs, in body pixels: clear of the jacket layer, or of a chestplate. */
    private static final float BARE_Z  = 3.3F;
    private static final float ARMED_Z = 4.3F;
    /** Where its chain hangs from, a little to one side of the spine, and how far its book swings from straight down. */
    private static final float HANG_X  = 1.5F;
    private static final float HANG_Y  = 6;
    private static final float SWING   = 0.12F;

    private final ModelPart root;

    public TallymansLedgerWornRender(EntityRendererProvider.Context context)
    {
        root = context.bakeLayer(LAYER);
    }

    /** Its chain rises along -y from the book's top, the book hanging along +y, its outer board at +z. */
    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("ledger",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -2, -0.5F, 1, 2, 1, new CubeDeformation(-0.1F))
                        .texOffs(0, 4).addBox(-2.5F, 0, -1, 5, 6, 2),
                PartPose.offsetAndRotation(HANG_X, HANG_Y, BARE_Z, 0, 0, SWING));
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
