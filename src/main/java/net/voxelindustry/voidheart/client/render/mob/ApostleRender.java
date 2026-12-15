package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.ApostleModel;
import net.voxelindustry.voidheart.client.render.state.ApostleRenderState;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.Apostle;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Apostle and its doubles alike: the crown turning its face forward, the jaw working a while after, and a struck double sinking into its robe as it
 * comes apart into cloth and ash.
 */
public class ApostleRender extends MobRenderer<Apostle, ApostleRenderState, ApostleModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/apostle.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/apostle_glow.png");
    private static final float MODEL_SCALE = 0.9F;
    private static final float SHADOW      = 0.6F;
    /** How long its jaw works after a face turns forward, and how fast. */
    private static final float JAW_TICKS   = 50;
    private static final float JAW_RATE    = 0.55F;
    /** How flat and wide a double struck spreads as it comes apart. */
    private static final float UNMADE_SPREAD = 0.4F;

    public ApostleRender(EntityRendererProvider.Context context)
    {
        super(context, new ApostleModel(context.bakeLayer(ApostleModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public ApostleRenderState createRenderState()
    {
        return new ApostleRenderState();
    }

    @Override
    public void extractRenderState(Apostle apostle, ApostleRenderState state, float partialTicks)
    {
        super.extractRenderState(apostle, state, partialTicks);
        state.face = apostle.face();
        state.crownTurn = Mth.rotLerp(partialTicks, apostle.crownTurnO, apostle.crownTurn);
        float spoke = apostle.tickCount - apostle.faceTurnedSeen + partialTicks;
        state.jaw = spoke < 0 || spoke > JAW_TICKS ? 0 : Math.abs(Mth.sin(spoke * JAW_RATE)) * (1 - spoke / JAW_TICKS);
        state.windUp = Mth.lerp(partialTicks, apostle.windUpO, apostle.windUp);
        state.attack = apostle.getSwingAnimation(partialTicks);
        state.unmade = apostle.unmadeSeen < 0 ? 0
                : Mth.clamp((apostle.tickCount - apostle.unmadeSeen + partialTicks) / ApostleBalance.ILLUSION_UNMAKING, 0, 1);
    }

    @Override
    protected void scale(ApostleRenderState state, PoseStack poseStack)
    {
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        if (state.unmade > 0)
        {
            // Sinks to its feet, spreading as it goes, here where up is still up and its feet are the origin
            float spread = 1 + state.unmade * UNMADE_SPREAD;
            poseStack.scale(spread, Math.max(0.02F, 1 - state.unmade), spread);
        }
    }

    @Override
    public Identifier getTextureLocation(ApostleRenderState state)
    {
        return TEXTURE;
    }
}
