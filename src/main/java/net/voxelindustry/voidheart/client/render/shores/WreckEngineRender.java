package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.WreckEngineModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.WreckEngineRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.WreckEngine;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Wreck-engine, the rune in its back and the slits of its head lit. */
public class WreckEngineRender extends MobRenderer<WreckEngine, WreckEngineRenderState, WreckEngineModel>
{
    private static final float      SHADOW  = 1.3F;
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/wreck_engine.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/wreck_engine_glow.png");

    public WreckEngineRender(EntityRendererProvider.Context context)
    {
        super(context, new WreckEngineModel(context.bakeLayer(WreckEngineModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public WreckEngineRenderState createRenderState()
    {
        return new WreckEngineRenderState();
    }

    @Override
    public void extractRenderState(WreckEngine engine, WreckEngineRenderState state, float partialTicks)
    {
        super.extractRenderState(engine, state, partialTicks);
        state.act = engine.act();
        state.priorAct = engine.priorAct();
        state.actAge = engine.actAge(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(WreckEngineRenderState state)
    {
        return TEXTURE;
    }
}
