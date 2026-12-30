package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The tentacle a breach lowers out of its sky tear from the descent on: a chain of chunky cubes of the rapture's meat, knots and bone spurs
 * ({@link TentacleShape}), its tip pushing out of the tear and lowering to the spire, searching over the crown, plunging in and docked there until the
 * spire falls from round it and leaves it slumped over the land ({@link TentacleSlump}), a slow swallow swelling up it on a beat ({@link TentacleDescent}). Every face is cut at the block
 * grid so the sprites keep a texel to a block pixel. Drawn
 * opaque, writing depth and culling the faces turned away, its light worked out here from the sky's and the overcast's, and with no fog, so it shows
 * from as far as the tear does. Rebuilt each frame from segment lists kept per breach, its throat's and its own, building only the faces turned toward
 * the camera.
 */
public final class SkyTentacleRender
{
    private static final RenderPipeline PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/sky_tentacle"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/sky_tentacle"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/sky_tentacle"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(true)
            .build());

    private static final RenderType TYPE = RenderType.create(MODID + "_sky_tentacle",
            RenderSetup.builder(PIPELINE).withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS).createRenderSetup());

    // Its root hangs this far under the sky tear's sheet
    private static final float ROOT_UNDER   = 2;
    // Its throat up the gullet: how dark its deepest segment is drawn, as a share of its light
    private static final float THROAT_DARK  = 0.08F;
    // How much each segment overlaps the next along it, as a share of a segment's length
    private static final float OVERLAP      = 0.15F;
    // Slumped loose, how far each segment reaches on past halfway to the next, over how far they are set off one another
    private static final float SLUMP_REACH  = 0.4F;
    // A spur: how far it juts and how thick, as shares of its segment's width
    private static final float SPUR_OUT     = 0.45F;
    private static final float SPUR_THICK   = 0.22F;
    // A swallow: how much wider it swells a segment, over how much of the length, and how red it lights the joints
    private static final float SWALLOW_SWELL = 0.28F;
    private static final float SWALLOW_SPAN  = 0.05F;
    private static final float SWALLOW_RED   = 0.35F;
    private static final float HARVEST_SWELL = 0.4F;
    // The least light it is ever drawn in, how much the overcast darkens it, and its faces' shades
    private static final float LEAST_LIGHT  = 0.22F;
    private static final float OVERCAST_DIM = 0.3F;
    private static final float SHADE_UP     = 1;
    private static final float SHADE_DOWN   = 0.5F;
    private static final float SHADE_NS     = 0.8F;
    private static final float SHADE_EW     = 0.62F;

    private static final Map<Long, List<TentacleShape.Segment>> SHAPES  = new HashMap<>();
    private static final Map<Long, List<TentacleShape.Segment>> THROATS = new HashMap<>();
    private static ClientLevel seen;

    private SkyTentacleRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(SkyTentacleRender::collectSubmits);
        // Left for the title screen, no frame comes to drop the old level: let it go now
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            SHAPES.clear();
            THROATS.clear();
            seen = null;
            lastDrawn = 0;
        }));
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
        if (level != seen)
        {
            SHAPES.clear();
            THROATS.clear();
            seen = level;
        }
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
        SHAPES.keySet().removeIf(node -> drawn.stream().noneMatch(entry -> entry.sky().node() == node));
        THROATS.keySet().removeIf(node -> drawn.stream().noneMatch(entry -> entry.sky().node() == node));
        if (drawn.isEmpty())
            return;
        lastDrawn = drawn.size();

        var camera = levelState.cameraRenderState.pos;
        var atlas = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var meat = new TextureAtlasSprite[TentacleShape.MEAT_SPRITES];
        for (int i = 0; i < meat.length; i++)
            meat[i] = atlas.getSprite(Identifier.fromNamespaceAndPath(MODID, "block/curse_rapture_mass" + i));
        var knots = new TextureAtlasSprite[TentacleShape.KNOT_SPRITES];
        for (int i = 0; i < knots.length; i++)
            knots[i] = atlas.getSprite(Identifier.fromNamespaceAndPath(MODID, "block/curse_rapture_knot" + i));
        var spurs = new TextureAtlasSprite[TentacleShape.SPUR_SPRITES];
        for (int i = 0; i < spurs.length; i++)
            spurs[i] = atlas.getSprite(Identifier.fromNamespaceAndPath(MODID, "block/curse_rapture_spur" + i));
        float day = minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, partialTicks);
        float light = Mth.clamp(day * (1 - OVERCAST_DIM * OvercastClient.thickness(partialTicks)), LEAST_LIGHT, 1);

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (var entry : drawn)
                drawTentacle(pose, buffer, camera, entry, now, light, meat, knots, spurs);
        });
    }

    private static void drawTentacle(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Drawn entry, double now, float light,
            TextureAtlasSprite[] meat, TextureAtlasSprite[] knots, TextureAtlasSprite[] spurs)
    {
        var sky = entry.sky();
        var moment = entry.moment();
        var segments = SHAPES.computeIfAbsent(sky.node(), node -> TentacleShape.segments(Breach.seedOf(node)));
        long seed = Breach.seedOf(sky.node());
        double rootY = SkyTearRender.HEIGHT - ROOT_UNDER;
        double cx = sky.x() + 0.5, cz = sky.z() + 0.5;
        double whole = rootY - sky.dockY();
        if (whole <= 1)
            return;
        double length = whole * moment.reached();
        double step = whole / TentacleShape.SEGMENTS;
        boolean docked = moment.phase() == TentacleDescent.Phase.DOCKED;
        float search = moment.phase() == TentacleDescent.Phase.SEARCHING ? moment.within() : -1;
        float loose = docked ? sky.grip().looseness(now) : 0;
        var ground = TentacleSlump.ground(Minecraft.getInstance().level, sky.x(), sky.y(), sky.z());
        // Docked, a swallow runs up it now and then; during the harvest one after another, swelling more. Fallen loose, it swallows nothing
        float[] swallows = !docked || sky.grip().loose() ? new float[0] : sky.stage() == HarvestStage.HARVEST ? TentacleDescent.harvestSwallows(moment.within())
                : new float[] { TentacleDescent.swallow(moment.within()) };
        float swell = sky.stage() == HarvestStage.HARVEST ? HARVEST_SWELL : SWALLOW_SWELL;

        // It comes from the gullet's depths: its throat reaches on up past the mouth, narrowing and darkening away
        var throat = THROATS.computeIfAbsent(sky.node(), node -> TentacleShape.throat(seed));
        // Its first segment overlaps the top of the uppermost one drawn below, however short the tentacle's segments are. Lowered all the way, the
        // tentacle's top lies a step under the mouth, and the throat comes down to meet it
        int last = segments.size() - 1;
        double topDown = 0;
        for (int index = 0; index <= last; index++)
        {
            double down = length - (last - index) * step;
            if (down >= -step * 0.5)
            {
                topDown = Math.max(0, down);
                break;
            }
        }
        double throatFoot = rootY - topDown + step * (1 + OVERLAP) / 2 - TentacleShape.THROAT_STEP * OVERLAP;
        for (int index = 0; index < throat.size(); index++)
        {
            var segment = throat.get(index);
            float depth = index / (throat.size() - 1F);
            double half = TentacleShape.THROAT_STEP * (1 + OVERLAP) / 2;
            double y = throatFoot + TentacleShape.THROAT_STEP * index + half;
            double x = cx + segment.offX(), z = cz + segment.offZ();
            float width = segment.width();
            var sprite = segment.knot() ? knots[segment.sprite()] : meat[segment.sprite()];
            box(pose, buffer, camera, sprite, x - width / 2, y - half, z - width / 2, x + width / 2, y + half, z + width / 2,
                    light * (1 + (THROAT_DARK - 1) * depth), 0);
        }

        for (int index = 0; index <= last; index++)
        {
            // The tip comes out first: each segment lies so far down as it stands from the tip
            double down = length - (last - index) * step;
            if (down < -step * 0.5)
                continue;
            down = Math.max(0, down);
            float s = (float) (down / whole);
            var segment = segments.get(index);
            float width = segment.width();
            float red = 0;
            for (float swallow : swallows)
            {
                if (swallow < 0)
                    continue;
                // A swallow runs from its foot up to the tear
                float at = 1 - swallow;
                float near = (float) Math.exp(-((s - at) * (s - at)) / (SWALLOW_SPAN * SWALLOW_SPAN));
                width *= 1 + swell * near;
                red = Math.max(red, SWALLOW_RED * near);
            }
            double x = cx + segment.offX(), y, z = cz + segment.offZ();
            double half = step * (1 + OVERLAP) / 2, halfX = width / 2, halfZ = width / 2;
            if (docked)
            {
                var lies = TentacleSlump.at(whole - down, whole, sky.dockY() - sky.y(), now, seed, loose, ground);
                x += lies[0];
                y = sky.y() + lies[1];
                z += lies[2];
                if (loose > 0)
                {
                    // Lying, bending or stretched, each reaches the next whichever way that is, and is as thick lying as it is wide
                    var under = TentacleSlump.at(whole - down - step / 2, whole, sky.dockY() - sky.y(), now, seed, loose, ground);
                    var over = TentacleSlump.at(whole - down + step / 2, whole, sky.dockY() - sky.y(), now, seed, loose, ground);
                    halfX = Math.max(halfX, Math.abs(over[0] - under[0]) / 2 + SLUMP_REACH * loose);
                    halfZ = Math.max(halfZ, Math.abs(over[2] - under[2]) / 2 + SLUMP_REACH * loose);
                    half += (Math.max(width / 2, Math.abs(over[1] - under[1]) * (1 + OVERLAP) / 2) - half) * loose;
                }
            }
            else
            {
                float[] sway = TentacleShape.sway(s, now, seed, false, search);
                x += sway[0];
                y = rootY - down;
                z += sway[1];
            }
            var sprite = segment.knot() ? knots[segment.sprite()] : meat[segment.sprite()];
            box(pose, buffer, camera, sprite, x - halfX, y - half, z - halfZ, x + halfX, y + half, z + halfZ, light, red);
            if (segment.spur() >= 0)
            {
                double out = width * SPUR_OUT, thick = Math.max(0.5, width * SPUR_THICK);
                int side = segment.spur();
                double dx = side == 1 ? 1 : side == 3 ? -1 : 0, dz = side == 0 ? -1 : side == 2 ? 1 : 0;
                double sx = x + dx * (width / 2 + out / 2), sz = z + dz * (width / 2 + out / 2);
                double hx = dx != 0 ? out / 2 : thick / 2, hz = dz != 0 ? out / 2 : thick / 2;
                box(pose, buffer, camera, spurs[segment.spurSprite()], sx - hx, y - thick / 2, sz - hz, sx + hx, y + thick / 2, sz + hz, light, 0);
            }
        }
    }

    /**
     * A box, each of its six faces cut at the block grid so its sprite keeps a texel to a block pixel, wound counter-clockwise seen from outside. Only
     * the faces turned toward the camera are built, since culling would drop the others anyway.
     */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, TextureAtlasSprite sprite, double x0, double y0, double z0,
            double x1, double y1, double z1, float light, float red)
    {
        // Up and down, across x and z
        if (camera.y > y1)
            face(pose, buffer, camera, sprite, light * SHADE_UP, red, 0, 1, 0, x0, x1, z0, z1, y1);
        if (camera.y < y0)
            face(pose, buffer, camera, sprite, light * SHADE_DOWN, red, 0, -1, 0, x0, x1, z0, z1, y0);
        // North and south, across x and y
        if (camera.z < z0)
            face(pose, buffer, camera, sprite, light * SHADE_NS, red, 0, 0, -1, x0, x1, y0, y1, z0);
        if (camera.z > z1)
            face(pose, buffer, camera, sprite, light * SHADE_NS, red, 0, 0, 1, x0, x1, y0, y1, z1);
        // West and east, across z and y
        if (camera.x < x0)
            face(pose, buffer, camera, sprite, light * SHADE_EW, red, -1, 0, 0, z0, z1, y0, y1, x0);
        if (camera.x > x1)
            face(pose, buffer, camera, sprite, light * SHADE_EW, red, 1, 0, 0, z0, z1, y0, y1, x1);
    }

    /**
     * One face of a box, lying at {@code at} along its normal, spanning a0 to a1 and b0 to b1 across it, cut into cells at whole blocks.
     */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, TextureAtlasSprite sprite, float shade, float red, int nx, int ny,
            int nz, double a0, double a1, double b0, double b1, double at)
    {
        float r = Math.min(1, shade + red), g = shade * (1 - red), b = shade * (1 - red);
        for (double a = a0; a < a1 - 1e-4; a = Math.floor(a) + 1)
        {
            double aEnd = Math.min(a1, Math.floor(a) + 1);
            for (double c = b0; c < b1 - 1e-4; c = Math.floor(c) + 1)
            {
                double cEnd = Math.min(b1, Math.floor(c) + 1);
                cell(pose, buffer, camera, sprite, r, g, b, nx, ny, nz, a, aEnd, c, cEnd, at);
            }
        }
    }

    private static void cell(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, TextureAtlasSprite sprite, float r, float g, float b, int nx, int ny,
            int nz, double a0, double a1, double c0, double c1, double at)
    {
        // Where in its block the cell lies, for its share of the sprite
        float ua0 = (float) (a0 - Math.floor(a0)), ua1 = (float) (a1 - Math.floor(a0));
        float vc0 = (float) (c0 - Math.floor(c0)), vc1 = (float) (c1 - Math.floor(c0));
        float u0 = sprite.getU(ua0), u1 = sprite.getU(ua1);
        float v0 = sprite.getV(1 - vc1), v1 = sprite.getV(1 - vc0);
        // Taken from the camera in double before narrowing, or it jitters far from the world's origin
        double x = camera.x, y = camera.y, z = camera.z;
        if (ny != 0)
        {
            // a is x, c is z; seen from above, counter-clockwise is west north, west south, east south, east north, and from below the other way round
            float h = (float) (at - y);
            float xa = (float) (a0 - x), xb = (float) (a1 - x), za = (float) (c0 - z), zb = (float) (c1 - z);
            if (ny > 0)
            {
                vertex(pose, buffer, xa, h, za, u0, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xa, h, zb, u0, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xb, h, zb, u1, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xb, h, za, u1, v1, r, g, b, nx, ny, nz);
            }
            else
            {
                vertex(pose, buffer, xb, h, za, u1, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xb, h, zb, u1, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xa, h, zb, u0, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xa, h, za, u0, v1, r, g, b, nx, ny, nz);
            }
        }
        else if (nz != 0)
        {
            // a is x, c is y; facing north, counter-clockwise is east top, east bottom, west bottom, west top
            float d = (float) (at - z);
            float xa = (float) (a0 - x), xb = (float) (a1 - x), ya = (float) (c0 - y), yb = (float) (c1 - y);
            if (nz < 0)
            {
                vertex(pose, buffer, xb, yb, d, u1, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xb, ya, d, u1, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xa, ya, d, u0, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xa, yb, d, u0, v0, r, g, b, nx, ny, nz);
            }
            else
            {
                vertex(pose, buffer, xa, yb, d, u0, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xa, ya, d, u0, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xb, ya, d, u1, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, xb, yb, d, u1, v0, r, g, b, nx, ny, nz);
            }
        }
        else
        {
            // a is z, c is y; facing west, counter-clockwise is north top, north bottom, south bottom, south top
            float d = (float) (at - x);
            float za = (float) (a0 - z), zb = (float) (a1 - z), ya = (float) (c0 - y), yb = (float) (c1 - y);
            if (nx < 0)
            {
                vertex(pose, buffer, d, yb, za, u0, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, d, ya, za, u0, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, d, ya, zb, u1, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, d, yb, zb, u1, v0, r, g, b, nx, ny, nz);
            }
            else
            {
                vertex(pose, buffer, d, yb, zb, u1, v0, r, g, b, nx, ny, nz);
                vertex(pose, buffer, d, ya, zb, u1, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, d, ya, za, u0, v1, r, g, b, nx, ny, nz);
                vertex(pose, buffer, d, yb, za, u0, v0, r, g, b, nx, ny, nz);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, float r, float g, float b, int nx,
            int ny, int nz)
    {
        buffer.addVertex(pose, x, y, z).setColor(r, g, b, 1).setUv(u, v).setUv1(0, 10).setLight(0xF000F0).setNormal(pose, nx, ny, nz);
    }
}
