package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.StandardModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.StandardRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.Standard;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A standard bearer in its own colours, its banner's rune lit while it carries it, gone to ash while a Covenant Banner snuffs it. */
public class StandardRender extends MobRenderer<Standard, StandardRenderState, StandardModel>
{
    private static final float      SHADOW   = 0.4F;
    private static final float      STANDING = 0.08F;
    /** How far over its head the banner it carries reaches, so it isn't culled with its body out of view. */
    private static final double     BANNER_OVER = 1.2;
    static final Identifier         TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/standard.png");
    static final Identifier         GLOW     = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/standard_glow.png");
    static final Identifier         SNUFFED  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/standard_snuffed.png");

    public StandardRender(EntityRendererProvider.Context context)
    {
        super(context, new StandardModel(context.bakeLayer(StandardModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> !state.bannerSnuffed));
    }

    @Override
    public StandardRenderState createRenderState()
    {
        return new StandardRenderState();
    }

    @Override
    public void extractRenderState(Standard standard, StandardRenderState state, float partialTicks)
    {
        super.extractRenderState(standard, state, partialTicks);
        state.carriesBanner = standard.carriesBanner();
        state.bannerSnuffed = state.carriesBanner && standard.bannerSnuffed();
        state.aggressive = standard.isAggressive();
        state.attack = standard.getSwingAnimation(partialTicks);
        state.atAttention = !state.aggressive && state.walkAnimationSpeed < STANDING;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Standard standard, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(standard, partialTicks);
        return standard.carriesBanner() ? box.expandTowards(0, BANNER_OVER, 0) : box;
    }

    @Override
    public Identifier getTextureLocation(StandardRenderState state)
    {
        return state.bannerSnuffed ? SNUFFED : TEXTURE;
    }
}
