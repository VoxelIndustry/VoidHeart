package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.voxelindustry.voidheart.common.content.rune.CourtDouble;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

/**
 * Draws a court double as its caster: their skin, wide or slim, the layers of it they show, and the gear the double copied from them.
 */
public class CourtDoubleRender extends LivingEntityRenderer<CourtDouble, AvatarRenderState, PlayerModel>
{
    /** The same, slim, for a caster whose skin is: chosen per double when it is drawn. */
    private final @Nullable CourtDoubleRender slim;

    public CourtDoubleRender(EntityRendererProvider.Context context)
    {
        this(context, false);
    }

    private CourtDoubleRender(EntityRendererProvider.Context context, boolean slimArms)
    {
        super(context, new PlayerModel(context.bakeLayer(slimArms ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slimArms), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(slimArms ? ModelLayers.PLAYER_SLIM_ARMOR : ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new PlayerModel(part, slimArms)),
                context.getEquipmentRenderer()));
        addLayer(new PlayerItemInHandLayer<>(this));
        slim = slimArms ? null : new CourtDoubleRender(context, true);
        // Fabric only offers its layers to the renderer it registered, so hand them to the slim one too
        if (slim != null)
            LivingEntityRenderLayerRegistrationCallback.EVENT.invoker().registerLayers(VoidHeartEntities.COURT_DOUBLE, slim, slim.registration(), context);
    }

    private LivingEntityRenderLayerRegistrationCallback.RegistrationHelper registration()
    {
        return new LivingEntityRenderLayerRegistrationCallback.RegistrationHelper()
        {
            @Override
            @SuppressWarnings({ "unchecked", "rawtypes" })
            public <T extends EntityRenderState> void register(RenderLayer<T, ? extends EntityModel<T>> layer)
            {
                addLayer((RenderLayer) layer);
            }
        };
    }

    @Override
    public AvatarRenderState createRenderState()
    {
        return new AvatarRenderState();
    }

    @Override
    public void extractRenderState(CourtDouble entity, AvatarRenderState state, float partialTicks)
    {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, itemModelResolver);
        state.leftArmPose = entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND).isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        state.rightArmPose = entity.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        if (entity.isLeftHanded())
        {
            var right = state.rightArmPose;
            state.rightArmPose = state.leftArmPose;
            state.leftArmPose = right;
        }
        state.id = entity.getId();
        var caster = casterOf(entity);
        state.skin = skinOf(entity, caster);
        state.showHat = shown(caster, PlayerModelPart.HAT);
        state.showJacket = shown(caster, PlayerModelPart.JACKET);
        state.showLeftPants = shown(caster, PlayerModelPart.LEFT_PANTS_LEG);
        state.showRightPants = shown(caster, PlayerModelPart.RIGHT_PANTS_LEG);
        state.showLeftSleeve = shown(caster, PlayerModelPart.LEFT_SLEEVE);
        state.showRightSleeve = shown(caster, PlayerModelPart.RIGHT_SLEEVE);
        state.showCape = false;
    }

    private static @Nullable AbstractClientPlayer casterOf(CourtDouble entity)
    {
        var reference = entity.caster();
        if (reference == null)
            return null;
        return entity.level().getPlayerByUUID(reference.getUUID()) instanceof AbstractClientPlayer player ? player : null;
    }

    /** The caster's own skin, from them if they are near, else from the player list, else the default skin for their id. */
    private static PlayerSkin skinOf(CourtDouble entity, @Nullable AbstractClientPlayer caster)
    {
        if (caster != null)
            return caster.getSkin();
        var reference = entity.caster();
        if (reference == null)
            return DefaultPlayerSkin.getDefaultSkin();
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(reference.getUUID());
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(reference.getUUID());
    }

    private static boolean shown(@Nullable AbstractClientPlayer caster, PlayerModelPart part)
    {
        return caster == null || caster.isModelPartShown(part);
    }

    @Override
    public void submit(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (slim != null && state.skin.model() == PlayerModelType.SLIM)
            slim.submit(state, poseStack, collector, camera);
        else
            super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state)
    {
        return state.skin.body().texturePath();
    }

    @Override
    protected void scale(AvatarRenderState state, PoseStack poseStack)
    {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    protected boolean shouldShowName(CourtDouble entity, double distanceToCameraSq)
    {
        return false;
    }
}
