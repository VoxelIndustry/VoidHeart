package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.blight.BlightBalance;
import net.voxelindustry.voidheart.common.content.blight.BlightParticles;
import net.voxelindustry.voidheart.common.content.blight.Cinch;
import net.voxelindustry.voidheart.common.content.blight.EclipseLink;
import net.voxelindustry.voidheart.common.content.blight.EclipseLinks;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Cinch drawn as a drawstring: a link's threads snap straight and thicken, a pale glint runs in from both ends of each while its mobs are dragged
 * together, and where two meet a small pale flash pops and ink beads squeeze off. Bound, two or three black loops close round the bunch at its waist
 * and creep slowly round it, each with a pale glint at its knot, until they snap at their knots and whip away, shedding ink.
 * The loops are blended over the scene without writing depth, as the threads are; the glints and flashes are added light. Times are counted on the
 * client's own forward-only clock from when it saw the link drawn taut.
 */
public final class CinchLook
{
    private static final RenderType LOOP  = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/thread.png"));
    private static final RenderType GLINT = VoidHeartRenderTypes.radiant(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/thread_glint.png"));

    private static final int   PALE = 0xD9C8FF;

    /** Ticks the threads take to snap straight, and how wide they are drawn taut. */
    static final float  TAUTEN_TICKS = 1;
    static final float  TAUT_WIDTH   = 2 / 16F;

    private static final float PULL_TICKS  = BlightBalance.CINCH_PULL_TICKS;
    private static final float BOUND_TICKS = BlightBalance.CINCH_BOUND_TICKS;

    /** A meeting's flash: the steps it shrinks through, how bright each is, and how long it lasts. */
    private static final float[] FLASH_SIZES  = { 7 / 16F, 5 / 16F, 3 / 16F };
    private static final float[] FLASH_ALPHAS = { 1, 0.7F, 0.4F };
    private static final float   FLASH_TICKS  = 3;
    /** Ink beads squeezed off where two meet, and how fast they fly. */
    private static final int     BEADS        = 3;
    private static final double  BEAD_SPEED   = 0.1;
    /** Ticks past the pull that meetings are still looked for, since this client sees the mobs arrive a little late. */
    private static final float   MEET_LATE    = 4;

    /** The loops: how many, where up the bunch each goes, how wide each is drawn, and how far off the bunch it sits. */
    private static final float[] LOOP_HEIGHTS     = { 0.46F, 0.58F, 0.7F };
    private static final float   LOOP_WIDTH       = 1 / 16F;
    private static final float   LOOP_GAP         = 1 / 16F;
    private static final int     LOOP_SEGMENTS    = 32;
    /** Ticks a loop takes to close round the bunch, and how much wider than it it starts. */
    private static final float   LOOP_CLOSE_TICKS = 3;
    private static final float   LOOP_OPEN_REACH  = 0.8F;
    /** How far a loop wavers in and out round the bunch, and in how many waves. */
    private static final float   LOOP_WOBBLE      = 1.5F / 16;
    private static final int     LOOP_LOBES       = 3;
    /** How fast a loop creeps round, slowest and fastest, in radians a tick, and how far it tilts off level at most. */
    private static final float   CREEP_MIN        = 0.015F;
    private static final float   CREEP_MAX        = 0.04F;
    private static final float   TILT_MAX         = 0.14F;
    /** The glint at a loop's knot. */
    private static final float   KNOT_LENGTH      = 4 / 16F;
    private static final float   KNOT_WIDTH       = 2 / 16F;
    private static final float   KNOT_ALPHA       = 0.9F;

    /** Ticks a loop takes to snap and whip away, how far out it whips, the steps it fades in, and the ink each sheds. */
    private static final float   SNAP_TICKS       = 5;
    private static final float   SNAP_WHIP        = 0.5F;
    private static final int     SNAP_STEPS       = 3;
    private static final int     DROPS_PER_LOOP   = 2;
    /** Ticks the attack key strikes as ever after the server refuses a Cinch, so a stale link can't swallow every swing. */
    private static final int     REFUSED_WAIT     = 20;

    /** One wielder's Cinch as this client saw it. */
    private static final class Cinching
    {
        final long          cinchedAt;
        final double        since;
        final List<Integer> members;
        final Loop[]        loops;
        final Set<Long>     met     = new HashSet<>();
        final List<Flash>   flashes = new ArrayList<>();
        double              releasedAt = -1;
        float               releasedAge;
        @Nullable Bunch     last;

        Cinching(long cinchedAt, double since, List<Integer> members, RandomSource random)
        {
            this.cinchedAt = cinchedAt;
            this.since = since;
            this.members = List.copyOf(members);
            loops = new Loop[LOOP_HEIGHTS.length];
            for (int i = 0; i < loops.length; i++)
            {
                float creep = Mth.lerp(random.nextFloat(), CREEP_MIN, CREEP_MAX) * (random.nextBoolean() ? 1 : -1);
                loops[i] = new Loop(LOOP_HEIGHTS[i], (random.nextFloat() * 2 - 1) * TILT_MAX, random.nextFloat() * Mth.TWO_PI,
                        random.nextFloat() * Mth.TWO_PI, creep, random.nextFloat() * Mth.TWO_PI);
            }
        }

        boolean released()
        {
            return releasedAt >= 0;
        }
    }

    /**
     * @param height share of the bunch's height it sits at
     * @param tilt   how far off level it leans, and toward which side
     * @param phase  where its waver starts round it
     * @param creep  radians a tick it creeps round, either way
     * @param knot   where round it its knot starts
     */
    private record Loop(float height, float tilt, float tiltToward, float phase, float creep, float knot)
    {
    }

    /** A flash where two met, at the Cinch's age when they did. */
    private record Flash(Vec3 at, float born)
    {
    }

    /**
     * The bunch a frame's loops close round: its middle and foot, how tall it stands, and how far it reaches out at each step round.
     */
    private record Bunch(double x, double z, double base, double height, float[] reach)
    {
    }

    private static final Map<Integer, Cinching> CINCHING = new HashMap<>();
    private static final RandomSource           RANDOM   = RandomSource.create();

    /** An age every Cinch is held at for reviewing its look, or -1. */
    private static float heldAge = -1;
    /** How many loops and flashes the last frame drew, for game tests. */
    private static int   loopsDrawn;
    private static int   flashesDrawn;
    /** The game time the server last refused this client's Cinch, letting the attack key strike as ever a moment. */
    private static long  refusedAt = Long.MIN_VALUE;

    private CinchLook()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(CinchLook::tick);
        ClientPlayNetworking.registerGlobalReceiver(Cinch.Refused.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null)
                refusedAt = level.getGameTime();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
        {
            CINCHING.clear();
            refusedAt = Long.MIN_VALUE;
        });
    }

    /** Whether the attack key may draw a link taut on this client, the server not having refused one just now. */
    public static boolean mayCinch(Level level)
    {
        long since = level.getGameTime() - refusedAt;
        return since < 0 || since >= REFUSED_WAIT;
    }

    /** Holds every Cinch's look at this many ticks since it was drawn taut, or lets them run again at -1. */
    public static void holdAt(float age)
    {
        heldAge = age;
    }

    public static int loopsDrawn()
    {
        return loopsDrawn;
    }

    public static int flashesDrawn()
    {
        return flashesDrawn;
    }

    /** How long a wielder's Cinch had been drawn when this client saw it let go, or -1, to hold its snap at an age after it. */
    public static float releasedAge(int wielder)
    {
        var cinching = CINCHING.get(wielder);
        return cinching == null || !cinching.released() ? -1 : cinching.releasedAge;
    }

    /** Whether this client is drawing a wielder's Cinch, before it lets go. */
    public static boolean isCinching(int wielder)
    {
        var cinching = CINCHING.get(wielder);
        return cinching != null && !cinching.released();
    }

    private static float age(Cinching cinching, double now)
    {
        return heldAge >= 0 ? heldAge : (float) (now - cinching.since);
    }

    /** How taut a wielder's threads are drawn this frame, from 0 slack to 1 straight. */
    static float taut(int wielder, float partial)
    {
        var cinching = CINCHING.get(wielder);
        if (cinching == null || cinching.released())
            return 0;
        return Mth.clamp(age(cinching, BlightSeepRender.clock(partial)) / TAUTEN_TICKS, 0, 1);
    }

    /** How far a wielder's mobs are dragged this frame, from 0 to 1, or -1 outside the pull. */
    static float pull(int wielder, float partial)
    {
        var cinching = CINCHING.get(wielder);
        if (cinching == null || cinching.released())
            return -1;
        float age = age(cinching, BlightSeepRender.clock(partial));
        return age < 0 || age > PULL_TICKS ? -1 : age / PULL_TICKS;
    }

    /** Sees each wielder's link drawn taut and lets it go once its mobs are, or once its link is gone. */
    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
        {
            CINCHING.clear();
            return;
        }
        double now = BlightSeepRender.clock(0);
        var present = new HashSet<Integer>();
        for (var player : level.players())
        {
            var link = player.getAttached(EclipseLinks.LINK);
            var cinching = CINCHING.get(player.getId());
            if (link != null && link.cinchedAt() >= 0 && level.getGameTime() < EclipseLink.cinchEnds(link.cinchedAt())
                    && (cinching == null || cinching.cinchedAt != link.cinchedAt()))
            {
                if (cinching != null && !cinching.released())
                    release(level, cinching, now);
                cinching = new Cinching(link.cinchedAt(), now, link.members(), RANDOM);
                CINCHING.put(player.getId(), cinching);
            }
            if (cinching == null)
                continue;
            present.add(player.getId());
            boolean over = link == null || link.cinchedAt() != cinching.cinchedAt || heldAge < 0 && age(cinching, now) >= PULL_TICKS + BOUND_TICKS;
            if (!cinching.released() && over)
                release(level, cinching, now);
        }
        for (var entry : CINCHING.entrySet())
            if (!present.contains(entry.getKey()) && !entry.getValue().released())
                release(level, entry.getValue(), now);
        CINCHING.values().removeIf(cinching -> cinching.released() && heldAge < 0 && now - cinching.releasedAt > SNAP_TICKS);
    }

    /** Lets a Cinch's mobs go: its loops snap and shed ink. */
    private static void release(ClientLevel level, Cinching cinching, double now)
    {
        cinching.releasedAge = age(cinching, now);
        cinching.releasedAt = now;
        var bunch = cinching.last;
        if (bunch == null || cinching.releasedAge < PULL_TICKS)
            return;
        for (var loop : cinching.loops)
        {
            for (int i = 0; i < DROPS_PER_LOOP; i++)
            {
                float angle = RANDOM.nextFloat() * Mth.TWO_PI;
                var at = loopPoint(bunch, loop, angle, cinching.releasedAge, 0);
                level.addParticle(BlightParticles.INK, at.x, at.y, at.z, Mth.cos(angle) * 0.06, 0.04, Mth.sin(angle) * 0.06);
            }
        }
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        loopsDrawn = 0;
        flashesDrawn = 0;
        if (level == null || CINCHING.isEmpty())
            return;
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double now = BlightSeepRender.clock(partial);
        var camera = context.levelState().cameraRenderState.pos;
        var orientation = context.levelState().cameraRenderState.orientation;
        var facing = orientation.transform(new Vector3f(0, 0, -1));
        var right = orientation.transform(new Vector3f(1, 0, 0));
        var up = orientation.transform(new Vector3f(0, 1, 0));

        var loops = new ArrayList<List<Vec3>>();
        var loopAlphas = new ArrayList<Integer>();
        var knots = new ArrayList<Vec3[]>();
        var flashes = new ArrayList<Vec3>();
        var flashSteps = new ArrayList<Integer>();
        for (var cinching : CINCHING.values())
        {
            var members = new ArrayList<LivingEntity>();
            for (int id : cinching.members)
                if (level.getEntity(id) instanceof LivingEntity living && living.isAlive())
                    members.add(living);

            if (cinching.released())
            {
                float t = (float) Mth.clamp((heldAge >= 0 ? heldAge - cinching.releasedAge : now - cinching.releasedAt) / SNAP_TICKS, 0, 1);
                if (cinching.last != null && cinching.releasedAge >= PULL_TICKS)
                    for (var loop : cinching.loops)
                        snapped(cinching.last, loop, cinching.releasedAge, t, loops, loopAlphas);
                continue;
            }

            float age = age(cinching, now);
            if (age <= PULL_TICKS + MEET_LATE)
                meet(level, cinching, members, partial, age);
            for (var flash : cinching.flashes)
            {
                int step = (int) ((age - flash.born()) / FLASH_TICKS * FLASH_SIZES.length);
                if (step >= 0 && step < FLASH_SIZES.length)
                {
                    flashes.add(flash.at());
                    flashSteps.add(step);
                }
            }

            if (age < PULL_TICKS || members.isEmpty())
                continue;
            var bunch = bunch(members, partial);
            cinching.last = bunch;
            float open = (1 - Mth.clamp((age - PULL_TICKS) / LOOP_CLOSE_TICKS, 0, 1)) * LOOP_OPEN_REACH;
            for (var loop : cinching.loops)
            {
                var points = new ArrayList<Vec3>(LOOP_SEGMENTS + 1);
                for (int i = 0; i <= LOOP_SEGMENTS; i++)
                    points.add(loopPoint(bunch, loop, i * Mth.TWO_PI / LOOP_SEGMENTS, age, open));
                loops.add(points);
                loopAlphas.add(255);
                float knot = loop.knot() + loop.creep() * age;
                knots.add(new Vec3[]{ loopPoint(bunch, loop, knot - 0.15F, age, open), loopPoint(bunch, loop, knot + 0.15F, age, open) });
            }
        }
        loopsDrawn = loops.size();
        flashesDrawn = flashes.size();
        if (loops.isEmpty() && flashes.isEmpty())
            return;

        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        if (!loops.isEmpty())
            collector.submitCustomGeometry(poseStack, LOOP, (pose, buffer) ->
            {
                for (int i = 0; i < loops.size(); i++)
                    line(pose, buffer, loops.get(i), camera, facing, LOOP_WIDTH, ARGB.color(loopAlphas.get(i), 0xFFFFFF));
            });
        collector.submitCustomGeometry(poseStack, GLINT, (pose, buffer) ->
        {
            for (var knot : knots)
                knot(pose, buffer, knot[0], knot[1], camera, facing);
            for (int i = 0; i < flashes.size(); i++)
                flash(pose, buffer, flashes.get(i), flashSteps.get(i), camera, right, up);
        });
    }

    /** Looks for two mobs meeting for the first time: a flash pops between them and ink beads squeeze off. */
    private static void meet(ClientLevel level, Cinching cinching, List<LivingEntity> members, float partial, float age)
    {
        for (int i = 0; i < members.size(); i++)
        {
            for (int j = i + 1; j < members.size(); j++)
            {
                var a = members.get(i);
                var b = members.get(j);
                long pair = ((long) Math.min(a.getId(), b.getId()) << 32) | (Math.max(a.getId(), b.getId()) & 0xFFFFFFFFL);
                if (cinching.met.contains(pair) || !Cinch.meet(a.getBoundingBox(), b.getBoundingBox()))
                    continue;
                cinching.met.add(pair);
                var at = EclipseThreadRender.tiedAt(a, partial).add(EclipseThreadRender.tiedAt(b, partial)).scale(0.5);
                cinching.flashes.add(new Flash(at, age));
                var across = b.position().subtract(a.position());
                var aside = new Vec3(-across.z, 0, across.x).normalize();
                for (int bead = 0; bead < BEADS; bead++)
                {
                    double side = RANDOM.nextBoolean() ? 1 : -1;
                    double speed = BEAD_SPEED * (0.6 + RANDOM.nextDouble() * 0.6);
                    level.addParticle(BlightParticles.INK, at.x, at.y, at.z, aside.x * side * speed, 0.05 + RANDOM.nextDouble() * 0.05, aside.z * side * speed);
                }
            }
        }
    }

    /** The bunch its mobs stand in this frame, and how far it reaches at each step round, as the boxes' outermost edge that way. */
    private static Bunch bunch(List<LivingEntity> members, float partial)
    {
        double x = 0, z = 0, height = 0, base = Double.MAX_VALUE;
        var places = new ArrayList<Vec3>(members.size());
        for (var member : members)
        {
            var at = member.getPosition(partial);
            places.add(at);
            x += at.x;
            z += at.z;
            height += member.getBbHeight();
            base = Math.min(base, at.y);
        }
        x /= members.size();
        z /= members.size();
        height /= members.size();
        var reach = new float[LOOP_SEGMENTS];
        for (int i = 0; i < LOOP_SEGMENTS; i++)
        {
            float angle = i * Mth.TWO_PI / LOOP_SEGMENTS;
            float cos = Mth.cos(angle), sin = Mth.sin(angle);
            double most = 0;
            for (int m = 0; m < members.size(); m++)
            {
                var at = places.get(m);
                double half = members.get(m).getBbWidth() / 2;
                most = Math.max(most, (at.x - x) * cos + (at.z - z) * sin + half * (Math.abs(cos) + Math.abs(sin)));
            }
            reach[i] = (float) most + LOOP_GAP;
        }
        return new Bunch(x, z, base, height, reach);
    }

    /** A point on a loop at an angle round the bunch, crept round by its age, and further out by {@code open}. */
    private static Vec3 loopPoint(Bunch bunch, Loop loop, float angle, float age, float open)
    {
        float turned = Mth.positiveModulo(angle, Mth.TWO_PI);
        float step = turned / Mth.TWO_PI * LOOP_SEGMENTS;
        int below = Mth.floor(step) % LOOP_SEGMENTS;
        float reach = Mth.lerp(step - Mth.floor(step), bunch.reach()[below], bunch.reach()[(below + 1) % LOOP_SEGMENTS]);
        // Its waver creeps round with its knot
        float radius = reach + open + LOOP_WOBBLE * Mth.sin(LOOP_LOBES * (angle - loop.creep() * age) + loop.phase());
        double dx = Mth.cos(angle) * radius, dz = Mth.sin(angle) * radius;
        double lean = Math.tan(loop.tilt()) * (dx * Mth.cos(loop.tiltToward()) + dz * Mth.sin(loop.tiltToward()));
        return new Vec3(bunch.x() + dx, bunch.base() + bunch.height() * loop.height() + lean, bunch.z() + dz);
    }

    /** A loop letting go: broken at its knot, it draws back round to the far side and whips outward, fading in steps. */
    private static void snapped(Bunch bunch, Loop loop, float age, float t, List<List<Vec3>> loops, List<Integer> alphas)
    {
        float knot = loop.knot() + loop.creep() * age;
        float gap = t * Mth.PI * 0.95F;
        float span = Mth.TWO_PI - 2 * gap;
        var points = new ArrayList<Vec3>();
        int segments = Math.max(2, Mth.ceil(LOOP_SEGMENTS * span / Mth.TWO_PI));
        for (int i = 0; i <= segments; i++)
            points.add(loopPoint(bunch, loop, knot + gap + span * i / segments, age, SNAP_WHIP * t));
        loops.add(points);
        alphas.add((int) (255 * Mth.ceil((1 - t) * SNAP_STEPS) / (float) SNAP_STEPS));
    }

    private static void line(PoseStack.Pose pose, VertexConsumer buffer, List<Vec3> points, Vec3 camera, Vector3f facing, float width, int color)
    {
        for (int i = 1; i < points.size(); i++)
            EclipseThreadRender.ribbon(pose, buffer, points.get(i - 1).subtract(camera), points.get(i).subtract(camera), facing, width, color);
    }

    /** The pale glint at a loop's knot, laid along the loop. */
    private static void knot(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, Vec3 camera, Vector3f facing)
    {
        var middle = from.add(to).scale(0.5);
        var along = to.subtract(from);
        if (along.lengthSqr() < 1.0E-6)
            return;
        along = along.normalize().scale(KNOT_LENGTH / 2);
        EclipseThreadRender.ribbon(pose, buffer, middle.subtract(along).subtract(camera), middle.add(along).subtract(camera), facing, KNOT_WIDTH,
                ARGB.color((int) (255 * KNOT_ALPHA), PALE));
    }

    /** A meeting's flash, a small pale cross facing the camera that shrinks in steps. */
    private static void flash(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int step, Vec3 camera, Vector3f right, Vector3f up)
    {
        float size = FLASH_SIZES[step];
        int color = ARGB.color((int) (255 * FLASH_ALPHAS[step]), PALE);
        var middle = at.subtract(camera);
        var across = new Vec3(right.x(), right.y(), right.z()).scale(size / 2);
        var upward = new Vec3(up.x(), up.y(), up.z()).scale(size / 2);
        var facing = new Vector3f(right).cross(up).normalize();
        EclipseThreadRender.ribbon(pose, buffer, middle.subtract(across), middle.add(across), facing, size / 3, color);
        EclipseThreadRender.ribbon(pose, buffer, middle.subtract(upward), middle.add(upward), facing, size / 3, color);
    }
}
