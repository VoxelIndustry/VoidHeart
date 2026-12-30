package net.voxelindustry.voidheart.client.render.energy.grid;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.RadiantStrand;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * How far a pylon's field, a ley block or a seep reaches, as it is shown: a faint sphere with currents drifting over it, see {@code field_shell.fsh}, and where it
 * meets the ground a {@link RadiantStrand}. Where those shown together overlap, what of one lies inside another is dimmed, so a row of pylons reads as the
 * one stretch of land it covers.
 * <p>
 * The shell is blended and drawn first, the strand's dark sheath over it, then its additive layers. A large field is about 1200 quads of shell and 700 of
 * strand a frame; only its ring on the ground is kept between frames.
 */
public final class FieldShellRender
{
    /** @param shell the sphere's colour, @param core the strand's, @param halo the light round it, @param sheath the dark blended under it */
    public record Palette(int shell, int core, int halo, int sheath)
    {
        private static final float CORE_WHITE  = 0.45F;
        private static final float SHEATH_DARK = 0.78F;

        /** One worked out from a single colour, as a research scene names. */
        public static Palette of(int rgb)
        {
            int opaque = 0xFF000000 | rgb;
            return new Palette(rgb & 0xFFFFFF, ARGB.srgbLerp(CORE_WHITE, opaque, 0xFFFFFFFF) & 0xFFFFFF, rgb & 0xFFFFFF,
                    ARGB.srgbLerp(SHEATH_DARK, opaque, 0xFF000000) & 0xFFFFFF);
        }
    }

    public static final Palette AZURIUM = new Palette(0x3D8FE8, 0x8FD2FF, 0x2F7BFF, 0x0A1F52);
    /** A Deep field come out of a portal. */
    public static final Palette DEEP    = new Palette(0x8A5CE8, 0xBFA0FF, 0x6A3CFF, 0x24104F);
    /** What ley blocks reach. */
    public static final Palette LEY     = new Palette(0x36C5B0, 0x9CF0DC, 0x1FB59C, 0x07332D);

    /** What a void fissure's seep reaches. */
    public static final Palette SEEP    = new Palette(0x8A48E0, 0xCBA2FF, 0x7A3FD0, 0x1F0C3A);

    /**
     * @param grown  how far it has spread to its radius, from 0 to 1, its currents spreading with it
     * @param around how long the ring is once spread, in blocks
     * @param ring   where it meets the ground, from {@link #buildRing}, drawn moved by {@code shift}, as a walking pylon's follows its wearer between rebuilds
     * @param whole  how much of it shows whole where other fields overlap it, from 0 to 1, as the one looked at does
     * @param shell  whether its sphere is drawn, or the strand on the ground alone
     * @param seed   what scatters its motes, which must stay the same for one that moves or they leap with it
     */
    public record Shown(Vec3 center, float radius, float grown, float around, List<@Nullable Vec3> ring, Vec3 shift, float fade, float whole, Palette palette,
                        boolean shell, long seed)
    {
        /** One that stays where it is, its motes scattered by its place. */
        public Shown(Vec3 center, float radius, float grown, float around, List<@Nullable Vec3> ring, Vec3 shift, float fade, float whole, Palette palette,
                     boolean shell)
        {
            this(center, radius, grown, around, ring, shift, fade, whole, palette, shell,
                    (long) radius * 31L + Mth.floor(center.x) * 73856093L ^ Mth.floor(center.z) * 19349663L);
        }

        public Shown(Vec3 center, float radius, List<@Nullable Vec3> ring, Vec3 shift, float fade, float whole, Palette palette, boolean shell)
        {
            this(center, radius, 1, Mth.TWO_PI * radius, ring, shift, fade, whole, palette, shell);
        }

        float reached()
        {
            return radius * grown;
        }
    }

    /** Render types of one order are drawn in any order, so what is blended goes under what is added by a lower one: the shell under the strand's sheath. */
    private static final int SHELL_ORDER = RadiantStrand.SHEATH_ORDER - 1;

    /** What is left of a field's light deep inside another shown with it, and over how many blocks past the other's edge it dims. */
    private static final float INSIDE_SHARE = 0.12F;
    private static final float INSIDE_BLEND = 1.2F;

    // The shell
    private static final int   SEGMENTS_LEAST      = 16;
    private static final int   SEGMENTS_PER_BLOCK  = 2;
    /** Ticks its currents take to drift once round a sphere one block in radius: larger ones take longer, so all drift as fast. */
    private static final float DRIFT_TICKS         = 180;
    private static final int   DRIFT_PARTS         = 32768;
    /** What a radius is handed to the shader in, {@code field_shell.vsh}'s {@code RADIUS_PARTS}. */
    private static final int   RADIUS_PARTS        = 16;

    // Where it meets the ground
    public static final float RING_STEP = 0.5F;
    public static final float RING_LIFT = 0.12F;

