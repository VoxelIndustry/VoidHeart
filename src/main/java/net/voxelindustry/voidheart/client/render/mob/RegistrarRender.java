package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.RegistrarModel;
import net.voxelindustry.voidheart.client.render.state.RegistrarRenderState;
import net.voxelindustry.voidheart.common.content.mob.Registrar;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The Registrar, its two lenses lit amber. */
public class RegistrarRender extends MobRenderer<Registrar, RegistrarRenderState, RegistrarModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/registrar.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/registrar_glow.png");
    private static final float SHADOW = 0.6F;

    public RegistrarRender(EntityRendererProvider.Context context)
    {
        super(context, new RegistrarModel(context.bakeLayer(RegistrarModel.LAYER)), SHADOW);
        addLayer(new WhenGlowLayer<>(this, GLOW, state -> true));
    }

    @Override
    public RegistrarRenderState createRenderState()
    {
        return new RegistrarRenderState();
    }

    @Override
    public Identifier getTextureLocation(RegistrarRenderState state)
    {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(Registrar registrar, RegistrarRenderState state, float partialTicks)
    {
        super.extractRenderState(registrar, state, partialTicks);
        int stamp = registrar.stampTicks();
        state.stamp = stamp <= 0 ? 0 : stamp + partialTicks;
        int work = registrar.workTicks();
        state.work = work <= 0 ? 0 : Math.max(0, work - partialTicks);
        state.attackTime = registrar.getSwingAnimation(partialTicks);
    }
}
