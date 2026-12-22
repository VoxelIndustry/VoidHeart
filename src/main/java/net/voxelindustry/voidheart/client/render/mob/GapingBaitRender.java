package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.GapingBaitModel;
import net.voxelindustry.voidheart.client.render.state.GapingBaitRenderState;
import net.voxelindustry.voidheart.common.content.glebe.GapingBait;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Draws a Hungry strain's fruit lying open as bait, a size smaller at each quarter of it eaten. */
public class GapingBaitRender extends MobRenderer<GapingBait, GapingBaitRenderState, GapingBaitModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/gaping_bait.png");
    private static final float      SHADOW  = 0.3F;
    private static final int        BITES   = 4;

    public GapingBaitRender(EntityRendererProvider.Context context)
    {
        super(context, new GapingBaitModel(context.bakeLayer(GapingBaitModel.LAYER)), SHADOW);
    }

    @Override
    public GapingBaitRenderState createRenderState()
    {
        return new GapingBaitRenderState();
    }

    @Override
    public void extractRenderState(GapingBait bait, GapingBaitRenderState state, float partialTicks)
    {
        super.extractRenderState(bait, state, partialTicks);
        state.left = Mth.ceil(bait.getHealth() / bait.getMaxHealth() * BITES) / (float) BITES;
    }

    @Override
    protected boolean shouldShowName(GapingBait bait, double distanceSqr)
    {
        return false;
    }

    @Override
    public Identifier getTextureLocation(GapingBaitRenderState state)
    {
        return TEXTURE;
    }
}