    private FieldShellRender()
    {
    }

    /**
     * Draws fields shown together, those of one palette dimming each other where they overlap.
     */
    public static void submit(LevelRenderContext context, List<Shown> fields, Vec3 camera, float time)
    {
        submit(context.poseStack(), context.submitNodeCollector(), fields, camera, null, RadiantStrand.WORLD,
                context.levelState().cameraRenderState.cullFrustum, time);
    }

    /**
     * Draws fields in a research scene's picture, which has no perspective, each shell as the dome over its ring.
     *
     * @param toViewer the way to the stage's camera, in scene blocks
     */
    public static void submitStaged(PoseStack poseStack, SubmitNodeCollector collector, List<Shown> fields, Vector3f toViewer, RadiantStrand.Scale scale,
                                    float time)
    {
        submit(poseStack, collector, fields, Vec3.ZERO, toViewer, scale, null, time);
    }

    private static void submit(PoseStack poseStack, SubmitNodeCollector collector, List<Shown> fields, Vec3 camera, @Nullable Vector3f toViewer,
                               RadiantStrand.Scale scale, @Nullable Frustum frustum, float time)
    {
        if (fields.isEmpty())
            return;
        var strand = new RadiantStrand(toViewer, scale);
        var shells = new ArrayList<Shown>();
        var overlaps = new ArrayList<List<Shown>>();
        for (var field : fields)
        {
            var overlapping = overlapping(field, fields);
            strand(strand, field, overlapping, camera, time);
            if (field.shell() && (frustum == null || frustum.isVisible(AABB.ofSize(field.center(), field.reached() * 2, field.reached() * 2, field.reached() * 2))))
            {
                shells.add(field);
                overlaps.add(overlapping);
            }
        }

        if (!shells.isEmpty())
            collector.order(SHELL_ORDER).submitCustomGeometry(poseStack, toViewer == null ? VoidHeartRenderTypes.FIELD_SHELL : VoidHeartRenderTypes.FIELD_SHELL_STAGED,
                    (pose, buffer) ->
                    {
                        for (int i = 0; i < shells.size(); i++)
                            shell(pose, buffer, shells.get(i), overlaps.get(i), camera, toViewer, time);
                    });
        strand.submit(poseStack, collector);
    }

    private static List<Shown> overlapping(Shown field, List<Shown> fields)
    {
        var found = new ArrayList<Shown>();
        for (var other : fields)
        {
            double reach = field.reached() + other.reached();
            if (other != field && other.shell() && field.shell() && other.palette().equals(field.palette())
                    && other.center().distanceToSqr(field.center()) < reach * reach)
                found.add(other);
        }
        return found;
    }

    /**
     * How much of a field's light shows at a point: less inside another field, by as much as that one shows itself.
     */
    private static float shownAt(Shown field, List<Shown> overlapping, double x, double y, double z)
    {
        float shown = 1;
        for (var other : overlapping)
        {
            double inside = other.reached() - Math.sqrt(other.center().distanceToSqr(x, y, z));
            if (inside > 0)
                shown = Math.min(shown, 1 - (1 - INSIDE_SHARE) * other.fade() * (float) Math.min(1, inside / INSIDE_BLEND));
        }
        return Mth.lerp(field.whole(), shown, 1);
    }

    private static void shell(PoseStack.Pose pose, VertexConsumer buffer, Shown field, List<Shown> overlapping, Vec3 camera, @Nullable Vector3f toViewer,
                              float time)
    {
        int segments = SEGMENTS_LEAST + SEGMENTS_PER_BLOCK * Math.round(field.radius());
        // An even count, so that a dome ends on its equator
        int rings = segments / 4 * 2;
        int lowest = toViewer == null ? 0 : rings / 2;
        var center = field.center();
        float turn = time / (DRIFT_TICKS * field.radius());
        int data = Math.round(field.radius() * RADIUS_PARTS) | (int) ((turn - Mth.floor(turn)) * DRIFT_PARTS) % DRIFT_PARTS << 16;

        var points = new Vector3f[rings + 1][segments + 1];
        var colors = new int[rings + 1][segments + 1];
        for (int ring = lowest; ring <= rings; ring++)
        {
            double latitude = latitude(ring, rings);
            double y = center.y + Math.sin(latitude) * field.reached();
            double across = Math.cos(latitude) * field.reached();
            for (int segment = 0; segment <= segments; segment++)
            {
                double longitude = longitude(segment, segments);
                double x = center.x + Math.cos(longitude) * across, z = center.z + Math.sin(longitude) * across;
                points[ring][segment] = GlowDraw.relative(x, y, z, camera);
                colors[ring][segment] = GlowDraw.color(field.palette().shell(), field.fade() * shownAt(field, overlapping, x, y, z));
            }
        }
        for (int ring = lowest; ring < rings; ring++)
        {
            for (int segment = 0; segment < segments; segment++)
            {
                corner(pose, buffer, points, colors, ring, segment, rings, segments, data, toViewer);
                corner(pose, buffer, points, colors, ring, segment + 1, rings, segments, data, toViewer);
                corner(pose, buffer, points, colors, ring + 1, segment + 1, rings, segments, data, toViewer);
                corner(pose, buffer, points, colors, ring + 1, segment, rings, segments, data, toViewer);
            }
        }
    }

