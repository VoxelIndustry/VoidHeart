package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.star.StarBrush.Frame;
import net.voxelindustry.voidheart.common.content.star.litany.MouthTear;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;
import org.jspecify.annotations.Nullable;

/**
 * A Furious Sun Mouth: a hole torn in the air before its staff, its caster's own star far beyond it from whichever side it is looked into, and the beam that
 * bursts out of it ({@link SunBeam}). When what happens is the pure {@link MouthTear}. The hole is {@code star_mouth.fsh}'s, torn; under a shader pack, which
 * would draw nothing of that, a glow stands for it. Through its caster's own eyes, where the staff is drawn in the hand, it stands low before them past the
 * staff's head as it shows there, and smaller, so that it leaves what they aim at in sight.
 */
public class SunMouthRender extends EntityRenderer<SunMouth, SunMouthRender.State>
{
    private static final RenderType GLOW  = VoidHeartRenderTypes.radiant(StarBrush.texture("fang_glow"));
    private static final RenderType SHARD = RenderTypes.entityCutout(StarBrush.texture("star_plasma"));

    /** The hole's radius, and how much of the beam's is added to it. */
    private static final float HOLE       = 0.47F;
    private static final float HOLE_WIDER = 0.55F;

    private static final int   GLOW_ALPHA = 100;
    private static final int   POURS_GLOW = 170;
    private static final float GLOW_WIDE  = 2.3F;

    // What each jerk throws off the edge
    private static final int   SHARDS      = 7;
    private static final float SHARD_TICKS = 8;
    private static final float SHARD_FLIES = 0.075F;

    // As it bursts out, tongues thrown off the edge round the beam
    private static final int   BURST       = 9;
    private static final float BURST_TICKS = 13;

    // Through the caster's own eyes, along the way it points
    private static final double VIEW_AHEAD = 2.2;
    private static final double VIEW_ASIDE = 0.55;
    private static final double VIEW_DOWN  = 0.62;
    private static final float  VIEW_SCALE = 0.62F;
    /** How far toward where the beam lands it hangs at most. */
    private static final double VIEW_SHORT = 0.5;
    // On an Assault Staff, past its barrels as the hand layer draws them
    private static final double CANNON_AHEAD = 2.6;
    private static final double CANNON_ASIDE = 1.05;
    private static final double CANNON_DOWN  = 0.5;

    public static class State extends EntityRenderState
    {
        Vec3  at    = Vec3.ZERO;
        Frame frame = Frame.along(new Vec3(0, 0, 1), 0);
        float held;
        int   opens;
        float hole;
        float whole;
        float scale;
        float heat;
        float poured;
        float shut;
        int   seed;
        StarMouthRender.@Nullable Drawn star;
        SunBeam.@Nullable Drawn beam;
    }

    public SunMouthRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRender(SunMouth mouth, Frustum frustum, double x, double y, double z, float partialTicks)
    {
        return true;
    }

    @Override
    public void extractRenderState(SunMouth mouth, State state, float partialTicks)
    {
        super.extractRenderState(mouth, state, partialTicks);
        var look = mouth.look();
        boolean inView = inView(mouth);
        state.held = mouth.heldFor(partialTicks);
        state.opens = mouth.opensFor();
        state.poured = mouth.poursFor(partialTicks);
        state.shut = mouth.shutFor(partialTicks);
        state.heat = look.heat();
        state.scale = inView ? VIEW_SCALE : 1;
        state.seed = mouth.getId();
        state.whole = HOLE + mouth.radius() * HOLE_WIDER;
        float open = MouthTear.open(state.held, state.opens) * MouthTear.shut(state.shut, state.poured > 0);
        state.hole = state.whole * open;
        float fire = state.shut > 0 ? 0 : MouthTear.fire(state.held, state.opens, state.poured);
        state.star = StarMouthRender.Drawn.torn(look, mouth.starSeed(), state.hole, open, fire, MouthTear.white(state.held, state.opens, state.poured));

        var center = mouth.center(partialTicks);
        // From where the beam truly leaves, so that it is seen to land where it does
        var landing = mouth.lands(center, partialTicks);
        if (inView)
        {
            var viewer = Minecraft.getInstance().getCameraEntity();
            var eyes = viewer.getEyePosition(partialTicks);
            var wanted = before(mouth, partialTicks);
            // Well before a wall too near for it, or its beam would run aside to where it lands, yet no larger to the eye
            double nearer = Math.min(1, VIEW_SHORT * landing.at().distanceTo(eyes) / wanted.distanceTo(eyes));
            center = mouth.inSight(viewer, eyes.lerp(wanted, nearer), partialTicks);
            state.scale *= (float) (center.distanceTo(eyes) / wanted.distanceTo(eyes));
        }
        var drawn = mouth.getPosition(partialTicks);
        var beam = landing.at().subtract(center);
        double length = beam.length();
        state.at = center.subtract(drawn);
        state.frame = Frame.along(length < 1.0E-3 ? mouth.heading(partialTicks) : beam, 0);
        state.beam = state.poured <= 0 ? null : new SunBeam.Drawn(state.at, state.frame, MouthTear.cutAt(state.shut), Math.min(length, MouthTear.reached(state.poured, state.shut)),
                length, landing.face(), mouth.radius(), state.scale, state.heat, state.poured + state.shut);
    }

