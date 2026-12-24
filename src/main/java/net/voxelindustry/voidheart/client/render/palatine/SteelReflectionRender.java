package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.palatine.mask.SteelReflection;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A wearer's reflection: they themselves as they are drawn this very frame, turned about to face them, so that it moves as they move, in the halls' steel for
 * skin and clothes alike, their mask on its face and what they hold in its hand. It rises out of the floor and sinks back into it, which hides the rest.
 */
public class SteelReflectionRender extends EntityRenderer<SteelReflection, SteelReflectionRender.State>
{
    private static final ClientAsset.Texture STEEL = new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath(MODID, "entity/palatine/steel_reflection"));
    /** How far it is under the floor before it rises. */
    private static final float UNDER = 2;

    public static class State extends EntityRenderState
    {
        public @Nullable AvatarRenderState image;
        public float risen;
    }

    public SteelReflectionRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(SteelReflection reflection, State state, float partialTicks)
    {
        super.extractRenderState(reflection, state, partialTicks);
        state.risen = reflection.risen(partialTicks);
        state.image = null;
        var wearer = reflection.wearer();
        if (wearer == null || state.risen <= 0 || !(entityRenderDispatcher.extractEntity(wearer, partialTicks) instanceof AvatarRenderState image))
            return;
        image.skin = PlayerSkin.insecure(STEEL, null, null, image.skin.model());
        image.x = state.x;
        image.y = state.y;
        image.z = state.z;
        image.lightCoords = state.lightCoords;
        image.outlineColor = 0;
        image.bodyRot += 180;
        image.isInvisible = false;
        image.hasRedOverlay = false;
        image.showCape = false;
        image.nameTag = null;
        image.scoreText = null;
        image.leashStates = null;
        // Steel through and through: what they wear is part of it, but for the mask
        image.headEquipment = ItemStack.EMPTY;
        image.wornHeadType = null;
        image.wornHeadProfile = null;
        image.chestEquipment = ItemStack.EMPTY;
        image.legsEquipment = ItemStack.EMPTY;
        image.feetEquipment = ItemStack.EMPTY;
        state.image = image;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.image == null)
            return;
        var renderer = entityRenderDispatcher.getRenderer(state.image);
        var offset = renderer.getRenderOffset(state.image);
        poseStack.pushPose();
        poseStack.translate(offset.x, offset.y - (1 - state.risen) * UNDER, offset.z);
        renderer.submit(state.image, poseStack, collector, camera);
        poseStack.popPose();
    }
}
