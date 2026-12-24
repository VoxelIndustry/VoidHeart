package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.FruitBurstPayload;
import net.voxelindustry.voidheart.common.content.glebe.FruitTaste;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.glebe.GlebeBrush.*;

/**
 * What a thrown Glebe Fruit lets out. A Thorned one's thorns fly out and stick in the ground or a wall for half a second, as a canopy's pod's do. A Snaring
 * one's runners creep out flat over the ground, then brown and sink into it. A Soporific one's spores lie as a low, pale cloud thin enough to see a foe
 * through. None of it glows.
 * <p>
 * Where each piece lies is found once, as it lets go. Thorns are about 200 quads and runners 700, cutout; a cloud is about 40 translucent puffs and a few
 * specks.
 */
public final class FruitBurstRender
{
    // Thorns: how many, how long they fly, lie and sink at the end of that, their shaft's length and how much of each is in what it struck
    private static final int    THORNS        = 18;
    private static final float  THORN_FLIES   = 2;
    private static final float  THORN_LIES    = 12;
    private static final float  THORN_SINKS   = 3;
    private static final int    THORN_SHAFT   = 5;
    private static final double THORN_IN      = 2 * PIXEL;
    private static final double THORN_ARC     = 0.35;

    // Runners: how many, of how many stretches so long, how far each turns, how long they take to creep out and to wither at the end
    private static final int    RUNNERS       = 9;
    private static final int    STRETCHES     = 9;
    /** How withered a runner is when its leaves go, and how much sooner the furthest goes. */
    private static final float  LEAVES_GO     = 0.8F;
    private static final float  LEAVES_SOONER = 0.2F;
    private static final double STRETCH       = 4 * PIXEL;
    private static final double WANDER        = 0.45;
    private static final float  RUNNERS_CREEP = 7;
    private static final float  RUNNERS_FADE  = 24;
    private static final double RUNNERS_SINK  = 2 * PIXEL;
    /** The step up or down a runner still climbs. */
    private static final double CLIMBS        = 0.6;
    private static final int    RUNNER_COLOR  = 0xFF7C7038;
    private static final int    LEAF_COLOR    = 0xFF7C9A4C;

    // The cloud: how many puffs, half their side, how thick each is, how long it takes to spread and thin away, and how it sways
    private static final int    PUFFS         = 38;
    private static final float  PUFF_HALF     = 0.6F;
    private static final float  PUFF_ALPHA    = 0.62F;
    private static final int    PUFF_TINT     = 0xB4C0F2;
    private static final float  CLOUD_SPREADS = 10;
    private static final float  CLOUD_THINS   = 28;
    private static final double CLOUD_LOW     = 0.35;
    private static final double CLOUD_HIGH    = 1.5;
    private static final double SWAY          = 0.12;
    private static final int    SPECKS        = 40;
    /** A spore, a single texel of a burr's tuft, and its colour. */
    private static final int[]  SPORE         = { 39, 22, 1, 1 };
    private static final int    SPORE_COLOR   = 0xFFD6DCF8;
    /** How close to the eye a puff fades away, and over how far, so whoever is in it still sees. */
    private static final double NEAR          = 0.7;
    private static final double NEAR_FADE     = 1.2;

    private static final RenderType PUFF = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/incense_puff.png"));

    /** A thorn's flight: where it ends, which way it points there, and whether it stuck in anything. */
    private record Thorn(Vec3 end, Vec3 way, boolean stuck)
    {
    }

    /** One burst, with where its thorns, its runners' joints or its cloud's puffs lie. */
    private record Burst(FruitBurstPayload payload, long start, List<Thorn> thorns, List<List<Vec3>> runners, List<Vec3> cloud)
    {
        float lasts()
        {
            return payload.taste() == FruitTaste.BARBED ? THORN_LIES : GlebeBalance.FRUIT_STAYS_TICKS;
        }
    }

    private static final List<Burst> BURSTS = new ArrayList<>();

