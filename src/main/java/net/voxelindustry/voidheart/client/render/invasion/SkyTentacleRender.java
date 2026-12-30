package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.TentacleDescent;
import net.voxelindustry.voidheart.common.invasion.TentacleShape;
import net.voxelindustry.voidheart.common.invasion.TentacleSlump;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The tentacle a breach lowers out of its sky tear from the descent on: cords of muscle wound round one another ({@link TentacleShape}), rows of suckers
 * and hooks of bone on them, their ends coming apart as fingers past its tip. It pushes out of the tear and lowers to the spire, feels over the crown,
 * plunges in and clasps it, docked there until the spire falls from round it and leaves it slumped over the land ({@link TentacleSlump}), a slow swallow
 * swelling up it on a beat ({@link TentacleDescent}). It is one body: each cord's pieces share their corners, and its texture is laid by the block along
 * it, sixteen pixels to each, so nothing stretches or steps from one piece to the next. Drawn opaque, writing depth and culling the faces turned away,
 * its light worked out here from the sky's and the overcast's, and with no fog, so it shows from as far as the tear does. Rebuilt each frame, some three
 * thousand quads whatever its size.
 */
public final class SkyTentacleRender
{
    // Four tiles of four blocks a side, see sky_tentacle_texture.lua
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/sky_tentacle.png");

