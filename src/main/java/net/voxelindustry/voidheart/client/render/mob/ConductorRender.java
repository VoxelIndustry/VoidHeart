package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.ConductorModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.ConductorRenderState;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.world.daedalus.ConductorRing;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;

import java.util.SplittableRandom;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Conductor, its visor and mast always faintly lit, one coil lit for each arc it holds and all of them flaring while it plants its staff. The ring of
 * current it sends out is drawn here, as the gallery's arcs are: a jagged loop along its floor, re-jagged every {@link #REJAG_TICKS} ticks, in a white core,
 * a pale blue glow and a faint haze, each a ribbon turned to the camera, in the additive GLOW type, which writes no depth so the layers overlap in any order
 * without flicker while walls still hide them. At its widest, about three hundred quads a frame, for one Conductor at a time.
 */
public class ConductorRender extends MobRenderer<Conductor, ConductorRenderState, ConductorModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/conductor.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/conductor_glow.png");
    private static final Identifier FLARE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/conductor_flare.png");
    private static final float SHADOW = 0.55F;

    private static final int CORE_COLOR = 0xF2FAFF;
    private static final int GLOW_COLOR = 0x8CC4FF;
    private static final int HAZE_COLOR = 0x6A8CFF;
    private static final float CORE_WIDTH = 0.035F;
    private static final float GLOW_WIDTH = 0.12F;
    private static final float HAZE_WIDTH = 0.3F;
    private static final int CORE_ALPHA = 225;
    private static final int GLOW_ALPHA = 85;
    private static final int HAZE_ALPHA = 24;
    /** How high over the floor the ring runs, clear of carpets and the floor's own face. */
    private static final double RING_LIFT = 0.1;
    /** How far the ring strays in and out of its circle, and up off the floor. */
    private static final double STRAY = 0.22;
    private static final double LIFT_STRAY = 0.12;
    /** Points to a block of its rim, and never fewer than this many. */
    private static final double POINTS_PER_BLOCK = 1.6;
    private static final int MIN_POINTS = 16;
    private static final int REJAG_TICKS = 2;
    /** How much dimmer it is at its widest than as it leaves the staff. */
    private static final float FADE = 0.45F;
    private static final long SALT = 0xC0DD_0C70L;

    public ConductorRender(EntityRendererProvider.Context context)
    {
        super(context, new ConductorModel(context.bakeLayer(ConductorModel.LAYER)), SHADOW);
        addLayer(new VoidGlowLayer<>(this, GLOW));
        for (int coil = 1; coil <= ConductorRing.MAX_CHARGE; coil++)
        {
            int lit = coil;
            addLayer(new WhenGlow(this, Identifier.fromNamespaceAndPath(MODID, "textures/entity/conductor_coil_" + coil + ".png"),
                    state -> state.charge >= lit && !flaring(state)));
        }
        addLayer(new WhenGlow(this, FLARE, ConductorRender::flaring));
    }

    /** From the moment it lifts its staff until the ring has run out, every coil flares. */
    private static boolean flaring(ConductorRenderState state)
    {
        return state.plant > 0 && state.plant <= ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS;
    }

    @Override
    public ConductorRenderState createRenderState()
    {
        return new ConductorRenderState();
    }

    @Override
    public Identifier getTextureLocation(ConductorRenderState state)
    {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(Conductor conductor, ConductorRenderState state, float partialTicks)
    {
        super.extractRenderState(conductor, state, partialTicks);
        int plant = conductor.plantTicks();
        state.plant = plant > 0 ? plant + partialTicks : 0;
        state.charge = conductor.charge();
        state.attackTime = conductor.getSwingAnimation(partialTicks);
        int ring = conductor.ringTicks();
        state.ringRadius = ring > 0 ? (float) Math.min(ConductorRing.REACH, (ring - 1 + partialTicks) * ConductorRing.SPEED + ConductorRing.SPEED) : 0;
        state.ringJag = Math.floorDiv(conductor.level().getGameTime(), REJAG_TICKS);
        state.id = conductor.getId();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Conductor conductor, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(conductor, partialTicks);
        return conductor.ringTicks() > 0 ? box.inflate(ConductorRing.REACH + 1, 0, ConductorRing.REACH + 1) : box;
    }

    @Override
    public void submit(ConductorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.ringRadius <= 0)
            return;
        var eye = camera.pos.subtract(state.x, state.y, state.z);
        var random = new SplittableRandom(DaedalusHash.mix(SALT, state.id, state.ringJag, SALT));
        var main = ring(state.ringRadius, random);
        var strand = ring(state.ringRadius, random);
        float fade = 1 - FADE * (float) (state.ringRadius / ConductorRing.REACH);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            loop(pose, buffer, main, eye, HAZE_WIDTH, HAZE_COLOR, HAZE_ALPHA * fade);
            loop(pose, buffer, main, eye, GLOW_WIDTH, GLOW_COLOR, GLOW_ALPHA * fade);
            loop(pose, buffer, main, eye, CORE_WIDTH, CORE_COLOR, CORE_ALPHA * fade);
            loop(pose, buffer, strand, eye, GLOW_WIDTH * 0.6F, GLOW_COLOR, GLOW_ALPHA * 0.5F * fade);
        });
    }

    /** The ring's points round its rim, strayed in and out and up. */
    private static Vec3[] ring(double radius, SplittableRandom random)
    {
        int count = Math.max(MIN_POINTS, (int) Math.ceil(Math.PI * 2 * radius * POINTS_PER_BLOCK));
        var points = new Vec3[count];
        for (int index = 0; index < count; index++)
        {
            double angle = Math.PI * 2 * index / count;
            double out = radius + (random.nextDouble() * 2 - 1) * STRAY;
            double up = RING_LIFT + random.nextDouble() * LIFT_STRAY;
            points[index] = new Vec3(Math.cos(angle) * out, up, Math.sin(angle) * out);
        }
        return points;
    }

    /** A closed strip through the points turned to the camera, each point's edges shared by the segments either side of it. */
    private static void loop(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] points, Vec3 camera, float width, int color, float alpha)
    {
        int count = points.length;
        var edges = new Vec3[count];
        for (int index = 0; index < count; index++)
        {
            var tangent = points[(index + 1) % count].subtract(points[(index + count - 1) % count]);
            var side = tangent.cross(camera.subtract(points[index]));
            double length = side.length();
            edges[index] = length < 1.0E-6 ? Vec3.ZERO : side.scale(width / length);
        }
        int argb = ARGB.color(Math.clamp(Math.round(alpha), 0, 255), ARGB.red(color), ARGB.green(color), ARGB.blue(color));
        for (int index = 0; index < count; index++)
        {
            int next = (index + 1) % count;
            vertex(pose, buffer, points[index].add(edges[index]), argb);
            vertex(pose, buffer, points[next].add(edges[next]), argb);
            vertex(pose, buffer, points[next].subtract(edges[next]), argb);
            vertex(pose, buffer, points[index].subtract(edges[index]), argb);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int argb)
    {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(argb);
    }

    /** A glow layer drawn only while its condition holds. */
    private static final class WhenGlow extends VoidGlowLayer<ConductorRenderState, ConductorModel>
    {
        private final Predicate<ConductorRenderState> when;

        private WhenGlow(ConductorRender renderer, Identifier texture, Predicate<ConductorRenderState> when)
        {
            super(renderer, texture);
            this.when = when;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, ConductorRenderState state, float yRot, float xRot)
        {
            if (when.test(state))
                super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
        }
    }
}