    private FruitBurstRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(FruitBurstPayload.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null)
                BURSTS.add(laid(level, payload));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(FruitBurstRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            var level = client.level;
            if (level == null)
                BURSTS.clear();
            else
                BURSTS.removeIf(burst -> level.getGameTime() - burst.start > burst.lasts());
        });
    }

    public static void clear()
    {
        BURSTS.clear();
    }

    /** How long since the oldest burst being drawn began, in ticks, for game tests; -1 with none. */
    public static long age(ClientLevel level)
    {
        return BURSTS.isEmpty() ? -1 : level.getGameTime() - BURSTS.getFirst().start;
    }

    // Where it all lies

    private static Burst laid(ClientLevel level, FruitBurstPayload payload)
    {
        var random = new Random(payload.seed());
        var burst = new Burst(payload, level.getGameTime(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        switch (payload.taste())
        {
            case BARBED ->
            {
                for (int i = 0; i < THORNS; i++)
                    burst.thorns.add(thorn(level, payload.at(), random, (i + random.nextDouble() * 0.7) / THORNS * Math.PI * 2));
            }
            case CLINGING ->
            {
                for (int i = 0; i < RUNNERS; i++)
                    burst.runners.add(runner(level, payload.at(), random, (i + random.nextDouble() * 0.8) / RUNNERS * Math.PI * 2));
            }
            case DROWSY -> cloud(level, payload.at(), random, burst.cloud);
            default ->
            {
            }
        }
        return burst;
    }

    private static @Nullable HitResult hit(ClientLevel level, Vec3 from, Vec3 to)
    {
        var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? null : hit;
    }

    /** A thorn thrown out level until it strikes a wall, or else comes down into the ground there; one with neither flies out and is lost. */
    private static Thorn thorn(ClientLevel level, Vec3 at, Random random, double angle)
    {
        double far = GlebeBalance.FRUIT_THORNS_REACH * (0.35 + 0.65 * Math.sqrt(random.nextDouble()));
        var out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        var over = at.add(out.scale(far)).add(0, random.nextDouble() * 0.5, 0);
        var wall = hit(level, at, over);
        if (wall != null)
            return new Thorn(wall.getLocation(), over.subtract(at).normalize(), true);
        double steep = Math.toRadians(35 + random.nextDouble() * 35);
        double turn = angle + (random.nextDouble() - 0.5) * 0.8;
        var down = new Vec3(Math.cos(turn) * Math.cos(steep), -Math.sin(steep), Math.sin(turn) * Math.cos(steep));
        var ground = hit(level, over, over.add(0, -2.6, 0));
        return ground == null ? new Thorn(over, out, false) : new Thorn(ground.getLocation(), down, true);
    }

    /** A runner wandering out over the ground from under the burst, stopping at an edge or a wall it can't climb. */
    private static List<Vec3> runner(ClientLevel level, Vec3 ground, Random random, double angle)
    {
        var joints = new ArrayList<Vec3>();
        joints.add(ground);
        var last = ground;
        for (int i = 0; i < STRETCHES; i++)
        {
            angle += (random.nextDouble() * 2 - 1) * WANDER;
            var over = last.add(Math.cos(angle) * STRETCH, CLIMBS, Math.sin(angle) * STRETCH);
            var under = hit(level, over, over.add(0, -2 * CLIMBS, 0));
            if (under == null || hit(level, last.add(0, CLIMBS, 0), over) != null || over.subtract(ground).horizontalDistance() > GlebeBalance.FRUIT_RUNNERS_REACH + 0.2)
                break;
            last = under.getLocation();
            joints.add(last);
        }
        return joints;
    }

    /** Puffs lying over the ground round the burst, more of them low, none behind a wall. */
    private static void cloud(ClientLevel level, Vec3 at, Random random, List<Vec3> puffs)
    {
        double reach = GlebeBalance.FRUIT_SPORES_REACH - PUFF_HALF * 0.6;
        var ground = hit(level, at, at.add(0, -GlebeBalance.FRUIT_SPORES_REACH, 0));
        double base = ground == null ? at.y - 0.5 : ground.getLocation().y;
        for (int i = 0; i < PUFFS; i++)
        {
            // Turned by the golden angle, so they cover the ground evenly however few
            double angle = i * 2.39996 + random.nextDouble() * 0.6;
            double far = reach * Math.sqrt((i + 0.5) / PUFFS);
            double high = CLOUD_LOW + random.nextDouble() * random.nextDouble() * (CLOUD_HIGH - CLOUD_LOW) * (1 - far / reach * 0.6);
            var over = new Vec3(at.x + Math.cos(angle) * far, base + high, at.z + Math.sin(angle) * far);
            if (hit(level, at, over) == null)
                puffs.add(over);
        }
    }

    // Drawing it

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || BURSTS.isEmpty())
            return;
        var state = context.levelState();
        var camera = state.cameraRenderState.pos;
        var brush = new GlebeBrush(camera, camera);
        var world = StrikeGround.of(level);
        for (var burst : BURSTS)
        {
            float age = level.getGameTime() - burst.start + state.worldPartialTicks;
            if (age < 0 || age > burst.lasts())
                continue;
            switch (burst.payload.taste())
            {
                case BARBED -> thorns(world, brush, burst, age);
                case CLINGING -> runners(world, brush, burst, age);
                case DROWSY ->
                {
                    specks(world, brush, burst, age);
                    var orientation = state.cameraRenderState.orientation;
                    var right = orientation.transform(new Vector3f(PUFF_HALF, 0, 0));
                    var up = orientation.transform(new Vector3f(0, PUFF_HALF, 0));
                    context.submitNodeCollector().submitCustomGeometry(context.poseStack(), PUFF, (pose, buffer) -> puffs(world, pose, buffer, burst, age, camera, right, up));
                }
                default ->
                {
                }
            }
        }
        if (!brush.quads().isEmpty())
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), GlebeBrush.TYPE, brush::draw);
    }

    private static void thorns(StrikeGround world, GlebeBrush brush, Burst burst, float age)
    {
        float thrown = Mth.clamp(age / THORN_FLIES, 0, 1);
        double sunk = Math.clamp((age - (THORN_LIES - THORN_SINKS)) / THORN_SINKS, 0, 1) * (TIP[3] + THORN_SHAFT) * PIXEL;
        var start = burst.payload.at();
        for (var thorn : burst.thorns)
        {
            if (!thorn.stuck && thrown >= 1)
                continue;
            var at = start.lerp(thorn.end, thrown).add(0, Math.sin(thrown * Math.PI) * THORN_ARC, 0);
            int light = world.light(at.add(0, 0.1, 0).subtract(thorn.way.scale(0.1)));
            var tip = at.add(thorn.way.scale(thrown * THORN_IN + sunk));
            var neck = tip.subtract(thorn.way.scale(TIP[3] * PIXEL));
            brush.rod(neck, thorn.way, TIP, light);
            brush.rod(neck.subtract(thorn.way.scale(THORN_SHAFT * PIXEL)), thorn.way, SHAFT, THORN_SHAFT, WHITE, light);
        }
    }

    private static void runners(StrikeGround world, GlebeBrush brush, Burst burst, float age)
    {
        float withered = Mth.clamp((age - (GlebeBalance.FRUIT_STAYS_TICKS - RUNNERS_FADE)) / RUNNERS_FADE, 0, 1);
        // Browns first, then goes down into the ground
        float brown = Math.min(withered * 1.6F, 1);
        double lift = PIXEL * 0.6 - Math.clamp((withered - 0.6) / 0.4, 0, 1) * RUNNERS_SINK;
        int stem = ARGB.linearLerp(brown, RUNNER_COLOR, GlebeStrikeRender.WILTED);
        int leaf = ARGB.linearLerp(brown, LEAF_COLOR, GlebeStrikeRender.WILTED);
        int hooks = ARGB.linearLerp(brown, StrainSketch.temperColour(Allele.SNARING), GlebeStrikeRender.WILTED);
        float crept = Mth.clamp(age / RUNNERS_CREEP, 0, 1);
        double grown = (1 - (1 - crept) * (1 - crept)) * STRETCHES;
        int number = 0;
        for (var joints : burst.runners)
        {
            number++;
            for (int i = 1; i < joints.size() && i - 1 < grown; i++)
            {
                var from = joints.get(i - 1).add(0, lift, 0);
                var to = joints.get(i).add(0, lift, 0);
                int light = world.light(to.add(0, 0.2, 0));
                brush.cane(from, to, i < STRETCHES / 2 ? 2 : 1, grown - (i - 1), 0.15, i * 5 + number, stem, hooks, light);
                // A leaf every other joint, out to either side in turn, lying nearly flat, the furthest gone first, as the thin ends go under first
                if ((i + number) % 2 != 0 || grown < i || withered > LEAVES_GO - LEAVES_SOONER * i / STRETCHES)
                    continue;
                var way = to.subtract(from).normalize();
                var side = new Vec3(-way.z, 0, way.x).normalize().scale((i / 2 + number) % 2 == 0 ? 1 : -1);
                var out = side.scale(0.85).add(way.scale(0.5)).add(0, 0.2, 0).normalize();
                brush.leaf(to.add(0, PIXEL * 0.5, 0), out, out.cross(new Vec3(0, 1, 0)).normalize(), LEAFLET, 0, LEAFLET[3], leaf, light);
            }
        }
    }

    /** Spores drifting in the cloud, so it reads as dust rather than fog. */
    private static void specks(StrikeGround world, GlebeBrush brush, Burst burst, float age)
    {
        var random = new Random(burst.payload.seed() + 1);
        float out = spread(age);
        float left = GlebeBalance.FRUIT_STAYS_TICKS - age;
        for (int i = 0; i < SPECKS && !burst.cloud.isEmpty(); i++)
        {
            var home = burst.cloud.get(random.nextInt(burst.cloud.size()));
            double phase = random.nextDouble() * Math.PI * 2;
            var strayed = home.add((random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.3) * 0.5, (random.nextDouble() - 0.5) * 0.8);
            if (left < random.nextFloat() * CLOUD_THINS)
                continue;
            var at = burst.payload.at().lerp(strayed, out).add(Math.sin(age * 0.05 + phase) * SWAY * 1.5, Math.sin(age * 0.07 + phase * 2) * SWAY, Math.cos(age * 0.045 + phase) * SWAY * 1.5);
            brush.facing(at, SPORE, SPORE_COLOR, world.light(at));
        }
    }

    private static float spread(float age)
    {
        float gone = Mth.clamp(age / CLOUD_SPREADS, 0, 1);
        return 1 - (1 - gone) * (1 - gone);
    }

    private static void puffs(StrikeGround world, PoseStack.Pose pose, VertexConsumer buffer, Burst burst, float age, Vec3 camera, Vector3fc right, Vector3fc up)
    {
        float out = spread(age);
        float thick = PUFF_ALPHA * Mth.clamp((GlebeBalance.FRUIT_STAYS_TICKS - age) / CLOUD_THINS, 0, 1);
        int light = world.light(burst.payload.at());
        for (int i = 0; i < burst.cloud.size(); i++)
        {
            int hash = Mth.murmurHash3Mixer(burst.payload.seed() + i * 7919);
            double phase = (hash & 0xFF) * 0.1;
            var at = burst.payload.at().lerp(burst.cloud.get(i), out).add(Math.sin(age * 0.04 + phase) * SWAY, 0, Math.cos(age * 0.033 + phase) * SWAY).subtract(camera);
            float alpha = thick * (float) Math.clamp((at.length() - NEAR) / NEAR_FADE, 0, 1);
            if (alpha <= 0)
                continue;
            float size = 0.45F + 0.55F * out;
            float u0 = (hash >>> 8 & 1) * 0.5F, v0 = (hash >>> 9 & 1) * 0.5F, u1 = u0 + 0.5F, v1 = v0 + 0.5F;
            if ((hash >>> 10 & 1) == 0)
            {
                float swap = u0;
                u0 = u1;
                u1 = swap;
            }
            int color = ARGB.color((int) (alpha * 255), PUFF_TINT);
            corner(pose, buffer, at, right, up, -size, -size, u0, v1, color, light);
            corner(pose, buffer, at, right, up, size, -size, u1, v1, color, light);
            corner(pose, buffer, at, right, up, size, size, u1, v0, color, light);
            corner(pose, buffer, at, right, up, -size, size, u0, v0, color, light);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vector3fc right, Vector3fc up, float across, float high, float u, float v, int color, int light)
    {
        buffer.addVertex(pose, (float) at.x + right.x() * across + up.x() * high, (float) at.y + right.y() * across + up.y() * high, (float) at.z + right.z() * across + up.z() * high)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }
}
