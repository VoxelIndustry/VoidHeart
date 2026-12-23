package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution.LegEnd;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The trace pulse of a forge whose build fails, played while its fault marks show: a pale spark leaves the forge's foot and runs out along the tops of its
 * track's conduits, one more leaving each focus it reaches by every input the walk followed, as {@link ForgeTrace} times them. Passing a fault it
 * sputters red; reaching a sound end it fades into a teal glint, a broken one bursts in a red flare on the block at fault, and an input leading nowhere
 * fizzles out grey at its last conduit. The forge sounding out its build, outward, never a beam's flow toward it.
 * <p>
 * Every light is {@link VoidHeartRenderTypes#radiant}, added to what is behind and never writing depth, so sparks, points and flares overlap in any
 * order without flicker; a dark {@link VoidHeartRenderTypes#tint} disc under each flare keeps its red against a bright day. Quads are built facing the
 * camera when the state is extracted, relative to the forge. At the worst realistic size, a dozen legs running at once and a few flares, that is under
 * two hundred quads a frame, and the walk itself is the preview's, taken again only every few ticks.
 */
public final class ForgeTracePulse
{
    private static final Identifier MOTE_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/misc/ley_sight_mote.png");
    private static final Identifier POINT_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_point.png");
    private static final Identifier FLARE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_flare.png");
    private static final Identifier TINT_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_tint.png");

    private static final RenderType SHEATH_TYPE = VoidHeartRenderTypes.tint(TINT_TEXTURE);
    private static final RenderType MOTE_TYPE   = VoidHeartRenderTypes.radiant(MOTE_TEXTURE);
    private static final RenderType POINT_TYPE  = VoidHeartRenderTypes.radiant(POINT_TEXTURE);
    private static final RenderType FLARE_TYPE  = VoidHeartRenderTypes.radiant(FLARE_TEXTURE);

    // The spark: a tailed mote just over the conduits' tops, its head a soft point
    private static final int   MOTE_RGB    = 0xE4D8FF;
    private static final float MOTE_ALPHA  = 0.85F;
    private static final float MOTE_HALF   = 0.14F;
    private static final float MOTE_TAIL   = 2F;
    /** Height of the spark over the top of the conduits, which is level with the forge's foot, enough that its head facing a camera above does not dip into them. */
    private static final float MOTE_LIFT   = 0.25F;
    /** How far out of its origin a spark shows, clear of the forge or focus it leaves. */
    private static final float MOTE_START  = 0.5F;
    private static final float HEAD_HALF   = 0.32F;
    private static final float HEAD_ALPHA  = 0.9F;
    private static final float WAVER       = 0.2F;
    private static final float WAVER_SPEED = 0.9F;
    private static final float SWAY        = 0.035F;
    private static final float SWAY_SPEED  = 0.55F;

    // A sound end
    private static final int   GLINT_RGB   = 0x6BDBC0;
    private static final int   GLINT_TICKS = 8;
    private static final float GLINT_HALF  = 0.5F;
    private static final float GLINT_ALPHA = 0.9F;

    // A broken end, and a fault no leg reaches
    private static final int   FLARE_RGB         = 0xEF8A98;
    private static final float FLARE_HALF_FROM   = 0.5F;
    private static final float FLARE_HALF_TO     = 1.3F;
    private static final float FLARE_ALPHA       = 1F;
    /** A hot, paler point at the flare's heart, shrinking as it fades, so it reads over the red the fault mark draws its block in. */
    private static final int   FLARE_CORE_RGB    = 0xFFD0D8;
    private static final float FLARE_CORE_HALF   = 0.45F;
    private static final int   FLARE_SPARKS      = 14;
    private static final float FLARE_SPARK_SPEED = 0.1F;
    private static final float FLARE_SPARK_HALF  = 0.08F;
    private static final float SHEATH_SCALE      = 0.8F;
    private static final float SHEATH_ALPHA      = 0.4F;
    /** How far toward the camera a flare stands from the middle of its block, so the block it marks does not hide it. */
    private static final float FLARE_FORWARD     = 0.75F;
    /** How far toward the camera a glint or fizzle stands from where its spark stops, clear of the face it meets. */
    private static final float END_FORWARD       = 0.4F;

    // An input leading nowhere
    private static final int   FIZZLE_RGB  = 0x8E889C;
    private static final float FIZZLE_HALF = 0.28F;

    // A fault a spark passes
    private static final int   SPUTTER_TICKS  = 10;
    private static final int   SPUTTER_SPECKS = 8;
    private static final float SPUTTER_SPREAD = 0.4F;
    private static final float SPUTTER_HALF   = 0.09F;
    private static final float SPUTTER_LIT    = 0.6F;
    /** A dim flash at the gap on the ticks it crackles. */
    private static final float SPUTTER_FLASH_HALF  = 0.3F;
    private static final float SPUTTER_FLASH_ALPHA = 0.6F;

    private static final Map<ShatterForgeTile, Planned> PLANS = new WeakHashMap<>();

    /** A time every pulse is held at for a test's capture, ticks from its start, or -1 to play them. */
    private static volatile float heldTime = -1;

    private record Planned(BeamResolution walk, ForgeTrace.Plan plan)
    {
    }

    private ForgeTracePulse()
    {
    }

    /** Holds every pulse at a time from its start, for a test to capture; -1 lets go. */
    public static void holdAt(float time)
    {
        heldTime = time;
    }

    /** The plan a forge's pulse plays, worked out from the client's own walk of the build, for tests. */
    public static ForgeTrace.Plan planOf(ShatterForgeTile forge)
    {
        return plan(forge, forge.getBlockPos());
    }

    public static void extract(ShatterForgeTile forge, Layers layers, float partialTicks, Vec3 cameraPosition)
    {
        layers.clear();
        var level = forge.getLevel();
        var since = ForgeFaultMarks.since(forge);
        if (level == null || since == Long.MIN_VALUE)
            return;

        var forgePos = forge.getBlockPos();
        var plan = plan(forge, forgePos);
        var held = heldTime;
        var time = held >= 0 ? held : GameClock.looping(level.getGameTime() - since, partialTicks, plan.period());
        var camera = new Vector3f((float) (cameraPosition.x - forgePos.getX()), (float) (cameraPosition.y - forgePos.getY()),
                (float) (cameraPosition.z - forgePos.getZ()));

        for (var run : plan.runs())
            drawRun(layers, run, forgePos, camera, time);
        for (var mark : plan.marks())
        {
            var age = time - mark.time();
            var center = center(mark.at(), forgePos);
            if (mark.flare())
                drawFlare(layers, center, camera, age, mark.at().asLong());
            else
                drawSputter(layers, center, camera, age, mark.at().asLong());
        }
    }

    public static void submit(Layers layers, PoseStack poseStack, SubmitNodeCollector collector)
    {
        layers.sheath.submit(collector, poseStack, SHEATH_TYPE);
        layers.mote.submit(collector, poseStack, MOTE_TYPE);
        layers.point.submit(collector, poseStack, POINT_TYPE);
        layers.flare.submit(collector, poseStack, FLARE_TYPE);
    }

    /**
     * The plan of the walk as it stands, kept while the walk's legs and faults stay the same so the pulse keeps its pace.
     */
    private static ForgeTrace.Plan plan(ShatterForgeTile forge, BlockPos forgePos)
    {
        var walk = ForgePreviewRender.walk(forge);
        var planned = PLANS.get(forge);
        if (planned != null && (planned.walk() == walk || planned.walk().legs().equals(walk.legs()) && planned.walk().faults().equals(walk.faults())))
            return planned.plan();
        var plan = ForgeTrace.plan(walk, forgePos);
        PLANS.put(forge, new Planned(walk, plan));
        return plan;
    }

    private static void drawRun(Layers layers, ForgeTrace.Run run, BlockPos forgePos, Vector3f camera, float time)
    {
        var leg = run.leg();
        var seed = leg.origin().asLong() * 31 + leg.direction().ordinal();
        var origin = new Vector3f(leg.origin().getX() - forgePos.getX() + 0.5F, leg.origin().getY() - forgePos.getY() + MOTE_LIFT,
                leg.origin().getZ() - forgePos.getZ() + 0.5F);
        var along = new Vector3f(leg.direction().getStepX(), 0, leg.direction().getStepZ());
        var aside = new Vector3f(leg.direction().getClockWise().getStepX(), 0, leg.direction().getClockWise().getStepZ());
        // A sound or broken spark stops at the face of the block it meets; one leading nowhere runs on over its last conduit
        var stop = run.end() == LegEnd.IDLE ? leg.length() : leg.length() - 0.5F;

        var head = run.headAt(time);
        if (time < run.arrival() && head > MOTE_START)
        {
            var shownHead = Math.min(head, stop);
            var shownTail = Math.max(MOTE_START, head - MOTE_TAIL);
            if (shownTail < shownHead)
            {
                var sway = SWAY * Mth.sin(time * SWAY_SPEED + (seed & 0xFF));
                var tip = point(origin, along, aside, shownHead, sway);
                var end = point(origin, along, aside, shownTail, sway);
                var bright = 1 - WAVER * (0.5F + 0.5F * Mth.sin(time * WAVER_SPEED + (seed >> 8 & 0xFF)));
                var color = ARGB.scaleRGB(ARGB.color(Math.round(MOTE_ALPHA * 255), MOTE_RGB), bright);
                layers.mote.ribbon(end, tip, camera, MOTE_HALF, ARGB.color(0, MOTE_RGB), color);
                layers.point.billboard(tip, camera, HEAD_HALF, ARGB.scaleRGB(ARGB.color(Math.round(HEAD_ALPHA * 255), MOTE_RGB), bright));
            }
        }

        var age = time - run.arrival();
        if (age < 0 || age >= ForgeTrace.END_TICKS)
            return;
        switch (run.end())
        {
            case SOUND ->
            {
                if (age < GLINT_TICKS)
                {
                    var fade = 1 - age / GLINT_TICKS;
                    layers.flare.billboard(toward(point(origin, along, aside, stop, 0), camera, END_FORWARD), camera, GLINT_HALF * (0.7F + 0.3F * fade),
                            ARGB.color(Math.round(GLINT_ALPHA * fade * 255), GLINT_RGB));
                }
            }
            case BROKEN -> drawFlare(layers, leg.at() == null ? point(origin, along, aside, stop, 0) : center(leg.at(), forgePos), camera, age, seed);
            case IDLE ->
            {
                var fade = 1 - age / ForgeTrace.END_TICKS;
                layers.point.billboard(toward(point(origin, along, aside, stop, 0), camera, END_FORWARD), camera, FIZZLE_HALF * fade,
                        ARGB.color(Math.round(HEAD_ALPHA * fade * 255), FIZZLE_RGB));
            }
        }
    }

    /**
     * A cross of red light swelling and fading on the block at fault, a dark disc under it, sparks flying out of it.
     */
    private static void drawFlare(Layers layers, Vector3f center, Vector3f camera, float age, long seed)
    {
        if (age < 0 || age >= ForgeTrace.END_TICKS)
            return;
        var progress = age / ForgeTrace.END_TICKS;
        var fade = 1 - progress * progress;
        center = toward(center, camera, FLARE_FORWARD);
        var half = Mth.lerp(1 - (1 - progress) * (1 - progress), FLARE_HALF_FROM, FLARE_HALF_TO);
        layers.sheath.billboard(center, camera, half * SHEATH_SCALE, ARGB.black(SHEATH_ALPHA * fade));
        layers.flare.billboard(center, camera, half, ARGB.color(Math.round(FLARE_ALPHA * fade * 255), FLARE_RGB));
        layers.point.billboard(center, camera, FLARE_CORE_HALF * (1 - progress), ARGB.color(Math.round(fade * 255), FLARE_CORE_RGB));
        for (var i = 0; i < FLARE_SPARKS; i++)
        {
            var yaw = hash(seed, i * 3) * Mth.TWO_PI;
            var pitch = (hash(seed, i * 3 + 1) - 0.3F) * Mth.HALF_PI;
            var reach = age * FLARE_SPARK_SPEED * (0.6F + 0.8F * hash(seed, i * 3 + 2));
            var spark = new Vector3f(Mth.cos(yaw) * Mth.cos(pitch), Mth.sin(pitch), Mth.sin(yaw) * Mth.cos(pitch)).mul(reach).add(center);
            layers.point.billboard(spark, camera, FLARE_SPARK_HALF, ARGB.color(Math.round(fade * 255), FLARE_RGB));
        }
    }

    /**
     * A few red specks crackling about a block at fault as a spark passes it, each lit or dark from tick to tick.
     */
    private static void drawSputter(Layers layers, Vector3f center, Vector3f camera, float age, long seed)
    {
        if (age < 0 || age >= SPUTTER_TICKS)
            return;
        var tick = (int) age;
        var fade = 1 - age / SPUTTER_TICKS;
        if (hash(seed + tick, -1) < SPUTTER_LIT)
            layers.point.billboard(center, camera, SPUTTER_FLASH_HALF, ARGB.color(Math.round(SPUTTER_FLASH_ALPHA * fade * 255), FLARE_RGB));
        for (var i = 0; i < SPUTTER_SPECKS; i++)
        {
            if (hash(seed + tick, i * 4) > SPUTTER_LIT)
                continue;
            var speck = new Vector3f(hash(seed + tick, i * 4 + 1) - 0.5F, hash(seed + tick, i * 4 + 2) - 0.5F, hash(seed + tick, i * 4 + 3) - 0.5F)
                    .mul(2 * SPUTTER_SPREAD).add(center);
            layers.point.billboard(speck, camera, SPUTTER_HALF, ARGB.color(Math.round(fade * 255), FLARE_RGB));
        }
    }

    private static Vector3f point(Vector3f origin, Vector3f along, Vector3f aside, float s, float sway)
    {
        return new Vector3f(along).mul(s).add(origin).add(aside.x * sway, 0, aside.z * sway);
    }

    /**
     * A point moved toward the camera, no further than halfway to it.
     */
    private static Vector3f toward(Vector3f point, Vector3f camera, float distance)
    {
        var to = new Vector3f(camera).sub(point);
        var length = to.length();
        if (length < 1.0E-4F)
            return point;
        return to.mul(Math.min(distance, length / 2) / length).add(point);
    }

    private static Vector3f center(BlockPos pos, BlockPos forgePos)
    {
        return new Vector3f(pos.getX() - forgePos.getX() + 0.5F, pos.getY() - forgePos.getY() + 0.5F, pos.getZ() - forgePos.getZ() + 0.5F);
    }

    private static float hash(long seed, long k)
    {
        var mixed = seed * 0x9E3779B97F4A7C15L + k * 0xC2B2AE3D27D4EB4FL;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        return (mixed >>> 40) / (float) (1L << 24);
    }

    /**
     * One frame's pulse, layer by layer, relative to the forge.
     */
    public static final class Layers
    {
        private final Quads sheath = new Quads();
        private final Quads mote   = new Quads();
        private final Quads point  = new Quads();
        private final Quads flare  = new Quads();

        private void clear()
        {
            sheath.clear();
            mote.clear();
            point.clear();
            flare.clear();
        }
    }

    private static final class Quads
    {
        private final FloatArrayList vertices = new FloatArrayList();
        private final IntArrayList   colors   = new IntArrayList();

        private void clear()
        {
            vertices.clear();
            colors.clear();
        }

        /**
         * A strip from tail to head turned about its own line to face the camera, the texture's u running from the tail to the head.
         */
        void ribbon(Vector3f tail, Vector3f head, Vector3f camera, float half, int tailColor, int headColor)
        {
            var line = new Vector3f(head).sub(tail);
            var middle = new Vector3f(head).add(tail).mul(0.5F);
            var side = line.cross(new Vector3f(camera).sub(middle), new Vector3f());
            if (side.lengthSquared() < 1.0E-6F)
                side.set(0, 1, 0);
            side.normalize(half);
            vertex(tail.x - side.x, tail.y - side.y, tail.z - side.z, 0, 0, tailColor);
            vertex(tail.x + side.x, tail.y + side.y, tail.z + side.z, 0, 1, tailColor);
            vertex(head.x + side.x, head.y + side.y, head.z + side.z, 1, 1, headColor);
            vertex(head.x - side.x, head.y - side.y, head.z - side.z, 1, 0, headColor);
        }

        /**
         * A square facing the camera about a point.
         */
        void billboard(Vector3f center, Vector3f camera, float half, int color)
        {
            if (ARGB.alpha(color) == 0 || half <= 0)
                return;
            var forward = new Vector3f(center).sub(camera);
            var right = forward.cross(0, 1, 0, new Vector3f());
            if (right.lengthSquared() < 1.0E-6F)
                right.set(1, 0, 0);
            right.normalize(half);
            var up = right.cross(forward, new Vector3f()).normalize(half);
            vertex(center.x - right.x - up.x, center.y - right.y - up.y, center.z - right.z - up.z, 0, 1, color);
            vertex(center.x + right.x - up.x, center.y + right.y - up.y, center.z + right.z - up.z, 1, 1, color);
            vertex(center.x + right.x + up.x, center.y + right.y + up.y, center.z + right.z + up.z, 1, 0, color);
            vertex(center.x - right.x + up.x, center.y - right.y + up.y, center.z - right.z + up.z, 0, 0, color);
        }

        private void vertex(float x, float y, float z, float u, float v, int color)
        {
            vertices.add(x);
            vertices.add(y);
            vertices.add(z);
            vertices.add(u);
            vertices.add(v);
            colors.add(color);
        }

        void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType type)
        {
            if (colors.isEmpty())
                return;
            // The state is drawn after the next frame's extraction may have begun, so the quads are copied out
            var shownVertices = vertices.toFloatArray();
            var shownColors = colors.toIntArray();
            collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> emit(pose, buffer, shownVertices, shownColors));
        }

        private static void emit(PoseStack.Pose pose, VertexConsumer buffer, float[] vertices, int[] colors)
        {
            for (var i = 0; i < colors.length; i++)
            {
                var at = i * 5;
                buffer.addVertex(pose, vertices[at], vertices[at + 1], vertices[at + 2])
                        .setColor(colors[i])
                        .setUv(vertices[at + 3], vertices[at + 4])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(pose, 0, 1, 0);
            }
        }
    }
}
