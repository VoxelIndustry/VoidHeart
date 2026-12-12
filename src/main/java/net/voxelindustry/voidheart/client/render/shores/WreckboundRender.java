package net.voxelindustry.voidheart.client.render.shores;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.WreckboundModel;
import net.voxelindustry.voidheart.client.render.mob.VoidGlowLayer;
import net.voxelindustry.voidheart.client.render.state.WreckboundRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.content.shores.natives.Wreckbound;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Wreckbound in its world's stuff, the last light of that world in the crack of its chest and its eyes, and whoever it has bound held to its right fist
 * by a taut line, drawn as vanilla draws a lead.
 */
public class WreckboundRender extends MobRenderer<Wreckbound, WreckboundRenderState, WreckboundModel>
{
    private static final float        SHADOW   = 0.8F;
    private static final Identifier[] TEXTURES = new Identifier[TakenOrigin.values().length];
    private static final Identifier   GLOW     = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/wreckbound/glow.png");
    /** Where on whoever it binds the line ends, as a share of their height. */
    private static final double       HELD_AT  = 0.6;

    static
    {
        for (var origin : TakenOrigin.values())
            TEXTURES[origin.ordinal()] = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/wreckbound/" + origin.id() + ".png");
    }

    public WreckboundRender(EntityRendererProvider.Context context)
    {
        super(context, new WreckboundModel(context.bakeLayer(WreckboundModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
    }

    @Override
    public WreckboundRenderState createRenderState()
    {
        return new WreckboundRenderState();
    }

    @Override
    public void extractRenderState(Wreckbound wreckbound, WreckboundRenderState state, float partialTicks)
    {
        super.extractRenderState(wreckbound, state, partialTicks);
        state.origin = wreckbound.origin().ordinal();
        state.attack = wreckbound.getSwingAnimation(partialTicks);
        bindingLine(wreckbound, state, partialTicks);
    }

    /** The line to whoever it has bound, from its right fist, roughly where it hangs while the arm is down. */
    private void bindingLine(Wreckbound wreckbound, WreckboundRenderState state, float partialTicks)
    {
        var bound = wreckbound.bound();
        if (bound == null)
            return;
        if (state.leashStates == null || state.leashStates.size() != 1)
        {
            state.leashStates = new ArrayList<>(1);
            state.leashStates.add(new EntityRenderState.LeashState());
        }
        double yaw = Math.toRadians(wreckbound.getPreciseBodyRotation(partialTicks));
        // The fist hangs out to the right of the body and a little forward of its hunch, at about its knees
        var fist = new Vec3(-WreckboundModel.SHOULDER_X / 16, (24 - WreckboundModel.FIST_DROP) / 16.0, -0.4).yRot((float) -yaw);
        var line = state.leashStates.getFirst();
        var from = wreckbound.getPosition(partialTicks);
        line.offset = fist;
        line.start = from.add(fist);
        line.end = bound.getPosition(partialTicks).add(0, bound.getBbHeight() * HELD_AT, 0);
        var level = wreckbound.level();
        var startPos = BlockPos.containing(line.start);
        var endPos = BlockPos.containing(line.end);
        line.startBlockLight = level.getBrightness(LightLayer.BLOCK, startPos);
        line.endBlockLight = level.getBrightness(LightLayer.BLOCK, endPos);
        line.startSkyLight = level.getBrightness(LightLayer.SKY, startPos);
        line.endSkyLight = level.getBrightness(LightLayer.SKY, endPos);
        line.slack = false;
    }

    @Override
    public Identifier getTextureLocation(WreckboundRenderState state)
    {
        return TEXTURES[state.origin];
    }
}