    private static final RenderPipeline PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/sky_tentacle"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/sky_tentacle"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/sky_tentacle"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(true)
            .build());

    private static final RenderType TYPE = RenderType.create(MODID + "_sky_tentacle",
            RenderSetup.builder(PIPELINE).withTexture("Sampler0", TEXTURE).createRenderSetup());

    // Its root hangs this far under the sky tear's sheet
    private static final float ROOT_UNDER   = 2;
    // Its throat up the gullet: how dark its deepest reach is drawn, as a share of its light
    private static final float THROAT_DARK  = 0.08F;
    // How many pieces its hanging length is drawn in
    private static final int   PIECES       = 64;
    // The shortest a piece of its throat is, in blocks, or one docked close under the tear would be cut into thousands
    private static final double THROAT_PIECE = 1;
    // How dark the grooves between its cords are, as a share of its light
    private static final float GROOVE_DARK  = 0.06F;
    // Past its tip its cords run on as fingers: how far, in how many pieces, and how thin they end, as a share of their thickness
    private static final float FINGERS       = 7;
    private static final int   FINGER_PIECES = 6;
    private static final float FINGER_END    = 0.2F;
    // How far the fingers spread, from 0 closed to a point to 1 wide open: lowering, feeling over the crown, clasping it, lying loose, and torn off
    private static final float SPREAD_LOWERING = 0.12F;
    private static final float SPREAD_SEARCH   = 0.95F;
    private static final float SPREAD_DOCKED   = 0.35F;
    private static final float SPREAD_LOOSE    = 0.2F;
    private static final float SPREAD_TORN     = 0.6F;
    private static final float SPREAD_WIDE     = 3.2F;
    // Feeling over the crown, its fingers open and close at this rate, in radians a tick, by this share
    private static final float FEEL_RATE       = 0.13F;
    private static final float FEEL_SHARE      = 0.45F;
    // Its suckers, along these cords: how far apart as a share of its width there, how wide, how thick their rim and how far they stand out, as shares
    // of their cord's half width
    private static final int[] SUCKER_CORDS = { 0, 2 };
    private static final float SUCKER_EVERY = 0.68F;
    private static final float SUCKER_HALF  = 0.62F;
    private static final float SUCKER_RIM   = 0.2F;
    private static final float SUCKER_OUT   = 0.22F;
    // Its hooks, along these: how far apart as a share of its width, how much that strays, how thick at the root and how long, as shares of their cord's
    private static final int[] HOOK_CORDS   = { 1, 3, 4 };
    private static final float HOOK_EVERY   = 2.2F;
    private static final float HOOK_STRAY   = 0.5F;
    private static final float HOOK_HALF    = 0.36F;
    private static final float HOOK_OUT     = 2;
    // A swallow: how much wider it swells it, over how much of the length, and how red it lights the grooves and the cords
    private static final float SWALLOW_SWELL  = 0.28F;
    private static final float SWALLOW_SPAN   = 0.05F;
    private static final float SWALLOW_GROOVE = 0.75F;
    private static final float SWALLOW_RED    = 0.12F;
    private static final float HARVEST_SWELL  = 0.4F;
    // How much its width grows a block up it, near enough, for spacing what grows on it
    private static final double TAPER = 0.06;
    // The least light it is ever drawn in, how much the overcast darkens it, and its faces' shades
    private static final float LEAST_LIGHT  = 0.22F;
    private static final float OVERCAST_DIM = 0.3F;
    private static final float SHADE_UP     = 1;
    private static final float SHADE_DOWN   = 0.5F;
    private static final float SHADE_NS     = 0.8F;
    private static final float SHADE_EW     = 0.62F;

    // The texture's tiles
    private static final int MEAT    = 0;
    private static final int HOLLOW  = 1;
    private static final int GRISTLE = 2;
    private static final int BONE    = 3;

    private SkyTentacleRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(SkyTentacleRender::collectSubmits);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> lastDrawn = 0));
    }

    private record Drawn(BreachSkies.Sky sky, TentacleDescent.Moment moment, double elapsed)
    {
    }

    // Torn loose, how long what is left of it takes to draw back up into the tear, and the share of it that fell
    private static final float RETRACT_TICKS = 15 * 20;
    private static final float TORN_SHARE    = 0.15F;

    /**
     * Where a calling breach's tentacle stands at a time, the server's moment held in a search while the spire isn't whole to dock in.
     */
    static TentacleDescent.Moment moment(BreachSkies.Sky sky, double elapsed)
    {
        if (sky.docked())
            return TentacleDescent.at(Math.max(elapsed, TentacleDescent.TOTAL_TICKS));
        double searchEnds = TentacleDescent.LOWER_TICKS + TentacleDescent.SEARCH_TICKS;
        // Its first search done, it plunges into the crown as the server docks it; only when the server holds it back past that, the spire not whole,
        // does it go on searching
        if (elapsed >= searchEnds && elapsed < TentacleDescent.TOTAL_TICKS)
            return TentacleDescent.at(elapsed);
        if (elapsed >= searchEnds)
            elapsed = TentacleDescent.LOWER_TICKS + (elapsed - TentacleDescent.LOWER_TICKS) % TentacleDescent.SEARCH_TICKS;
        return TentacleDescent.at(elapsed);
    }

    /**
     * How many tentacles were drawn last frame, for tests.
     */
    public static int drawn()
    {
        return lastDrawn;
    }

    private static int lastDrawn;

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        lastDrawn = 0;
        if (level == null || level.dimension() != Level.OVERWORLD)
            return;
        var levelState = context.levelState();
        float partialTicks = levelState.worldPartialTicks;
        double now = GameClock.exact(level.getGameTime(), partialTicks);
        var drawn = new ArrayList<Drawn>();
        for (var sky : BreachSkiesClient.skies())
        {
            if (sky.severedAt() != Long.MIN_VALUE)
            {
                // Torn loose, what is left of it draws back up into the tear, swaying free
                float retract = (float) ((now - sky.severedAt()) / RETRACT_TICKS);
                if (retract >= 0 && retract < 1)
                    drawn.add(new Drawn(sky, new TentacleDescent.Moment(TentacleDescent.Phase.LOWERING, (1 - TORN_SHARE) * (1 - retract * retract), 0), -1));
                continue;
            }
            if (!sky.stage().atLeast(HarvestStage.DESCENT) || sky.descentFrom() == Long.MIN_VALUE)
                continue;
            double elapsed = now - sky.descentFrom();
            var moment = moment(sky, elapsed);
            if (moment.phase() == TentacleDescent.Phase.NONE || moment.reached() <= 0)
                continue;
            drawn.add(new Drawn(sky, moment, elapsed));
        }
        if (drawn.isEmpty())
            return;
        lastDrawn = drawn.size();

        var camera = levelState.cameraRenderState.pos;
        float day = minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, partialTicks);
        float light = Mth.clamp(day * (1 - OVERCAST_DIM * OvercastClient.thickness(partialTicks)), LEAST_LIGHT, 1);

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (var entry : drawn)
                drawTentacle(pose, buffer, camera, entry, now, light);
        });
    }

    /**
     * A tentacle's line and what lies round it at each of its points, from up in its throat to its fingers' ends, all from the camera.
     *
     * @param up    how far up its flesh from its tip, below 0 along its fingers
     * @param along how far along it from its tip, in blocks as it lies, for its texture
     * @param side  a direction square to it, carried down it without turning about it, and {@code over} square to both
     */
    private record Line(Vec3[] at, double[] up, double[] along, float[] half, float[] light, float[] red, Vec3[] side, Vec3[] over)
    {
    }

    /**
     * One of its cords at each point of its line: its middle, the way out from the tentacle's middle, the way across it, and half its thickness.
     */
    private record Cord(Line line, Vec3[] at, Vec3[] out, Vec3[] across, double[] half)
    {
        /**
         * What lies at a place between two of its points.
         */
        private Spot spot(double place)
        {
            int index = Math.clamp((int) place, 0, at.length - 2);
            double into = place - index;
            var down = at[index + 1].subtract(at[index]).normalize();
            var outward = out[index].lerp(out[index + 1], into);
            outward = outward.subtract(down.scale(outward.dot(down))).normalize();
            return new Spot(at[index].lerp(at[index + 1], into), outward, down, down.cross(outward), Mth.lerp(into, half[index], half[index + 1]),
                    (float) Mth.lerp(into, line.light[index], line.light[index + 1]), (float) Mth.lerp(into, line.red[index], line.red[index + 1]));
        }
    }

    private record Spot(Vec3 at, Vec3 out, Vec3 down, Vec3 across, double half, float light, float red)
    {
    }

    private static void drawTentacle(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Drawn entry, double now, float light)
    {
        var sky = entry.sky();
        double whole = SkyTearRender.HEIGHT - ROOT_UNDER - sky.dockY();
        if (whole <= 1)
            return;
        long seed = Breach.seedOf(sky.node());
        // Torn loose, its lowest reach is gone
        double torn = entry.elapsed() < 0 ? whole * TORN_SHARE : 0;
        var line = line(camera, entry, now, light, whole, torn, seed);
        float spread = spread(entry, now);
        var cords = new Cord[TentacleShape.CORDS];
        for (int cord = 0; cord < cords.length; cord++)
        {
            cords[cord] = cord(line, cord, spread, seed);
            drawCord(pose, buffer, cords[cord], cord);
        }
        for (int cord : SUCKER_CORDS)
            drawAlong(line, SUCKER_EVERY, 0, seed + cord, place -> drawSucker(pose, buffer, cords[cord].spot(place)));
        for (int cord : HOOK_CORDS)
            drawAlong(line, HOOK_EVERY, HOOK_STRAY, seed + cord, place -> drawHook(pose, buffer, cords[cord].spot(place)));
    }

    /**
     * How far its fingers spread now.
     */
    private static float spread(Drawn entry, double now)
    {
        if (entry.elapsed() < 0)
            return SPREAD_TORN;
        var moment = entry.moment();
        return switch (moment.phase())
        {
            case SEARCHING ->
            {
                float feels = (float) Math.sin(Math.PI * moment.within());
                yield Mth.lerp(feels, SPREAD_LOWERING, SPREAD_SEARCH * (1 - FEEL_SHARE * (0.5F + 0.5F * (float) Math.sin(now * FEEL_RATE))));
            }
            case DOCKING -> Mth.lerp(moment.within(), SPREAD_LOWERING, SPREAD_DOCKED);
            case DOCKED -> Mth.lerp(entry.sky().grip().looseness(now), SPREAD_DOCKED, SPREAD_LOOSE);
            default -> SPREAD_LOWERING;
        };
    }

    private static Line line(Vec3 camera, Drawn entry, double now, float light, double whole, double torn, long seed)
    {
        var sky = entry.sky();
        var moment = entry.moment();
        // How far up its flesh the tear's mouth is now
        double length = torn + whole * moment.reached();
        double step = whole / PIECES;
        double throatStep = Math.max(step, THROAT_PIECE);
        int below = (int) Math.ceil((length - torn) / step);
        int hanging = below + (int) Math.ceil(TentacleShape.THROAT / throatStep);
        int count = hanging + 1 + FINGER_PIECES;
        var line = new Line(new Vec3[count], new double[count], new double[count], new float[count], new float[count], new float[count], new Vec3[count], new Vec3[count]);

        boolean docked = moment.phase() == TentacleDescent.Phase.DOCKED;
        float search = moment.phase() == TentacleDescent.Phase.SEARCHING ? moment.within() : -1;
        float loose = docked ? sky.grip().looseness(now) : 0;
        var ground = TentacleSlump.ground(Minecraft.getInstance().level, sky.x(), sky.y(), sky.z());
        // Docked, a swallow runs up it now and then; during the harvest one after another, swelling more. Fallen loose, it swallows nothing
        float[] swallows = !docked || sky.grip().loose() ? new float[0] : sky.stage() == HarvestStage.HARVEST ? TentacleDescent.harvestSwallows(moment.within())
                : new float[] { TentacleDescent.swallow(moment.within()) };
        float swell = sky.stage() == HarvestStage.HARVEST ? HARVEST_SWELL : SWALLOW_SWELL;

        double rootY = SkyTearRender.HEIGHT - ROOT_UNDER;
        // Taken from the camera in double, or it jitters far from the world's origin
        double cx = sky.x() + 0.5 - camera.x, cz = sky.z() + 0.5 - camera.z;
        for (int index = 0; index < count; index++)
        {
            boolean finger = index > hanging;
            int rise = hanging - index;
            double up = finger ? torn + FINGERS * rise / FINGER_PIECES : torn + Math.min(rise, below) * step + Math.max(0, rise - below) * throatStep;
            line.up[index] = up;
            double down = length - up;
            float s = (float) Math.clamp(down / whole, 0, 1);
            double width = TentacleShape.width(Math.max(up, 0), length, whole, seed);
            for (float swallow : swallows)
            {
                if (swallow < 0)
                    continue;
                // A swallow runs from its foot up to the tear, and fades over the throat past it rather than filling it whole
                float off = (float) (down / whole - 1 + swallow) / SWALLOW_SPAN;
                float near = (float) Math.exp(-off * off);
                width *= 1 + swell * near;
                line.red[index] = Math.max(line.red[index], near);
            }
            line.half[index] = (float) (width / 2);
            line.light[index] = light * (1 + (THROAT_DARK - 1) * (float) Math.clamp(-down / TentacleShape.THROAT, 0, 1));
            if (finger)
            {
                // Its fingers run straight on from its tip
                var on = line.at[hanging].subtract(line.at[hanging - 1]).normalize();
                var at = line.at[hanging].add(on.scale(FINGERS * (index - hanging) / FINGER_PIECES));
                // Lying loose, they are kept on the land as the rest of it is
                if (loose > 0)
                {
                    double land = sky.y() + TentacleSlump.LIFT + ground.height(at.x - cx, at.z - cz) - camera.y;
                    at = at.add(0, Math.max(0, land - at.y) * loose, 0);
                }
                line.at[index] = at;
            }
            else if (down < 0)
                line.at[index] = new Vec3(cx, rootY - down - camera.y, cz);
            else if (docked)
            {
                var lies = TentacleSlump.at(up, whole, sky.dockY() - sky.y(), now, seed, loose, ground);
                line.at[index] = new Vec3(cx + lies[0], sky.y() + lies[1] - camera.y, cz + lies[2]);
            }
            else
            {
                float[] sway = TentacleShape.sway(s, now, seed, false, search);
                line.at[index] = new Vec3(cx + sway[0], rootY - down - camera.y, cz + sway[1]);
            }
        }
        // From its true tip even when that is torn off, so its texture stays where it was
        line.along[count - 1] = torn - FINGERS;
        for (int index = count - 2; index >= 0; index--)
            line.along[index] = line.along[index + 1] + line.at[index].distanceTo(line.at[index + 1]);
        var side = new Vec3(1, 0, 0);
        for (int index = 0; index < count; index++)
        {
            var down = line.at[Math.min(index + 1, count - 1)].subtract(line.at[Math.max(index - 1, 0)]).normalize();
            side = side.subtract(down.scale(side.dot(down))).normalize();
            line.side[index] = side;
            line.over[index] = down.cross(side);
        }
        return line;
    }

    private static Cord cord(Line line, int which, float spread, long seed)
    {
        int count = line.at.length;
        var cord = new Cord(line, new Vec3[count], new Vec3[count], new Vec3[count], new double[count]);
        for (int index = 0; index < count; index++)
        {
            double angle = TentacleShape.cordAngle(which, line.up[index], seed);
            double cos = Math.cos(angle), sin = Math.sin(angle);
            var out = line.side[index].scale(cos).add(line.over[index].scale(sin));
            double half = line.half[index] * TentacleShape.cordHalf(which, line.up[index], seed);
            double off = line.half[index] - half;
            int past = index - (count - 1 - FINGER_PIECES);
            if (past > 0)
            {
                float finger = past / (float) FINGER_PIECES;
                half *= 1 + (FINGER_END - 1) * finger;
                off *= 1 + (SPREAD_WIDE * spread - 1) * finger;
            }
            cord.out[index] = out;
            cord.across[index] = line.over[index].scale(cos).subtract(line.side[index].scale(sin));
            cord.half[index] = half;
            cord.at[index] = line.at[index].add(out.scale(off));
        }
        return cord;
    }

    /**
     * A cord's outer face and its two flanks sinking into the grooves beside it; its inner face lies inside the others but along its finger.
     */
    private static void drawCord(PoseStack.Pose pose, VertexConsumer buffer, Cord cord, int which)
    {
        var line = cord.line;
        int count = cord.at.length, tip = count - 1 - FINGER_PIECES;
        // Each cord's texture is set off the others', so no two show the same pixels side by side
        float off = which * 1.4375F;
        for (int index = 0; index < count - 1; index++)
        {
            int next = index + 1;
            var a = corners(cord, index);
            var b = corners(cord, next);
            float v0 = (float) line.along[index], v1 = (float) line.along[next];
            float h0 = (float) cord.half[index], h1 = (float) cord.half[next];
            float l0 = line.light[index], l1 = line.light[next];
            float r0 = line.red[index], r1 = line.red[next];
            // The grooves open out into the light over the fingers' first piece
            float deep0 = index > tip ? l0 : l0 * GROOVE_DARK, deep1 = next > tip ? l1 : l1 * GROOVE_DARK;
            float lit0 = r0 * SWALLOW_RED, lit1 = r1 * SWALLOW_RED, glow0 = r0 * SWALLOW_GROOVE, glow1 = r1 * SWALLOW_GROOVE;
            // Corners run round the cord: outer left, outer right, inner right, inner left
            quad(pose, buffer, MEAT, cord.out[index], a[0], a[1], b[1], b[0], off - h0, off + h0, off + h1, off - h1, v0, v1, l0, l0, l1, l1, lit0, lit0, lit1, lit1);
            quad(pose, buffer, MEAT, cord.across[index], a[1], a[2], b[2], b[1], off + h0, off + 3 * h0, off + 3 * h1, off + h1, v0, v1, l0, deep0, deep1, l1, lit0,
                    glow0, glow1, lit1);
            quad(pose, buffer, MEAT, cord.across[index].reverse(), a[0], a[3], b[3], b[0], off - h0, off - 3 * h0, off - 3 * h1, off - h1, v0, v1, l0, deep0, deep1, l1,
                    lit0, glow0, glow1, lit1);
            if (index >= tip)
                quad(pose, buffer, HOLLOW, cord.out[index].reverse(), a[2], a[3], b[3], b[2], h0, -h0, -h1, h1, v0, v1, deep0, deep0, deep1, deep1, 0, 0, 0, 0);
        }
        // Its finger's end, and the top of its throat, seen from over the tear
        drawEnd(pose, buffer, cord, count - 1, count - 2);
        drawEnd(pose, buffer, cord, 0, 1);
    }

    private static void drawEnd(PoseStack.Pose pose, VertexConsumer buffer, Cord cord, int end, int before)
    {
        var at = corners(cord, end);
        float h = (float) cord.half[end], l = cord.line.light[end];
        quad(pose, buffer, MEAT, cord.at[end].subtract(cord.at[before]), at[0], at[1], at[2], at[3], -h, h, h, -h, -h, h, l, l, l, l, 0, 0, 0, 0);
    }

    private static Vec3[] corners(Cord cord, int index)
    {
        var out = cord.out[index].scale(cord.half[index]);
        var across = cord.across[index].scale(cord.half[index]);
        var at = cord.at[index];
        return new Vec3[] { at.add(out).subtract(across), at.add(out).add(across), at.subtract(out).add(across), at.subtract(out).subtract(across) };
    }

    @FunctionalInterface
    private interface Placed
    {
        void at(double place);
    }

    /**
     * Goes up its hanging length from its tip, a step at a time by its width there, to every place something grows, bound to its flesh so that it comes
     * down with it.
     */
    private static void drawAlong(Line line, float every, float stray, long seed, Placed placed)
    {
        int tip = line.at.length - 1 - FINGER_PIECES;
        var random = new java.util.Random(seed * 0x5DEECE66DL + 11);
        // From its true tip even when that is torn off, so what is left keeps what grew on it where it was
        double up = 1;
        int index = tip;
        while (up < line.up[0])
        {
            while (line.up[index - 1] <= up)
                index--;
            if (up >= line.up[tip])
                placed.at(index - (up - line.up[index]) / (line.up[index - 1] - line.up[index]));
            // By its taper alone, as its swells and swallows would set them wandering
            double width = TentacleShape.TIP_WIDTH + up * TAPER;
            up += width * every * (1 + stray * (random.nextFloat() * 2 - 1));
        }
    }

    /**
     * A sucker: a square rim of gristle round a dark hollow, on its cord's outer face.
     */
    private static void drawSucker(PoseStack.Pose pose, VertexConsumer buffer, Spot spot)
    {
        double half = spot.half * SUCKER_HALF, rim = half * SUCKER_RIM * 2, out = spot.half * SUCKER_OUT;
        // Sunk a little into its cord, which curves under it
        var foot = spot.at.add(spot.out.scale(spot.half - out));
        var top = spot.at.add(spot.out.scale(spot.half + out));
        for (int hand = -1; hand <= 1; hand += 2)
        {
            var aside = spot.across.scale(hand * (half - rim / 2));
            box(pose, buffer, GRISTLE, foot.add(aside), top.add(aside), spot.across, spot.down, rim / 2, half, rim / 2, half, spot);
            var on = spot.down.scale(hand * (half - rim / 2));
            box(pose, buffer, GRISTLE, foot.add(on), top.add(on), spot.across, spot.down, half - rim, rim / 2, half - rim, rim / 2, spot);
        }
        var floor = spot.at.add(spot.out.scale(spot.half + out * 0.3));
        box(pose, buffer, HOLLOW, foot, floor, spot.across, spot.down, half - rim, half - rim, half - rim, half - rim, spot);
    }

    /**
     * A hook of bone, bending toward the tip as it narrows.
     */
    private static void drawHook(PoseStack.Pose pose, VertexConsumer buffer, Spot spot)
    {
        double thick = spot.half * HOOK_HALF, reach = spot.half * HOOK_OUT / 3;
        var from = spot.at.add(spot.out.scale(spot.half * 0.8));
        for (int piece = 0; piece < 3; piece++)
        {
            double bend = 0.25 + piece * 0.5;
            var way = spot.out.scale(Math.cos(bend)).add(spot.down.scale(Math.sin(bend)));
            var to = from.add(way.scale(reach));
            var square = spot.across.cross(way);
            double a = thick * (1 - piece * 0.27), b = thick * (1 - (piece + 1) * 0.27);
            // Each piece starts a little inside the last, so no gap opens where it bends
            box(pose, buffer, BONE, from.subtract(way.scale(a * 0.3)), to, spot.across, square, a, a, b, b, spot);
            from = to;
        }
    }

    /**
     * A box from one point to another, half as wide each way as given at either end, without the face it stands on.
     */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, int tile, Vec3 from, Vec3 to, Vec3 x, Vec3 z, double x0, double z0, double x1, double z1,
            Spot spot)
    {
        float light = spot.light, red = spot.red * SWALLOW_RED;
        float tall = (float) from.distanceTo(to);
        var a = new Vec3[4];
        var b = new Vec3[4];
        for (int corner = 0; corner < 4; corner++)
        {
            int sx = corner == 0 || corner == 3 ? -1 : 1, sz = corner < 2 ? -1 : 1;
            a[corner] = from.add(x.scale(sx * x0)).add(z.scale(sz * z0));
            b[corner] = to.add(x.scale(sx * x1)).add(z.scale(sz * z1));
        }
        for (int corner = 0; corner < 4; corner++)
        {
            int next = (corner + 1) % 4;
            boolean wide = corner % 2 == 0;
            float w0 = (float) (wide ? x0 : z0), w1 = (float) (wide ? x1 : z1);
            var outward = corner == 0 ? z.reverse() : corner == 1 ? x : corner == 2 ? z : x.reverse();
            quad(pose, buffer, tile, outward, a[corner], a[next], b[next], b[corner], -w0, w0, w1, -w1, 0, tall, light, light, light, light, red, red, red, red);
        }
        quadFlat(pose, buffer, tile, to.subtract(from), b, (float) x1, (float) z1, light, red);
    }

    private static void quadFlat(PoseStack.Pose pose, VertexConsumer buffer, int tile, Vec3 outward, Vec3[] at, float x, float z, float light, float red)
    {
        quad(pose, buffer, tile, outward, at[0], at[1], at[2], at[3], -x, x, x, -x, -z, z, light, light, light, light, red, red, red, red);
    }

    /**
     * A quad from its corners in order round it, wound counter-clockwise as seen from the way it faces. {@code u} is given at each corner, {@code v} at
     * the first two and at the last two, both in blocks.
     */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int tile, Vec3 outward, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float ua, float ub, float uc,
            float ud, float v0, float v1, float la, float lb, float lc, float ld, float ra, float rb, float rc, float rd)
    {
        var normal = c.subtract(a).cross(d.subtract(b));
        double long2 = normal.lengthSqr();
        if (long2 < 1e-12)
            return;
        normal = normal.scale(1 / Math.sqrt(long2));
        boolean turned = normal.dot(outward) < 0;
        if (turned)
            normal = normal.reverse();
        // Seen from behind, it would be culled
        if (normal.dot(a) > 0 && normal.dot(b) > 0 && normal.dot(c) > 0 && normal.dot(d) > 0)
            return;
        float shade = (float) (normal.x * normal.x * SHADE_EW + normal.z * normal.z * SHADE_NS + normal.y * normal.y * (normal.y > 0 ? SHADE_UP : SHADE_DOWN));
        if (turned)
        {
            vertex(pose, buffer, d, ud, v1, tile, ld * shade, rd);
            vertex(pose, buffer, c, uc, v1, tile, lc * shade, rc);
            vertex(pose, buffer, b, ub, v0, tile, lb * shade, rb);
            vertex(pose, buffer, a, ua, v0, tile, la * shade, ra);
        }
        else
        {
            vertex(pose, buffer, a, ua, v0, tile, la * shade, ra);
            vertex(pose, buffer, b, ub, v0, tile, lb * shade, rb);
            vertex(pose, buffer, c, uc, v1, tile, lc * shade, rc);
            vertex(pose, buffer, d, ud, v1, tile, ld * shade, rd);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int tile, float light, float red)
    {
        // Its light, and how red it glows, which the shader lays over the texture; its normal is spent on its light already
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(light, Math.min(1, red), 0, 1).setUv(u, v).setUv1(tile % 2, tile / 2)
                .setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
}
