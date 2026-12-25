package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import eu.pb4.trinkets.api.TrinketSlotAccess;
import eu.pb4.trinkets.api.client.TrinketRenderer;
import eu.pb4.trinkets.api.client.TrinketRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keeper's mask as worn: the item's own shape, a pixel thick, hung before the face at a pixel to a head's pixel, and over it the light left in its eyes and
 * cracks, which shows in the dark. It follows the head and stands off a helmet when one is worn. Per frame: one item and one quad for each wearer in view.
 */
public final class KeeperMaskWornRender implements TrinketRenderer
{
    /** Where its middle stands, in head pixels, -z being the front: its back clear of the hat layer's front at -4.5, or of a helmet's at -5. */
    private static final float BARE_Z   = -5.1F;
    private static final float HELMED_Z = -5.65F;
    /** How far the light lies over its front, whose face is half a pixel from its middle. */
    private static final float GLOW_OUT = 0.53F;
    /** Its brow, a pixel over the head's own top. */
    private static final float BROW_Y   = -8.6F;

    private final KeeperMask mask;
    private final RenderType glow;

    private KeeperMaskWornRender(KeeperMask mask)
    {
        this.mask = mask;
        glow = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/mask/" + mask.id() + "_glow.png"));
    }

    public static void register()
    {
        for (var mask : KeeperMask.values())
            TrinketRendererRegistry.registerRenderer(KeeperMasks.item(mask), context -> new KeeperMaskWornRender(mask));
    }

    /** How many pixels tall it is drawn, brow to chin, in the middle of its sheet. */
    private static int tall(KeeperMask mask)
    {
        return switch (mask)
        {
            case PALLBEARER, VERGER, HANDMAIDEN -> 13;
            case NIGHTJAR -> 12;
            case GISANT -> 14;
        };
    }

    /** Where the middle of its sheet lies on the head, so its brow lies on the head's. */
    private static float middle(KeeperMask mask)
    {
        return BROW_Y + 8 - (16 - tall(mask)) / 2;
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
        poseStack.translate(0, middle(mask) / 16F, (helmed ? HELMED_Z : BARE_Z) / 16F);
        // A model's y runs down and its front is -z, an item's up and +z
        poseStack.rotate(Axis.XP.rotationDegrees(180));

        var shape = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(shape, stack, ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0);
        shape.submit(poseStack, submit, light, LivingEntityRenderer.getOverlayCoords(state, 0), 0);

        submit.submitCustomGeometry(poseStack, glow, (pose, buffer) ->
        {
            float z = GLOW_OUT / 16F;
            vertex(buffer, pose, -0.5F, 0.5F, z, 0, 0);
            vertex(buffer, pose, -0.5F, -0.5F, z, 0, 1);
            vertex(buffer, pose, 0.5F, -0.5F, z, 1, 1);
            vertex(buffer, pose, 0.5F, 0.5F, z, 1, 0);
        });
        poseStack.popPose();
    }

    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v)
    {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }
}
