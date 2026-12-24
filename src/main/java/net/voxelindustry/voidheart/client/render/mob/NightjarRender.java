package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.NightjarModel;
import net.voxelindustry.voidheart.client.render.state.NightjarRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Nightjar;
import net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Nightjar, turned about its middle the way it hangs or flies, half dissolved to ink as it goes through somebody. */
public class NightjarRender extends MobRenderer<Nightjar, NightjarRenderState, NightjarModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/nightjar.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/nightjar_glow.png");

    private static final RenderType FADING = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    /** How far from its middle any of it reaches. */
    private static final double REACH = 14;
    // How far it turns its head from its body, in radians
    private static final float YAW_MOST = 1.3F, PITCH_MOST = 1.2F;

    public NightjarRender(EntityRendererProvider.Context context)
    {
        super(context, new NightjarModel(context.bakeLayer(NightjarModel.LAYER)), 0);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.5F));
    }

    @Override
    public NightjarRenderState createRenderState()
    {
        return new NightjarRenderState();
    }

    @Override
    public void extractRenderState(Nightjar nightjar, NightjarRenderState state, float partialTicks)
    {
        super.extractRenderState(nightjar, state, partialTicks);
        state.bodyRot = nightjar.getYRot(partialTicks);
        state.tip = nightjar.getXRot(partialTicks);
        state.bank = nightjar.bank(partialTicks);
        state.presence = nightjar.presence(partialTicks);
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        state.folded = nightjar.folded(partialTicks);
        state.gape = nightjar.gape(partialTicks);
        state.raised = nightjar.raised(partialTicks);
        state.flap = nightjar.flap(partialTicks);
        state.beat = nightjar.beat(partialTicks);

        var watched = nightjar.watched();
        float yaw = 0, pitch = 0;
        if (watched != null)
        {
            var way = watched.getEyePosition(partialTicks).subtract(nightjar.heart(partialTicks)).toVector3f();
            turn(state.bodyRot, state.tip, state.bank).conjugate().transform(way);
            // The model stands on its head and faces the other way, as every mob's does
            yaw = Mth.clamp((float) Math.atan2(way.x, -way.z), -YAW_MOST, YAW_MOST);
            pitch = Mth.clamp((float) Math.asin(Mth.clamp(-way.y / Math.max(0.01F, way.length()), -1, 1)), -PITCH_MOST, PITCH_MOST);
        }
        state.headYaw = yaw;
        state.headPitch = pitch;
    }

    private static Quaternionf turn(float yaw, float tip, float bank)
    {
        return new Quaternionf().rotateY((180 - yaw) * Mth.DEG_TO_RAD).rotateX(-tip * Mth.DEG_TO_RAD).rotateZ(bank * Mth.DEG_TO_RAD);
    }

    @Override
    protected void setupRotations(NightjarRenderState state, PoseStack poseStack, float bodyRot, float entityScale)
    {
        poseStack.translate(0, NightjarBalance.BODY / 2, 0);
        poseStack.rotate(turn(bodyRot, state.tip, state.bank));
        poseStack.translate(0, -NightjarBalance.BODY / 2, 0);
    }

    @Override
    protected void scale(NightjarRenderState state, PoseStack poseStack)
    {
        poseStack.scale(NightjarModel.SCALE, NightjarModel.SCALE, NightjarModel.SCALE);
    }

    @Override
    protected @Nullable RenderType getRenderType(NightjarRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(NightjarRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Nightjar nightjar, float partialTicks)
    {
        return super.getBoundingBoxForCulling(nightjar, partialTicks).inflate(REACH);
    }

    @Override
    public Identifier getTextureLocation(NightjarRenderState state)
    {
        return TEXTURE;
    }
}
