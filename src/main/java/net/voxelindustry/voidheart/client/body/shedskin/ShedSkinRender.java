package net.voxelindustry.voidheart.client.body.shedskin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shed;
import net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;
import org.jspecify.annotations.Nullable;

/**
 * Draws the skin a player stepped out of: theirs, hollow and open down the back, through {@code shed_skin.fsh}. A shader pack, which may not run that, is
 * left a pale player slumped over.
 */
public class ShedSkinRender extends LivingEntityRenderer<ShedSkin, HuskState, HuskModel>
{
    /** How long its back takes to split, and it to sink into how it stands. */
    private static final float SPLITS = 5, SINKS = 9;
    /** How open its holes stand on a skin nothing has struck, as {@code shed_skin_textures.lua} counts them. */
    private static final float OPEN = 0.14F;
    private static final int   PALE = 0xFFE6DACF, COLD = 0xFF6C7A90;
    private static final float HURT = 10, KNOCK_SPEED = 1.1F;
    /** How near the eye, past its own box, it is no longer drawn, or whoever steps out of it looks at its inside. */
    private static final double SEEN_FROM = 0.3;
    private static final float  PLAYER_SCALE = 0.9375F;

    private final @Nullable ShedSkinRender slim;
    private final HuskFlaps flaps = new HuskFlaps();

    public ShedSkinRender(EntityRendererProvider.Context context)
    {
        this(context, false);
    }

    private ShedSkinRender(EntityRendererProvider.Context context, boolean slimArms)
    {
        super(context, new HuskModel(context.bakeLayer(slimArms ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER)), 0.5F);
        slim = slimArms ? null : new ShedSkinRender(context, true);
    }

    public static void register()
    {
        ShedSkin.lookedPast = skin -> Minecraft.getInstance().player != null && skin.isOf(Minecraft.getInstance().player);
    }

    @Override
    public HuskState createRenderState()
    {
        return new HuskState();
    }

    @Override
    public boolean shouldRender(ShedSkin skin, Frustum culler, double x, double y, double z, float partialTicks)
    {
        if (Minecraft.getInstance().options.getCameraType().isFirstPerson() && skin.getBoundingBox().inflate(SEEN_FROM).contains(x, y, z))
            return false;
        return super.shouldRender(skin, culler, x, y, z, partialTicks);
    }

    @Override
    public void extractRenderState(ShedSkin skin, HuskState state, float partialTicks)
    {
        super.extractRenderState(skin, state, partialTicks);
        float age = skin.tickCount + partialTicks;
        float fallen = Math.clamp(state.deathTime / ShedSkin.FALLS, 0, 1);
        state.deathTime = 0;
        state.hasRedOverlay = skin.hurtTime > 0 && fallen == 0;
        float torn = skin.torn(partialTicks);
        float hurt = Math.max(0, skin.hurtTime - partialTicks) / HURT;
        state.peeled = eased(age / SPLITS);
        state.open = state.peeled * OPEN + (1 - OPEN) * Math.max(torn, fallen);
        state.cold = eased((age - Shed.LASTS + Shed.WARNS) / Shed.WARNS);
        state.slump = HuskSlump.of(eased(age / SINKS), torn, hurt * Mth.sin(hurt * HURT * KNOCK_SPEED), fallen * fallen);
        state.skin = RawSkin.shed(skin);
        state.shown.clear();
        for (var part : PlayerModelPart.values())
            if (!(skin.getOwner() instanceof AbstractClientPlayer owner) || owner.isModelPartShown(part))
                state.shown.add(part);
    }

    private static float eased(float share)
    {
        return Mth.smoothstep(Math.clamp(share, 0, 1));
    }

    @Override
    public void submit(HuskState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (slim != null && state.skin.model() == PlayerModelType.SLIM)
        {
            slim.submit(state, pose, collector, camera);
            return;
        }
        super.submit(state, pose, collector, camera);
        if (state.isInvisible || IrisCompat.shaderPackInUse())
            return;
        pose.pushPose();
        pose.scale(state.scale, state.scale, state.scale);
        setupRotations(state, pose, state.bodyRot, state.scale);
        pose.scale(-PLAYER_SCALE, -PLAYER_SCALE, PLAYER_SCALE);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(flaps, state, pose, VoidHeartRenderTypes.shedSkin(getTextureLocation(state)), state.lightCoords, getOverlayCoords(state, 0),
                ARGB.color(0, tint(state)), null, 0);
        pose.popPose();
    }

    @Override
    protected void scale(HuskState state, PoseStack pose)
    {
        pose.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    private static int tint(HuskState state)
    {
        return ARGB.srgbLerp(state.cold, PALE, COLD);
    }

    /** Its alpha carries how open it stands, which the shader takes for that. */
    @Override
    protected int getModelTint(HuskState state)
    {
        return IrisCompat.shaderPackInUse() ? tint(state) : ARGB.color(Math.round(state.open * 255), tint(state));
    }

    @Override
    protected @Nullable RenderType getRenderType(HuskState state, boolean visible, boolean ghostly, boolean glowing)
    {
        return visible && !IrisCompat.shaderPackInUse() ? VoidHeartRenderTypes.shedSkin(getTextureLocation(state))
                                                        : super.getRenderType(state, visible, ghostly, glowing);
    }

    @Override
    public Identifier getTextureLocation(HuskState state)
    {
        return state.skin.body().texturePath();
    }

    @Override
    protected boolean shouldShowName(ShedSkin skin, double distanceToCameraSq)
    {
        return false;
    }
}
