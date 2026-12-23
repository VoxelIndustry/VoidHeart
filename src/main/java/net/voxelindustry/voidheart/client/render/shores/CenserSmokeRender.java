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
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.armor.ArmorSight;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.mark.CenserSmokes;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The smoke lying in the Thurifer's censer courts ({@link CenserSmokes}), drawn as the Thurifer's incense is: a crowd of soft puffs facing the eye, one
 * over each column of the court's floor in layers up to its rim, tinted warmer than the incense and the sea-fret, swaying slowly. Inside it the fog
 * closes to a few blocks and turns the smoke's warm grey, and {@link #veil} hides the thrones' light from an eye in it.
 * <p>
 * Entity translucent, lit by the court's own light but never darker than {@link #LEAST_LIGHT}, faced up so every puff takes the same light. Each frame
 * lays a quad per puff, under two hundred and fifty for the widest, deepest court; its floor's tops and light are read every couple of seconds and kept.
 */
public final class CenserSmokeRender
{
    /** How far off a court's smoke is drawn. */
    private static final double SEEN_FROM   = 64;
    /** How wide each puff is, half its side, how far each strays from its column's middle, and how far apart its layers stack. */
    private static final float  HALF        = 0.85F;
    private static final double STRAY       = 0.25;
    private static final float  LOWEST      = 0.7F;
    private static final float  STACK       = 0.9F;
    /** How far over a top a puff must stand to be laid, and how far its top edge may stand over the smoke's. */
    private static final float  CLEAR_TOP   = 0.35F;
    private static final float  OVER_TOP    = 0.1F;
    /** How thick each puff is drawn, its warm tint and the least block light it takes, since the Shores have no sky light. */
    private static final float  ALPHA       = 0.8F;
    private static final int    TINT        = 0xEADBC6;
    private static final int    LEAST_LIGHT = 9;
    /** How much of the smoke's puffs a Firmament helmet's sights see through at their clearest, as they lift its fog. */
    private static final float  SIGHTS_THIN = 0.7F;
    /** How close to the eye a puff fades away, so it never covers the view, and over how far. */
    private static final double NEAR        = 0.8;
    private static final double NEAR_FADE   = 1.2;
    /** How far and how fast each puff sways. */
    private static final double SWAY        = 0.2;
    private static final double SWAY_SPEED  = 0.02;
    /** How often a court's tops and light are read again. */
    private static final int    REREAD      = 40;

    /** Inside the smoke: where the fog starts and ends, how far under the smoke's top and inside its edge it closes all the way, and its warm grey. */
    private static final float  FOG_START   = 0.5F;
    private static final float  FOG_END     = 4;
    private static final double FOG_TOP     = 0.6;
    private static final double FOG_EDGE    = 0.6;
    private static final int    FOG_TINT    = 0xB3A48F;

    private static final Identifier PUFF = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/incense_puff.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucent(PUFF);

    /** A court's floor as last read: the height of each column's top, or NaN where nothing stands open, and the light over it. */
    private record Floor(float[] tops, int[] light, long readAt)
    {
    }

    private static final Map<BlockPos, Floor> FLOORS = new HashMap<>();

