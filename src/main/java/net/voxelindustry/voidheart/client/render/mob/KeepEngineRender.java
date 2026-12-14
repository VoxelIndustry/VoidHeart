package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.KeepBallistaModel;
import net.voxelindustry.voidheart.client.model.mob.KeepTurretModel;
import net.voxelindustry.voidheart.client.render.SecurityBeams;
import net.voxelindustry.voidheart.client.render.VoidFireBeamRender;
import net.voxelindustry.voidheart.client.render.state.KeepEngineRenderState;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.army.EngineAim;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepBallista;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepEngine;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTurret;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's engines. The ballista draws the line its bolt will take, amber as the Gunlayer's, held still and brighter for the last of its lay; the turret pours
 * the Dragoon's beam from its maw, its slits and maw lit through a glow layer.
 */
public abstract class KeepEngineRender<T extends KeepEngine, M extends net.minecraft.client.model.EntityModel<KeepEngineRenderState>> extends MobRenderer<T, KeepEngineRenderState, M>
{
    private static final float BALLISTA_SCALE = 1.25F;
    private static final float TURRET_SCALE   = 1.3F;
    // Where a ballista lays its arms back, as a share of its winding: slack until a third in, drawn by the end, the bolt laid on in the last fifth
    private static final float DRAW_FROM      = 0.3F;
    private static final float LOADED_FROM    = 0.8F;

    private final Identifier texture;
    private final float      scale;

    protected KeepEngineRender(EntityRendererProvider.Context context, M model, String name, float scale)
    {
        super(context, model, 0.6F * scale);
        this.texture = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/" + name + ".png");
        this.scale = scale;
    }

    @Override
    public KeepEngineRenderState createRenderState()
    {
        return new KeepEngineRenderState();
    }

    @Override
    protected void scale(KeepEngineRenderState state, PoseStack poseStack)
    {
        poseStack.scale(scale, scale, scale);
    }

    @Override
    public Identifier getTextureLocation(KeepEngineRenderState state)
    {
        return texture;
    }

    /** Its lines and beams reach as far as it shoots. */
    @Override
    protected AABB getBoundingBoxForCulling(T engine, float partialTicks)
    {
        return engine.getBoundingBox().inflate(KeepBalance.TURRET_RANGE);
    }

    public static class Ballista extends KeepEngineRender<KeepBallista, KeepBallistaModel>
    {
        public Ballista(EntityRendererProvider.Context context)
        {
            super(context, new KeepBallistaModel(context.bakeLayer(KeepBallistaModel.LAYER)), "keep_ballista", BALLISTA_SCALE);
        }

        @Override
        public void extractRenderState(KeepBallista ballista, KeepEngineRenderState state, float partialTicks)
        {
            super.extractRenderState(ballista, state, partialTicks);
            int wind = ballista.winding();
            float wound = wind > 0 ? 1 - (wind - partialTicks) / KeepBalance.BALLISTA_WIND : 1;
            state.draw = Math.clamp((wound - DRAW_FROM) / (1 - DRAW_FROM), 0, 1);
            state.loaded = wound >= LOADED_FROM;
            int laying = ballista.laying();
            if (laying > 0)
            {
                var at = ballista.getPosition(partialTicks);
                state.lineFrom = ballista.muzzle(partialTicks).subtract(at);
                state.lineEnd = ballista.lineEnd().subtract(at);
                state.locked = EngineAim.locked(laying);
            }
            else
            {
                state.lineFrom = null;
                state.lineEnd = null;
            }
        }

        @Override
        public void submit(KeepEngineRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
        {
            super.submit(state, poseStack, collector, camera);
            if (state.lineFrom != null && state.lineEnd != null)
                SecurityBeams.submitAim(poseStack, collector, state.lineFrom, state.lineEnd, state.locked, state.ageInTicks);
        }
    }

    public static class Turret extends KeepEngineRender<KeepTurret, KeepTurretModel>
    {
        public Turret(EntityRendererProvider.Context context)
        {
            super(context, new KeepTurretModel(context.bakeLayer(KeepTurretModel.LAYER)), "keep_turret", TURRET_SCALE);
            addLayer(new VoidGlowLayer<>(this, Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/keep_turret_glow.png")));
        }

        @Override
        public void extractRenderState(KeepTurret turret, KeepEngineRenderState state, float partialTicks)
        {
            super.extractRenderState(turret, state, partialTicks);
            int ticks = turret.beamTicks();
            state.charge = ticks == 0 ? 0 : Math.min(1, (ticks + partialTicks) / VoidFireBeam.CHARGE_TICKS);
            if (turret.isFiring())
            {
                var at = turret.getPosition(partialTicks);
                state.beamFrom = turret.muzzle(partialTicks).subtract(at);
                state.beamTo = turret.beamEnd().subtract(at);
                state.beamTicks = ticks - VoidFireBeam.CHARGE_TICKS + partialTicks;
            }
            else
            {
                state.beamFrom = null;
                state.beamTo = null;
            }
        }

        @Override
        public void submit(KeepEngineRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
        {
            super.submit(state, poseStack, collector, camera);
            if (state.beamFrom == null || state.beamTo == null)
                return;
            poseStack.pushPose();
            poseStack.translate(state.beamFrom.x, state.beamFrom.y, state.beamFrom.z);
            VoidFireBeamRender.submit(poseStack, collector, state.beamTo.subtract(state.beamFrom), state.beamTicks);
            poseStack.popPose();
        }
    }
}
