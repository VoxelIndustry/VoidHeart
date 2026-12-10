package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.DiverModel;
import net.voxelindustry.voidheart.client.render.state.DiverRenderState;
import net.voxelindustry.voidheart.common.content.mob.Diver;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Diver, a faint light behind its portholes; from its hose's first hiss until it lets go, the glass fogs milky and the light goes out behind it.
 */
public class DiverRender extends MobRenderer<Diver, DiverRenderState, DiverModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/diver.png");
    private static final Identifier FOGGED  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/diver_fogged.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/diver_glow.png");
    private static final float SHADOW = 0.7F;

    public DiverRender(EntityRendererProvider.Context context)
    {
        super(context, new DiverModel(context.bakeLayer(DiverModel.LAYER)), SHADOW);
        addLayer(new WhenGlowLayer<>(this, GLOW, state -> !state.fogged));
    }

    @Override
    public DiverRenderState createRenderState()
    {
        return new DiverRenderState();
    }

    @Override
    public Identifier getTextureLocation(DiverRenderState state)
    {
        return state.fogged ? FOGGED : TEXTURE;
    }

    @Override
    public void extractRenderState(Diver diver, DiverRenderState state, float partialTicks)
    {
        super.extractRenderState(diver, state, partialTicks);
        int grab = diver.grabTicks();
        // Held still at the hold, so the arm stays raised however long it lasts
        state.grab = grab <= 0 ? 0 : grab == Diver.HOLDING ? grab : grab + partialTicks;
        state.fogged = diver.isFogged();
        state.attackTime = diver.getSwingAnimation(partialTicks);
    }
}