    private CenserSmokeRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(CenserSmokeRender::collectSubmits);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY)
            return;
        var levelState = context.levelState();
        Vec3 camera = levelState.cameraRenderState.pos;
        var smokes = CenserSmokes.seen(level);
        FLOORS.keySet().removeIf(urn -> smokes.stream().noneMatch(smoke -> smoke.urn().equals(urn)));
        for (var smoke : smokes)
            if (smoke.box().getCenter().distanceToSqr(camera) <= SEEN_FROM * SEEN_FROM)
                draw(context, level, smoke, levelState.worldPartialTicks, camera);
    }

    private static void draw(LevelRenderContext context, ClientLevel level, CenserSmokes.Smoke smoke, float partialTicks, Vec3 camera)
    {
        var floor = read(level, smoke);
        int side = smoke.half() * 2 + 1;
        int x0 = smoke.urn().getX() - smoke.half(), z0 = smoke.urn().getZ() - smoke.half();
        double top = smoke.top();
        var orientation = context.levelState().cameraRenderState.orientation;
        var right = orientation.transform(new Vector3f(HALF, 0, 0));
        var up = orientation.transform(new Vector3f(0, HALF, 0));
        double sway = GameClock.exact(level.getGameTime(), partialTicks) * SWAY_SPEED;
        float sights = 1 - ArmorSight.clearSight(partialTicks) * SIGHTS_THIN;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (int row = 0; row < side; row++)
                for (int column = 0; column < side; column++)
                {
                    int cell = row * side + column;
                    float ground = floor.tops()[cell];
                    if (Float.isNaN(ground))
                        continue;
                    int x = x0 + column, z = z0 + row;
                    int hash = Mth.murmurHash3Mixer(x * 31 + z * 7919 + smoke.floor());
                    double px = x + 0.5 + STRAY * ((hash & 0xFF) / 127.5 - 1) + SWAY * Math.sin(sway + (hash >>> 8 & 0xFF) * 0.1);
                    double pz = z + 0.5 + STRAY * ((hash >>> 16 & 0xFF) / 127.5 - 1) + SWAY * Math.cos(sway * 0.8 + (hash >>> 24 & 0xFF) * 0.1);
                    for (int layer = 0; ; layer++)
                    {
                        double y = smoke.floor() + LOWEST + layer * STACK;
                        if (y + HALF > top + OVER_TOP)
                            break;
                        if (y < ground + CLEAR_TOP)
                            continue;
                        double near = Math.sqrt((px - camera.x) * (px - camera.x) + (y - camera.y) * (y - camera.y) + (pz - camera.z) * (pz - camera.z));
                        float alpha = ALPHA * sights * (float) Math.clamp((near - NEAR) / NEAR_FADE, 0, 1);
                        if (alpha <= 0)
                            continue;
                        int variant = hash >>> (layer * 2) & 3;
                        boolean flip = (hash >>> (layer + 9) & 1) == 0;
                        puff(pose, buffer, (float) (px - camera.x), (float) (y - camera.y), (float) (pz - camera.z), right, up, variant, flip,
                                ARGB.color((int) (alpha * 255), TINT), floor.light()[cell]);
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

    /**
     * Reads the tops of a court's floor and the light over them again every couple of seconds: each column's top is that of the stack standing on its
     * floor, the urn's step and urn, a stair or a post, and none where it stands as high as the smoke.
     */
    private static Floor read(ClientLevel level, CenserSmokes.Smoke smoke)
    {
        long now = level.getGameTime();
        var kept = FLOORS.get(smoke.urn());
        if (kept != null && now - kept.readAt() < REREAD && now >= kept.readAt())
            return kept;
        int side = smoke.half() * 2 + 1;
        float[] tops = new float[side * side];
        int[] light = new int[side * side];
        var cursor = new BlockPos.MutableBlockPos();
        for (int row = 0; row < side; row++)
            for (int column = 0; column < side; column++)
            {
                int x = smoke.urn().getX() - smoke.half() + column, z = smoke.urn().getZ() - smoke.half() + row;
                float top = Float.NaN;
                for (int y = smoke.floor() - 1; y < smoke.top(); y++)
                {
                    cursor.set(x, y, z);
                    var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
                    if (shape.isEmpty())
                        break;
                    top = (float) (y + shape.max(Direction.Axis.Y));
                }
                tops[row * side + column] = top >= smoke.top() ? Float.NaN : top;
                cursor.set(x, Float.isNaN(top) ? smoke.floor() : (int) Math.ceil(top), z);
                int lit = LightCoordsUtil.getLightCoords(level, cursor);
                light[row * side + column] = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(lit), LEAST_LIGHT), LightCoordsUtil.sky(lit));
            }
        var floor = new Floor(tops, light, now);
        FLOORS.put(smoke.urn(), floor);
        return floor;
    }

    /** How deep in a court's smoke an eye stands, 0 out of every one to 1 inside it under its top and in from its edge. */
    public static float thickness(Level level, Vec3 eye)
    {
        if (level.dimension() != VoidShores.WORLD_KEY)
            return 0;
        float thickest = 0;
        for (var smoke : CenserSmokes.seen(level))
        {
            if (!smoke.holds(eye.x, eye.y, eye.z))
                continue;
            double edge = smoke.half() + 1 - Math.max(Math.abs(eye.x - smoke.urn().getX() - 0.5), Math.abs(eye.z - smoke.urn().getZ() - 0.5)) + 0.5;
            double under = smoke.top() - eye.y;
            thickest = Math.max(thickest, (float) (Math.clamp(under / FOG_TOP, 0, 1) * Math.clamp(edge / FOG_EDGE, 0, 1)));
        }
        return thickest;
    }

    /** How far a court's smoke hides an eye from the thrones' light, 0 not at all to 1 inside it. */
    public static float veil(Level level, Vec3 eye)
    {
        return thickness(level, eye);
    }

    /** Closes the fog round an eye inside a court's smoke. */
    public static void fog(FogData fog, Camera camera, ClientLevel level)
    {
        float thick = thickness(level, camera.position());
        if (thick <= 0)
            return;
        fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp(thick, fog.environmentalStart, FOG_START));
        fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(thick, fog.environmentalEnd, FOG_END));
    }

    /** Turns the fog to the smoke's warm grey round an eye inside it. */
    public static Vector3fc tint(Vector3fc color, Camera camera, ClientLevel level)
    {
        float thick = thickness(level, camera.position());
        if (thick <= 0)
            return color;
        var grey = new Vector3f(ARGB.red(FOG_TINT) / 255F, ARGB.green(FOG_TINT) / 255F, ARGB.blue(FOG_TINT) / 255F);
        return ARGB.srgbLerp(thick, color, grey);
    }
}
