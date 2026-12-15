package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.KeepSiegeRamModel;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSiegeRam;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A siege ram rolling and swinging its beam.
 */
public class KeepSiegeRamRender extends MobRenderer<KeepSiegeRam, KeepSiegeRamRender.State, KeepSiegeRamModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/keep_siege_ram.png");

    public static class State extends LivingEntityRenderState
    {
        /** How far through a swing its beam is, or -1 while it hangs. */
        public float swing = -1;
    }

    public KeepSiegeRamRender(EntityRendererProvider.Context context)
    {
        super(context, new KeepSiegeRamModel(context.bakeLayer(KeepSiegeRamModel.LAYER)), 1.1F);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(KeepSiegeRam ram, State state, float partialTicks)
    {
        super.extractRenderState(ram, state, partialTicks);
        state.swing = ram.swing(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(State state)
    {
        return TEXTURE;
    }
}
