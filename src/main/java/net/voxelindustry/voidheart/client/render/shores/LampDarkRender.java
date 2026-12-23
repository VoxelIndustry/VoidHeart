package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Lamplighter;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplighterPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.NaveLampBlock;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The dark of the Lamplighter's hall: while it is awake, a sheet of smoky near-black laid a hair over every walkable top of its hall, its floor, slabs,
 * stairs and dais, wherever no lit lamp's light reaches, so where it is safe to stand reads at a glance. The sheet is deepest well beyond the light and
 * fades out over a block or so either side of each lamp's reach, its edge wavering a little; a snuffed lamp's light closes in over a second and a
 * kindled one's opens out, and the whole falls over the hall as its keeper wakes and lifts as it sleeps or falls.
 * <p>
 * Entity translucent, full bright so the dark keeps its own colour, wound to face up, its smoke drifting slowly in world space. Each frame lays a quad on
 * every walkable cell its dark reaches, about fourteen hundred over a whole hall gone dark; the tops and the lamps are read from the blocks every couple
 * of seconds and kept.
 */
public final class LampDarkRender
{
    /** How dark the sheet is at its deepest, and how wide its edge fades across a lamp's reach and wavers, in blocks. */
    private static final int    DEEPEST     = 205;
    private static final double EDGE        = 1.2;
    private static final double WAVER       = 0.3;
    private static final double WAVER_SPEED = 0.045;
    /** How high over a top it lies, how many blocks one tile of its smoke covers and how fast the smoke drifts, in blocks a tick. */
    private static final float  LIFT        = 0.02F;
    private static final double TILE        = 4;
    private static final double DRIFT       = 0.006;
    /** How fast it falls over its hall and lifts, a share a tick, and how fast a lamp's light closes as it is snuffed and opens as it is kindled. */
    private static final float  FADE_IN     = 1 / 40F;
    private static final float  FADE_OUT    = 1 / 20F;
    private static final double CLOSES      = 0.35;
    private static final double OPENS       = 0.25;
    /** How far over its hall's floor a top may lie and still be laid over, how far off a hall is drawn, and how often its tops are read again. */
    private static final int    HIGHEST     = 4;
    private static final double SEEN_FROM   = 96;
    private static final int    REREAD      = 40;

    private static final Identifier DARK = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/lamplighter_dark.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucent(DARK);

    /** A hall as last read: the height of each cell's top or NaN where nobody walks, its lamps, how far each one's light shows and how dark it shows. */
    private static final class Hall
    {
        float[]        tops   = new float[0];
        List<BlockPos> lamps  = List.of();
        double[]       reach  = new double[0];
        long           readAt = Long.MIN_VALUE;
        float          shown;
        double         seenAt = -1;
    }

    private static final Map<BlockPos, Hall> HALLS = new HashMap<>();
    private static ClientLevel               hallsOf;

