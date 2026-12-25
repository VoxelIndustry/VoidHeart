package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.HighSeneschalModel;
import net.voxelindustry.voidheart.client.render.state.HighSeneschalRenderState;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal.Phase;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.StaffForms;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;

/** The High Seneschal: in a statue as {@link HighSeneschalStatueRender} draws it, standing as its model. */
public class HighSeneschalRender extends MobRenderer<HighSeneschal, HighSeneschalRenderState, HighSeneschalModel>
{
    static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/high_seneschal.png");
    static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/high_seneschal_glow.png");

    private static final RenderType FADING = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    /** The least light it is seen by, standing: its own robes would be lost in the halls' dark. */
    private static final int   LIT = 11;
    private static final float BOWED = 0.95F, YAW_MOST = 1.1F, PITCH_MOST = 0.8F;
    /** How far out of its box anything it does in a statue is seen: its arms along the court and its light. */
    private static final double REACH = 110, BELOW = 66, ABOVE = 34;

    public HighSeneschalRender(EntityRendererProvider.Context context)
    {
        super(context, new HighSeneschalModel(context.bakeLayer(HighSeneschalModel.LAYER)), 1.8F);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.5F));
    }

    @Override
    public HighSeneschalRenderState createRenderState()
    {
        return new HighSeneschalRenderState();
    }

    @Override
    public void extractRenderState(HighSeneschal seneschal, HighSeneschalRenderState state, float partialTicks)
    {
        super.extractRenderState(seneschal, state, partialTicks);
        state.worn = seneschal.phase().worn();
        if (state.worn)
        {
            HighSeneschalStatueRender.extract(seneschal, state, partialTicks);
            return;
        }
        state.presence = seneschal.presence(partialTicks);
        state.lightCoords = LightCoordsUtil.pack(Math.max(LIT, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        float time = seneschal.phaseTime(partialTicks);
        var phase = seneschal.phase();
        var aim = switch (phase)
        {
            case REAP -> StaffForms.reap(time);
            case LINE -> StaffForms.line(time);
            default -> StaffForms.CARRIED;
        };
        state.round = (float) Math.toRadians(aim.round());
        state.up = (float) Math.toRadians(aim.up());
        state.bend = switch (phase)
        {
            case BOW -> BOWED * Mth.smoothstep(Mth.clamp(time / (LINE_WINDUP - 4F), 0, 1));
            case LINE -> 0.3F * Mth.clamp((time - LINE_WINDUP + 3) / 3, 0, 1) * Mth.clamp((LINE_WINDUP + LINE_TICKS + LINE_REST - time) / LINE_REST, 0, 1);
            // It straightens again
            default -> 0;
        };
        state.kneel = phase == Phase.FALTER ? Mth.clamp(time / 10, 0, 1) * Mth.clamp((FALTER_TICKS - time) / 14, 0, 1) : state.deathTime > 0 ? Mth.clamp(state.deathTime / 30, 0, 1) : 0;
        state.stride = seneschal.stride(partialTicks);
        state.pace = seneschal.pace(partialTicks);
        var watched = seneschal.gaze();
        state.headYaw = 0;
        state.headPitch = 0.2F;
        if (watched != null && state.deathTime <= 0)
        {
            var way = watched.getEyePosition(partialTicks).subtract(seneschal.getPosition(partialTicks).add(0, STAND_TALL * 0.85, 0));
            state.headYaw = Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - state.bodyRot) * Mth.DEG_TO_RAD, -YAW_MOST, YAW_MOST);
            state.headPitch = Mth.clamp((float) -Math.atan2(way.y, way.horizontalDistance()), -PITCH_MOST, PITCH_MOST);
        }
        HighSeneschalStatueRender.wave(seneschal, state, partialTicks);
    }

    @Override
    public void submit(HighSeneschalRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.worn)
        {
            HighSeneschalStatueRender.submit(state, poseStack, collector);
            return;
        }
        if (state.presence > 0)
            super.submit(state, poseStack, collector, camera);
        HighSeneschalStatueRender.submitWave(state, poseStack, collector);
    }

    @Override
    protected @Nullable RenderType getRenderType(HighSeneschalRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(HighSeneschalRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    @Override
    protected AABB getBoundingBoxForCulling(HighSeneschal seneschal, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(seneschal, partialTicks);
        return seneschal.phase().worn() ? new AABB(box.minX - REACH, box.minY - BELOW, box.minZ - REACH, box.maxX + REACH, box.maxY + ABOVE, box.maxZ + REACH)
                : box.inflate(32, 6, 32);
    }

    @Override
    protected float getShadowRadius(HighSeneschalRenderState state)
    {
        return state.worn ? 0 : super.getShadowRadius(state) * state.presence;
    }

    @Override
    public Identifier getTextureLocation(HighSeneschalRenderState state)
    {
        return TEXTURE;
    }
}
