package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.CrierModel;
import net.voxelindustry.voidheart.client.render.state.CrierRenderState;
import net.voxelindustry.voidheart.common.content.mob.Crier;
import net.voxelindustry.voidheart.common.world.daedalus.CrierCry;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Crier, the depths of its throat always faintly lit violet; from the moment it draws breath until its cry has left it, the whole throat and the seams
 * of its bellows burn.
 */
public class CrierRender extends MobRenderer<Crier, CrierRenderState, CrierModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/crier.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/crier_glow.png");
    private static final Identifier CRY = Identifier.fromNamespaceAndPath(MODID, "textures/entity/crier_cry.png");
    private static final float SHADOW = 0.6F;
    /** Ticks after the cry leaves it that its throat still burns. */
    private static final int AFTERGLOW_TICKS = 4;

    public CrierRender(EntityRendererProvider.Context context)
    {
        super(context, new CrierModel(context.bakeLayer(CrierModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
        addLayer(new WhenGlowLayer<>(this, CRY, CrierRender::crying));
    }

    /** From its first breath until just after the cry leaves it. */
    private static boolean crying(CrierRenderState state)
    {
        return state.cry > 0 && state.cry <= CrierCry.TELL_TICKS + AFTERGLOW_TICKS;
    }

    @Override
    public CrierRenderState createRenderState()
    {
        return new CrierRenderState();
    }

    @Override
    public Identifier getTextureLocation(CrierRenderState state)
    {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(Crier crier, CrierRenderState state, float partialTicks)
    {
        super.extractRenderState(crier, state, partialTicks);
        int cry = crier.cryTicks();
        state.cry = cry > 0 ? cry + partialTicks : 0;
        state.attackTime = crier.getSwingAnimation(partialTicks);
    }
}