    /** Whether it is seen through its caster's own eyes. */
    private static boolean inView(SunMouth mouth)
    {
        var minecraft = Minecraft.getInstance();
        var viewer = minecraft.getCameraEntity();
        return viewer != null && viewer.getId() == mouth.casterId() && minecraft.options.getCameraType().isFirstPerson();
    }

    private static Vec3 before(SunMouth mouth, float partialTicks)
    {
        var viewer = Minecraft.getInstance().getCameraEntity();
        var heading = mouth.heading(partialTicks);
        var aside = Vec3.directionFromRotation(0, viewer.getViewYRot(partialTicks) + 90);
        var up = aside.cross(heading).normalize();
        boolean cannon = mouth.onCannon();
        double across = cannon ? CANNON_ASIDE : VIEW_ASIDE;
        return viewer.getEyePosition(partialTicks).add(heading.scale(cannon ? CANNON_AHEAD : VIEW_AHEAD)).add(aside.scale(mouth.inRightHand() ? across : -across))
                .subtract(up.scale(cannon ? CANNON_DOWN : VIEW_DOWN));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var eye = camera.pos.subtract(state.x, state.y, state.z);
        float shown = state.hole * state.scale;
        boolean packed = IrisCompat.shaderPackInUse();
        if (shown > 0.01F)
        {
            if (!packed)
                StarMouthRender.submitTorn(poseStack, collector, state.star, state.at, state.frame, state.hole, state.scale);
            // Behind the hole as the eye sees it, so only what stands past its edge shows
            var facing = Frame.facing(eye.subtract(state.at));
            var behind = packed ? state.at : state.at.subtract(facing.ahead().scale(shown));
            int glow = ARGB.color(packed ? 255 : state.poured > 0 && state.shut <= 0 ? POURS_GLOW : GLOW_ALPHA, StarColors.shade(0.62F, state.heat));
            collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> StarBrush.sheet(buffer, pose, behind, facing, shown * GLOW_WIDE, 0, 0, 1, 1, glow));
        }
        collector.submitCustomGeometry(poseStack, SHARD, (pose, buffer) -> flies(pose, buffer, state.at, state.frame, state.held, state.opens, state.whole, state.scale, state.heat,
                state.seed, state.poured));
        if (state.beam != null)
            SunBeam.submit(state.beam, eye, poseStack, collector);
        super.submit(state, poseStack, collector, camera);
    }

    /** What each jerk throws off the edge, and the tongues thrown round the beam as it bursts out. */
    private static void flies(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Frame frame, float held, int opens, float whole, float scale, float heat, int seed, float poured)
    {
        for (int jerk = 0; jerk < MouthTear.jerks(); jerk++)
        {
            float age = held - MouthTear.jerk(jerk, opens);
            if (age <= 0 || age >= SHARD_TICKS)
                continue;
            float edge = MouthTear.open(MouthTear.jerk(jerk, opens) + 2, opens) * whole;
            for (int shard = 0; shard < SHARDS; shard++)
            {
                double angle = (shard + StarBrush.chance(shard, seed + jerk, 1)) / SHARDS * Math.PI * 2;
                double out = (edge + SHARD_FLIES * age * (0.5 + StarBrush.chance(shard, seed + jerk, 2))) * scale;
                double along = (StarBrush.chance(shard, seed + jerk, 3) - 0.5) * 0.06 * age * scale;
                double side = (age < SHARD_TICKS / 2 ? 2 : 1) * StarBrush.PIXEL * scale;
                float shade = 0.9F - 0.6F * Math.round(age / SHARD_TICKS * 4) / 4F;
                StarBrush.cube(buffer, pose, at, frame, Math.cos(angle) * out, Math.sin(angle) * out, along, side, StarColors.shade(shade, heat), shard + jerk);
            }
        }
        if (poured <= 0 || poured >= BURST_TICKS || scale < 1)
            return;
        for (int tongue = 0; tongue < BURST; tongue++)
            SunBeam.tongue(pose, buffer, at, frame, poured, BURST_TICKS, tongue, seed, heat, whole * 0.6, 1.4, 1);
    }
}
