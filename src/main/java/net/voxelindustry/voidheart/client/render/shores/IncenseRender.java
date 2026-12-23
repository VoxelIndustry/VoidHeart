package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Thurifer;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThuriferIncense;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Thurifer's incense: while it is awake, a bank of pale smoke stands in its hall as {@link ThuriferIncense} lays it, rolling out over a few seconds as
 * each rune breaks, gathering as it wakes and thinning away as it sleeps or falls. Seen from outside, the bank is a crowd of soft puffs facing the eye,
 * a few blocks apart in three layers, so a few deep already hide what lies behind; its front thins over a couple of blocks, and the puffs sway slowly.
 * Inside it the fog closes to a few blocks and turns the smoke's grey, so its rings and its hand come out of the haze close.
 * <p>
 * Entity translucent, lit by the hall's light where each puff stands, faced up so every puff takes the same light. Each frame lays a quad per puff
 * in the bank, about nine hundred over a hall filled at its last rune; the hall's tops and light are read every couple of seconds and kept.
 */
public final class IncenseRender
{
    /** How far apart the puffs stand, how far each strays from its place, and how wide each is, in blocks. */
    private static final int    SPACING     = 2;
    private static final double STRAY       = 0.6;
    private static final float  HALF        = 1.6F;
    /** How high over the hall's floor each layer of puffs stands, and how far over a top the lowest one it keeps must be. */
    private static final float[] LAYERS     = { 1.3F, 3.5F, 5.6F };
    private static final float  CLEAR_TOP   = 0.7F;
    /** Over how many blocks inside its front the bank thickens, and how far a puff stands in front of where its own place says. */
    private static final double EDGE        = 2.5;
    private static final double LEAD        = 0.6;
    /** How close to the eye a puff fades away, so it never covers the view, and over how far. */
    private static final double NEAR        = 2;
    private static final double NEAR_FADE   = 2.5;
    /** How far and how fast each puff sways and its texture drifts. */
    private static final double SWAY        = 0.35;
    private static final double SWAY_SPEED  = 0.02;
    /** How fast the bank rolls out as runes break, in blocks a tick, and how fast it gathers and thins as its keeper wakes and sleeps, a share a tick. */
    public static final double  ROLLS       = 0.06;
    private static final float  GATHERS     = 1 / 60F;
    private static final float  THINS       = 1 / 30F;
    /** How far over its hall's floor a top may lie and still be smoked over, how far off a hall is drawn, and how often its tops are read again. */
    private static final int    HIGHEST     = 4;
    private static final double SEEN_FROM   = 96;
    private static final int    REREAD      = 40;
    /** How long a hall's bank is kept for the fog after its keeper was last seen, in ticks. */
    private static final long   KEPT        = 10;

    /** Inside the bank: where the fog starts and ends, over how deep inside it closes, how near its top it opens again, and its grey. */
    private static final float  FOG_START   = 1;
    private static final float  FOG_END     = 6;
    private static final double FOG_CLOSES  = 1.5;
    private static final double FOG_TOP     = 1.5;
    private static final int    FOG_TINT    = 0xB4B0A8;

    private static final Identifier PUFF = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/incense_puff.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucent(PUFF);

    /** A hall's bank as last seen: its corners, the height of each cell's top or NaN where nobody walks, the light there, and how far it has rolled. */
    private static final class Hall
    {
        int     x0, y0, z0, x1, z1;
        long    seed;
        float[] tops   = new float[0];
        int[]   light  = new int[0];
        long    readAt = Long.MIN_VALUE;
        double  reach  = -1;
        float   shown;
        double  seenAt = -1;
    }

    private static final Map<BlockPos, Hall> HALLS = new HashMap<>();
    private static Level                     hallsOf;

