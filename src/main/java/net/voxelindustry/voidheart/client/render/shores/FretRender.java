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
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.armor.ArmorSight;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.shores.ShoresFret;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The sea-fret, a bank of pale fog rolling in off the sea of nothing as {@link ShoresFret} lays it. Seen from outside, it is a crowd of soft puffs facing
 * the eye on a grid fixed to the world, three blocks apart near the eye, wider, larger and darker further out, so the far bank closes into one mass; past
 * {@link #MID_REACH} only its top is drawn. Inside it the fog closes to a few blocks and turns the bank's grey, and {@link #veil} tells the thrones' light how
 * far it is hidden.
 * <p>
 * Entity translucent, lit by the world's light where each puff stands, faced up so every puff takes the same light. Each frame lays a quad per puff,
 * about three thousand with the bank spread round the eye; the ground is read from the heightmap per column.
 */
public final class FretRender
{
    /**
     * Each ring of the grid: how far out it reaches, how far apart its puffs stand, how wide each quad is (a puff fills about half of it), its colour and
     * its strength.
     */
    private static final double NEAR_REACH   = 36;
    private static final int    NEAR_SPACING = 3;
    private static final float  NEAR_HALF    = 2.4F;
    private static final int    NEAR_COLOR   = 0xBCC0C2;
    private static final float  NEAR_ALPHA   = 0.8F;
    private static final double MID_REACH    = 72;
    private static final int    MID_SPACING  = 6;
    private static final float  MID_HALF     = 5.5F;
    private static final int    MID_COLOR    = 0xB2B6B8;
    private static final float  MID_ALPHA    = 0.85F;
    private static final double FAR_REACH    = 160;
    private static final int    FAR_SPACING  = 12;
    private static final float  FAR_HALF     = 12F;
    private static final int    FAR_COLOR    = 0xA6AAAD;
    private static final float  FAR_ALPHA    = 0.9F;
    /** How high over the ground the lowest puff of a column stands, and how far apart the near and mid rings stack theirs; the far ring's one puff stands halfway up the bank. */
    private static final float  LOWEST       = 1.3F;
    private static final float  NEAR_STACK   = 2.2F;
    private static final float  MID_STACK    = 4F;
    /** The least block light a puff takes, since the Shores have no sky light and a fog lit only by the dark reads as smoke. */
    private static final int    LEAST_LIGHT  = 11;
    /** How much of the bank's puffs a Firmament helmet's sights see through at their clearest, as they lift its fog. */
    private static final float  SIGHTS_THIN  = 0.7F;
    /** How far each puff strays from its place in the grid, a share of the spacing. */
    private static final double STRAY        = 0.35;
    /** How close to the eye a puff fades away, so it never covers the view, and over how far. */
    private static final double NEAR         = 2;
    private static final double NEAR_FADE    = 3;
    /** How far and how fast each puff sways. */
    private static final double SWAY         = 0.5;
    private static final double SWAY_SPEED   = 0.015;

    /** Inside the bank: where the fog starts and ends, how thick it must lie for the fog to close all the way, and its grey. */
    private static final float FOG_START = 3;
    private static final float FOG_END   = 12;
    private static final float FOG_FULL  = 0.6F;
    private static final int   FOG_TINT  = 0xA9ACAD;

    private static final Identifier PUFF = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/incense_puff.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucent(PUFF);

    // The bank as read for the frame being drawn, so the fog, the light and the puffs ask it once
    private static ShoresFret.Field field;
    private static double           fieldAt = Double.NaN;

    private FretRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(FretRender::collectSubmits);
    }

    private static ShoresFret.Field field(Level level, double time)
    {
        if (field == null || fieldAt != time)
        {
            field = ShoresClient.times().fret(time);
            fieldAt = time;
        }
        return field;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY)
            return;
        var levelState = context.levelState();
        double now = GameClock.exact(level.getGameTime(), levelState.worldPartialTicks);
        var bank = field(level, now);
        if (!bank.any())
            return;
        Vec3 camera = levelState.cameraRenderState.pos;
        var orientation = levelState.cameraRenderState.orientation;
        double sway = now * SWAY_SPEED;
        float sights = 1 - ArmorSight.clearSight(levelState.worldPartialTicks) * SIGHTS_THIN;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            var ring = new Ring(level, bank, camera, orientation, sway, sights, pose, buffer);
            ring.lay(0, NEAR_REACH, NEAR_SPACING, NEAR_HALF, NEAR_COLOR, NEAR_ALPHA, NEAR_STACK, false);
            ring.lay(NEAR_REACH, MID_REACH, MID_SPACING, MID_HALF, MID_COLOR, MID_ALPHA, MID_STACK, false);
            ring.lay(MID_REACH, FAR_REACH, FAR_SPACING, FAR_HALF, FAR_COLOR, FAR_ALPHA, 0, true);
        });
    }

    /** Lays the puffs of one ring of the grid round the eye. */
    private record Ring(ClientLevel level, ShoresFret.Field bank, Vec3 camera, org.joml.Quaternionfc orientation, double sway, float sights,
                        PoseStack.Pose pose, VertexConsumer buffer)
    {
        void lay(double from, double to, int spacing, float half, int rgb, float strength, float stack, boolean topOnly)
        {
            var right = orientation.transform(new Vector3f(half, 0, 0));
            var up = orientation.transform(new Vector3f(0, half, 0));
            int x0 = Mth.floor((camera.x - to) / spacing), x1 = Mth.floor((camera.x + to) / spacing);
            int z0 = Mth.floor((camera.z - to) / spacing), z1 = Mth.floor((camera.z + to) / spacing);
            var cursor = new BlockPos.MutableBlockPos();
            for (int cz = z0; cz <= z1; cz++)
                for (int cx = x0; cx <= x1; cx++)
                {
                    double centreX = (cx + 0.5) * spacing, centreZ = (cz + 0.5) * spacing;
                    double flat = Math.hypot(centreX - camera.x, centreZ - camera.z);
                    if (flat < from || flat >= to)
                        continue;
                    int hash = Mth.murmurHash3Mixer(cx * 73856093 ^ cz * 19349663 ^ spacing);
                    double px = centreX + spacing * STRAY * ((hash & 0xFF) / 127.5 - 1) + SWAY * Math.sin(sway + (hash >>> 8 & 0xFF) * 0.1);
                    double pz = centreZ + spacing * STRAY * ((hash >>> 16 & 0xFF) / 127.5 - 1) + SWAY * Math.cos(sway * 0.8 + (hash >>> 24 & 0xFF) * 0.1);
                    float column = bank.column(px, pz);
                    if (column <= 0)
                        continue;
                    int bx = Mth.floor(px), bz = Mth.floor(pz);
                    if (!level.hasChunk(SectionPos.blockToSectionCoord(bx), SectionPos.blockToSectionCoord(bz)))
                        continue;
                    // Over the sea of nothing the bank lies on the strand's level
                    int ground = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz), VoidShores.STRAND_Y);
                    double top = bank.top(px, pz);
                    if (Double.isNaN(top) || top <= ground + LOWEST)
                        continue;
                    cursor.set(bx, Math.min(Mth.floor(top), level.getMaxY()), bz);
                    int light = LightCoordsUtil.getLightCoords(level, cursor);
                    light = LightCoordsUtil.pack(Math.max(LEAST_LIGHT, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light));
                    int layers = topOnly ? 1 : Math.max(1, (int) ((top - ground - LOWEST) / stack) + 1);
                    for (int layer = 0; layer < layers; layer++)
                    {
                        double y = topOnly ? (ground + top) / 2 : ground + LOWEST + layer * stack;
                        if (y >= top)
                            break;
                        float thick = bank.at(px, y, pz);
                        double near = Math.sqrt((px - camera.x) * (px - camera.x) + (y - camera.y) * (y - camera.y) + (pz - camera.z) * (pz - camera.z));
                        float alpha = thick * strength * sights * (float) Math.clamp((near - NEAR) / NEAR_FADE, 0, 1);
                        if (alpha <= 0.02F)
                            continue;
                        int variant = hash >>> (layer * 2) & 3;
                        boolean flip = (hash >>> (layer + 9) & 1) == 0;
                        puff(pose, buffer, (float) (px - camera.x), (float) (y - camera.y), (float) (pz - camera.z), right, up, variant, flip,
                                ARGB.color((int) (alpha * 255), rgb), light);
                    }
                }
        }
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

    /** How thick the bank lies round an eye, 0 out of it to 1 well inside. */
    public static float thickness(Level level, Vec3 eye)
    {
        if (level.dimension() != VoidShores.WORLD_KEY)
            return 0;
        return field(level, level.getGameTime()).at(eye.x, eye.y, eye.z);
    }

    /** How far the bank hides an eye from the thrones' light, 0 not at all to 1 where it lies thick enough to hide them. */
    public static float veil(Level level, Vec3 eye)
    {
        return Math.clamp(thickness(level, eye) / ShoresFret.HIDES, 0, 1);
    }

    /** Closes the fog round an eye inside the bank. */
    public static void fog(FogData fog, Camera camera, ClientLevel level)
    {
        float thick = Math.clamp(thickness(level, camera.position()) / FOG_FULL, 0, 1);
        if (thick <= 0)
            return;
        fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp(thick, fog.environmentalStart, FOG_START));
        fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(thick, fog.environmentalEnd, FOG_END));
    }

    /** Turns the fog to the bank's grey round an eye inside it. */
    public static Vector3fc tint(Vector3fc color, Camera camera, ClientLevel level)
    {
        float thick = Math.clamp(thickness(level, camera.position()) / FOG_FULL, 0, 1);
        if (thick <= 0)
            return color;
        var grey = new Vector3f(ARGB.red(FOG_TINT) / 255F, ARGB.green(FOG_TINT) / 255F, ARGB.blue(FOG_TINT) / 255F);
        return ARGB.srgbLerp(thick, color, grey);
    }
}