    private static double latitude(int ring, int rings)
    {
        return Math.PI * ((double) ring / rings - 0.5);
    }

    private static double longitude(int segment, int segments)
    {
        return Math.PI * 2 * segment / segments;
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[][] points, int[][] colors, int ring, int segment, int rings, int segments,
                               int data, @Nullable Vector3f toViewer)
    {
        var point = points[ring][segment];
        var corner = buffer.addVertex(pose, point.x, point.y, point.z)
                .setColor(colors[ring][segment])
                .setUv((float) longitude(segment, segments), (float) latitude(ring, rings))
                .setOverlay(data)
                .setLight(LightCoordsUtil.FULL_BRIGHT);
        // On a stage the normal tells the shader where the viewer is, in the scene's own blocks, so it goes unturned by the pose
        if (toViewer == null)
            corner.setNormal(pose, 0, 1, 0);
        else
            corner.setNormal(toViewer.x, toViewer.y, toViewer.z);
    }

    private static void strand(RadiantStrand strand, Shown field, List<Shown> overlapping, Vec3 camera, float time)
    {
        var ring = field.ring();
        int count = ring.size();
        if (count < 3 || field.fade() <= 0)
            return;
        var eye = camera.subtract(field.shift());
        var points = new Vector3f[count];
        var bright = new float[count];
        for (int i = 0; i < count; i++)
        {
            var at = ring.get(i);
            if (at == null)
                continue;
            points[i] = GlowDraw.relative(at.x, at.y, at.z, eye);
            bright[i] = field.fade() * shownAt(field, overlapping, at.x + field.shift().x, at.y + field.shift().y, at.z + field.shift().z);
        }
        strand.closed(points, bright, field.palette(), field.around(), field.seed(), time);
    }

    /**
     * Where the sphere of the field meets the ground, one point every half block around it; null where no ground is near.
     */
    public static List<@Nullable Vec3> buildRing(Level level, Vec3 center, float radius)
    {
        return buildRing(level, center, radius, state -> false);
    }

    /** @param passed what stands on the ground rather than being it, which the ring runs through */
    public static List<@Nullable Vec3> buildRing(Level level, Vec3 center, float radius, Predicate<BlockState> passed)
    {
        double cx = center.x;
        double cy = center.y;
        double cz = center.z;
        int steps = Math.max(16, (int) Math.ceil(Math.PI * 2 * radius / RING_STEP));
        var ring = new ArrayList<@Nullable Vec3>(steps);
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < steps; i++)
        {
            double angle = Math.PI * 2 * i / steps;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double reach = radius;
            double ground = Double.NaN;
            for (int pass = 0; pass < 3; pass++)
            {
                ground = groundAt(level, cursor, cx + cos * reach, cz + sin * reach, cy, radius, passed);
                if (Double.isNaN(ground))
                    break;
                double dy = ground - cy;
                reach = Math.sqrt(Math.max(0, (double) radius * radius - dy * dy));
            }
            ring.add(Double.isNaN(ground) ? null : new Vec3(cx + cos * reach, ground + RING_LIFT, cz + sin * reach));
        }
        return ring;
    }

    /**
     * The top of the ground under a column: down from the bundle's height when there is air, up out of a hill when there isn't.
     */
    private static double groundAt(Level level, BlockPos.MutableBlockPos cursor, double x, double z, double cy, float radius, Predicate<BlockState> passed)
    {
        int startY = (int) Math.floor(cy);
        cursor.set(x, startY, z);
        if (!level.isLoaded(cursor))
            return Double.NaN;
        if (solid(level, cursor, passed))
        {
            for (int up = 1; up <= radius; up++)
            {
                cursor.setY(startY + up);
                if (!solid(level, cursor, passed))
                {
                    cursor.setY(startY + up - 1);
                    return top(level, cursor);
                }
            }
            return Double.NaN;
        }
        for (int down = 1; down <= radius; down++)
        {
            cursor.setY(startY - down);
            if (solid(level, cursor, passed))
                return top(level, cursor);
        }
        return Double.NaN;
    }

    private static double top(Level level, BlockPos pos)
    {
        return pos.getY() + level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y);
    }

    private static boolean solid(Level level, BlockPos pos, Predicate<BlockState> passed)
    {
        var state = level.getBlockState(pos);
        return !passed.test(state) && !state.getCollisionShape(level, pos).isEmpty();
    }
}