    private IncenseRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(IncenseRender::collectSubmits);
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
        for (var thurifer : level.getEntitiesOfClass(Thurifer.class, new AABB(camera, camera).inflate(SEEN_FROM)))
            if (thurifer.hallKnown())
                draw(context, level, thurifer, levelState.worldPartialTicks, camera);
    }

    private static void draw(LevelRenderContext context, ClientLevel level, Thurifer thurifer, float partialTicks, Vec3 camera)
    {
        var low = thurifer.hallLow();
        var high = thurifer.hallHigh();
        int width = high.getX() + 1 - low.getX(), length = high.getZ() + 1 - low.getZ();
        if (width <= 0 || length <= 0)
            return;
        var hall = HALLS.computeIfAbsent(low.immutable(), key -> new Hall());
        hall.x0 = low.getX();
        hall.y0 = low.getY();
        hall.z0 = low.getZ();
        hall.x1 = high.getX();
        hall.z1 = high.getZ();
        hall.seed = low.asLong();
        double now = GameClock.exact(level.getGameTime(), partialTicks);
        double ticks = hall.seenAt < 0 ? 0 : Math.clamp(now - hall.seenAt, 0, REREAD);
        hall.seenAt = now;
        float goal = thurifer.isAwake() && thurifer.isAlive() ? 1 : 0;
        hall.shown = approach(hall.shown, goal, (float) ticks * (goal > hall.shown ? GATHERS : THINS));
        double reach = ThuriferIncense.reach(thurifer.broken());
        // Waking, it starts round the throne; as runes break it rolls on, and as the fight is laid out again it is gone at once
        hall.reach = hall.reach < 0 || reach < hall.reach || hall.shown <= 0 ? reach : Math.min(reach, hall.reach + ticks * ROLLS);
        read(level, hall, width, length);
        if (hall.shown <= 0)
            return;

        var orientation = context.levelState().cameraRenderState.orientation;
        var right = orientation.transform(new Vector3f(HALF, 0, 0));
        var up = orientation.transform(new Vector3f(0, HALF, 0));
        float shown = hall.shown;
        double sway = now * SWAY_SPEED;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (int row = 0; row < length; row += SPACING)
                for (int column = 0; column < width; column += SPACING)
                {
                    int x = hall.x0 + column, z = hall.z0 + row;
                    int hash = Mth.murmurHash3Mixer(x * 31 + z * 7919 + (int) hall.seed);
                    double px = x + 0.5 + STRAY * ((hash & 0xFF) / 127.5 - 1) + SWAY * Math.sin(sway + (hash >>> 8 & 0xFF) * 0.1);
                    double pz = z + 0.5 + STRAY * ((hash >>> 16 & 0xFF) / 127.5 - 1) + SWAY * Math.cos(sway * 0.8 + (hash >>> 24 & 0xFF) * 0.1);
                    int cell = Mth.clamp((int) Math.floor(pz) - hall.z0, 0, length - 1) * width + Mth.clamp((int) Math.floor(px) - hall.x0, 0, width - 1);
                    float top = hall.tops[cell];
                    if (Float.isNaN(top))
                        continue;
                    double inside = ThuriferIncense.inside(px, pz, hall.x0, hall.z0, hall.x1, hall.reach, hall.seed) + LEAD;
                    float thick = (float) Math.clamp(inside / EDGE, 0, 1) * shown;
                    if (thick <= 0)
                        continue;
                    for (int layer = 0; layer < LAYERS.length; layer++)
                    {
                        float y = hall.y0 + LAYERS[layer];
                        if (y < top + CLEAR_TOP)
                            continue;
                        double near = Math.sqrt((px - camera.x) * (px - camera.x) + (y - camera.y) * (y - camera.y) + (pz - camera.z) * (pz - camera.z));
                        float alpha = thick * (float) Math.clamp((near - NEAR) / NEAR_FADE, 0, 1);
                        if (alpha <= 0)
                            continue;
                        int variant = hash >>> (layer * 2) & 3;
                        boolean flip = (hash >>> (layer + 9) & 1) == 0;
                        puff(pose, buffer, (float) (px - camera.x), (float) (y - camera.y), (float) (pz - camera.z), right, up, variant, flip,
                                ARGB.color((int) (alpha * 255), 0xFFFFFF), hall.light[cell]);
                    }
                }
        });
    }

    /** One puff facing the eye, one of the sheet's four, mirrored or not. */
    private static void puff(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Vector3fc right, Vector3fc up, int variant,
                             boolean flip, int color, int light)
    {
        float u0 = (variant & 1) * 0.5F, v0 = (variant >> 1) * 0.5F, u1 = u0 + 0.5F, v1 = v0 + 0.5F;
        if (flip)
        {
            float swap = u0;
            u0 = u1;
            u1 = swap;
        }
        vertex(pose, buffer, x - right.x() - up.x(), y - right.y() - up.y(), z - right.z() - up.z(), u0, v1, color, light);
        vertex(pose, buffer, x + right.x() - up.x(), y + right.y() - up.y(), z + right.z() - up.z(), u1, v1, color, light);
        vertex(pose, buffer, x + right.x() + up.x(), y + right.y() + up.y(), z + right.z() + up.z(), u1, v0, color, light);
        vertex(pose, buffer, x - right.x() + up.x(), y - right.y() + up.y(), z - right.z() + up.z(), u0, v0, color, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    /** Reads the hall's tops and the light over them again every couple of seconds; none where a wall or pillar stands higher than the dais. */
    private static void read(ClientLevel level, Hall hall, int width, int length)
    {
        long now = level.getGameTime();
        if (hall.tops.length == width * length && now - hall.readAt < REREAD && now >= hall.readAt)
            return;
        float[] tops = new float[width * length];
        int[] light = new int[width * length];
        Arrays.fill(tops, Float.NaN);
        var cursor = new BlockPos.MutableBlockPos();
        for (int row = 0; row < length; row++)
            for (int column = 0; column < width; column++)
            {
                for (int y = hall.y0 + HIGHEST; y >= hall.y0 - 1; y--)
                {
                    cursor.set(hall.x0 + column, y, hall.z0 + row);
                    var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
                    if (shape.isEmpty())
                        continue;
                    if (y < hall.y0 + HIGHEST)
                        tops[row * width + column] = (float) (y + shape.max(Direction.Axis.Y));
                    break;
                }
                cursor.set(hall.x0 + column, hall.y0 + HIGHEST, hall.z0 + row);
                light[row * width + column] = LightCoordsUtil.getLightCoords(level, cursor);
            }
        hall.tops = tops;
        hall.light = light;
        hall.readAt = now;
    }

    /** How deep in a bank the eye stands, 0 out of every one to 1 well inside, so the fog closes as it goes in. */
    public static float thickness(Level level, Vec3 eye)
    {
        if (level != hallsOf)
            return 0;
        double now = level.getGameTime();
        float thickest = 0;
        for (var hall : HALLS.values())
        {
            if (hall.shown <= 0 || now - hall.seenAt > KEPT || eye.x < hall.x0 || eye.x >= hall.x1 + 1 || eye.y < hall.y0 || eye.z < hall.z0
                    || eye.z >= hall.z1 + 1)
                continue;
            double inside = ThuriferIncense.inside(eye.x, eye.z, hall.x0, hall.z0, hall.x1, hall.reach, hall.seed) + LEAD;
            double under = hall.y0 + ThuriferIncense.TOP - eye.y;
            float thick = (float) (Math.clamp(inside / FOG_CLOSES, 0, 1) * Math.clamp(under / FOG_TOP, 0, 1)) * hall.shown;
            thickest = Math.max(thickest, thick);
        }
        return thickest;
    }

    /** Closes the fog round an eye inside the bank. */
    public static void fog(FogData fog, Camera camera, ClientLevel level)
    {
        float thick = thickness(level, camera.position());
        if (thick <= 0)
            return;
        fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp(thick, fog.environmentalStart, FOG_START));
        fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(thick, fog.environmentalEnd, FOG_END));
    }

    /** Turns the fog to the smoke's grey round an eye inside the bank. */
    public static Vector3fc tint(Vector3fc color, Camera camera, ClientLevel level)
    {
        float thick = thickness(level, camera.position());
        if (thick <= 0)
            return color;
        var grey = new Vector3f(ARGB.red(FOG_TINT) / 255F, ARGB.green(FOG_TINT) / 255F, ARGB.blue(FOG_TINT) / 255F);
        return ARGB.srgbLerp(thick, color, grey);
    }

    private static float approach(float from, float to, float by)
    {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }
}