    private LampDarkRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(LampDarkRender::collectSubmits);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY)
            return;
        if (level != hallsOf)
        {
            HALLS.clear();
            hallsOf = level;
        }
        var levelState = context.levelState();
        Vec3 camera = levelState.cameraRenderState.pos;
        for (var lamplighter : level.getEntitiesOfClass(Lamplighter.class, new AABB(camera, camera).inflate(SEEN_FROM)))
            if (lamplighter.hallKnown())
                draw(context, level, lamplighter, levelState.worldPartialTicks, camera);
    }

    private static void draw(LevelRenderContext context, ClientLevel level, Lamplighter lamplighter, float partialTicks, Vec3 camera)
    {
        var low = lamplighter.hallLow();
        var high = lamplighter.hallHigh();
        int width = high.getX() + 1 - low.getX(), length = high.getZ() + 1 - low.getZ();
        if (width <= 0 || length <= 0)
            return;
        double radius = LamplighterPattern.radius(lamplighter.broken());
        var hall = HALLS.computeIfAbsent(low.immutable(), key -> new Hall());
        double now = GameClock.exact(level.getGameTime(), partialTicks);
        double ticks = hall.seenAt < 0 ? 0 : Math.clamp(now - hall.seenAt, 0, REREAD);
        hall.seenAt = now;
        float goal = lamplighter.isAwake() ? 1 : 0;
        hall.shown = approach(hall.shown, goal, (float) ticks * (goal > hall.shown ? FADE_IN : FADE_OUT));
        read(level, hall, low, width, length, radius);
        for (int i = 0; i < hall.lamps.size(); i++)
        {
            var state = level.getBlockState(hall.lamps.get(i));
            double light = state.is(ShoresContent.NAVE_LAMP) && NaveLampBlock.lit(state) ? radius : 0;
            hall.reach[i] = approach(hall.reach[i], light, ticks * (light > hall.reach[i] ? OPENS : CLOSES));
        }
        if (hall.shown <= 0)
            return;

        // The dark at each corner between cells, shared by the cells round it so the sheet runs on unbroken
        int[] dark = new int[(width + 1) * (length + 1)];
        boolean any = false;
        for (int row = 0; row <= length; row++)
            for (int column = 0; column <= width; column++)
            {
                int alpha = darkAt(hall, low.getX() + column, low.getZ() + row, now);
                dark[row * (width + 1) + column] = alpha;
                any |= alpha > 0;
            }
        if (!any)
            return;

        double drift = now * DRIFT / TILE;
        float shown = hall.shown;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (int row = 0; row < length; row++)
                for (int column = 0; column < width; column++)
                {
                    float top = hall.tops[row * width + column];
                    if (Float.isNaN(top))
                        continue;
                    int a00 = dark[row * (width + 1) + column], a10 = dark[row * (width + 1) + column + 1];
                    int a01 = dark[(row + 1) * (width + 1) + column], a11 = dark[(row + 1) * (width + 1) + column + 1];
                    if ((a00 | a10 | a01 | a11) == 0)
                        continue;
                    int x = low.getX() + column, z = low.getZ() + row;
                    float x0 = (float) (x - camera.x), x1 = x0 + 1, z0 = (float) (z - camera.z), z1 = z0 + 1;
                    float y = (float) (top + LIFT - camera.y);
                    // The smoke's tile from the cell's place, kept small so it stays sharp far from the world's middle
                    float u0 = (float) (Math.floorMod(x, (int) TILE * 16) / TILE), u1 = u0 + (float) (1 / TILE);
                    float v0 = (float) (Math.floorMod(z, (int) TILE * 16) / TILE + drift % 16), v1 = v0 + (float) (1 / TILE);
                    vertex(pose, buffer, x0, y, z0, u0, v0, scaled(a00, shown));
                    vertex(pose, buffer, x0, y, z1, u0, v1, scaled(a01, shown));
                    vertex(pose, buffer, x1, y, z1, u1, v1, scaled(a11, shown));
                    vertex(pose, buffer, x1, y, z0, u1, v0, scaled(a10, shown));
                }
        });
    }

    /** How dark a corner is, 0 to {@link #DEEPEST}, from how far it lies beyond the nearest light as each lamp's shows now, its edge wavering. */
    private static int darkAt(Hall hall, double x, double z, double now)
    {
        double beyond = Double.POSITIVE_INFINITY;
        for (int i = 0; i < hall.lamps.size(); i++)
            if (hall.reach[i] > 0)
            {
                var lamp = hall.lamps.get(i);
                beyond = Math.min(beyond, Math.hypot(x - lamp.getX() - 0.5, z - lamp.getZ() - 0.5) - hall.reach[i]);
            }
        if (beyond == Double.POSITIVE_INFINITY)
            return DEEPEST;
        beyond += WAVER * Math.sin(x * 1.7 + now * WAVER_SPEED) * Math.cos(z * 1.3 - now * WAVER_SPEED * 0.8);
        double t = Math.clamp((beyond + EDGE / 2) / EDGE, 0, 1);
        return (int) (DEEPEST * t * t * (3 - 2 * t));
    }

    private static int scaled(int alpha, float shown)
    {
        return ARGB.color((int) (alpha * shown), 0xFFFFFF);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    /**
     * Reads the hall's tops and lamps again every couple of seconds: each cell's top is the first block with a shape going down from a few blocks over
     * the floor, none where a wall or pillar stands that high or a lamp sits on its stand. A lamp newly found shows the light it gives at once.
     */
    private static void read(ClientLevel level, Hall hall, BlockPos low, int width, int length, double radius)
    {
        long now = level.getGameTime();
        if (hall.tops.length == width * length && now - hall.readAt < REREAD && now >= hall.readAt)
            return;
        float[] tops = new float[width * length];
        Arrays.fill(tops, Float.NaN);
        List<BlockPos> lamps = new ArrayList<>();
        var cursor = new BlockPos.MutableBlockPos();
        for (int row = 0; row < length; row++)
            for (int column = 0; column < width; column++)
                for (int y = low.getY() + HIGHEST; y >= low.getY() - 1; y--)
                {
                    cursor.set(low.getX() + column, y, low.getZ() + row);
                    var state = level.getBlockState(cursor);
                    if (state.is(ShoresContent.NAVE_LAMP))
                    {
                        lamps.add(cursor.immutable());
                        break;
                    }
                    var shape = state.getCollisionShape(level, cursor);
                    if (shape.isEmpty())
                        continue;
                    if (y < low.getY() + HIGHEST)
                        tops[row * width + column] = (float) (y + shape.max(Direction.Axis.Y));
                    break;
                }
        double[] reach = new double[lamps.size()];
        for (int i = 0; i < lamps.size(); i++)
        {
            int kept = hall.lamps.indexOf(lamps.get(i));
            var state = level.getBlockState(lamps.get(i));
            reach[i] = kept >= 0 ? hall.reach[kept] : NaveLampBlock.lit(state) ? radius : 0;
        }
        hall.tops = tops;
        hall.lamps = lamps;
        hall.reach = reach;
        hall.readAt = now;
    }

    private static float approach(float from, float to, float by)
    {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }

    private static double approach(double from, double to, double by)
    {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }
}
