package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThuriferPattern;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A ring of false light running out along the Thurifer's hall: a low wall of pale gold light rays standing at its radius, over a band of glow on the floor
 * as wide as it burns, both rising and falling with the floor under them and left out where a wall or pillar stands. Each is a dark gold tint laid over
 * the stone first, then the light added over it, so it stays gold on pale stone. It fades in as it leaves where it rose and out as it reaches its end, the
 * walls for the Thurifer's, the fall's reach for a carrier's of its censer.
 * The floor under it is read once a frame, while extracting, a point every {@link #SEGMENT} blocks of its round. Per frame: up to {@link #MOST_SEGMENTS}
 * segments of two to four quads for each ring in view, a hymn sending up to five.
 */
public class HymnRingRender extends EntityRenderer<HymnRing, HymnRingRender.State>
{
    private static final Identifier TEXTURE    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/hymn_ring.png");
    private static final RenderType LIGHT_TYPE = VoidHeartRenderTypes.radiant(TEXTURE);
    private static final RenderType TINT_TYPE  = VoidHeartRenderTypes.tint(TEXTURE);
    private static final int        FULL       = LightCoordsUtil.FULL_BRIGHT;

    /** How long each segment of its round is, in blocks, and the most it is cut into. */
    private static final float SEGMENT       = 0.6F;
    private static final int   MOST_SEGMENTS = 320;
    private static final int   FEWEST        = 12;
    /** How high its wall of rays stands, and how far over the floor its band lies so it never fights the floor. */
    private static final float WALL_HIGH     = 0.85F;
    private static final float OVER_FLOOR    = 0.02F;
    /** The texture: its rays' sheet takes its top rows, the band's its bottom ones; how many blocks of its round a sheet's width spans and how fast it scrolls. */
    private static final float RAYS_V0       = 0;
    private static final float RAYS_V1       = 0.75F;
    private static final float BAND_V0       = 0.75F;
    private static final float BAND_V1       = 1;
    private static final float SHEET_BLOCKS  = 2;
    private static final float SCROLL        = 0.02F;
    /** The tint laid under the light, and how bright the light is over it. */
    private static final int   TINT          = ARGB.color(110, 0x6A4410);
    private static final int   LIGHT         = ARGB.color(230, 0xFFF1C8);
    /** Over how many blocks it fades in leaving where it rose and out reaching its end, at the most, and at most what share of a small ring's reach. */
    private static final float FADE_IN       = 1.2F;
    private static final float FADE_OUT      = 2.5F;
    private static final float FADE_SHARE    = 0.3F;
    /** How far apart in height two points of its round may lie before it steps between them rather than slanting. */
    private static final float STEP          = 0.1F;

    public static class State extends EntityRenderState
    {
        float   age;
        float   radius;
        float   fade;
        int     count;
        /** Each point of its round, from the ring's foot: x, the floor's height there, z, and whether the floor there is open. */
        float[] xs = new float[MOST_SEGMENTS + 1];
        float[] ys = new float[MOST_SEGMENTS + 1];
        float[] zs = new float[MOST_SEGMENTS + 1];
        boolean[] open = new boolean[MOST_SEGMENTS + 1];
    }

    public HymnRingRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(HymnRing ring, State state, float partialTicks)
    {
        super.extractRenderState(ring, state, partialTicks);
        state.age = ring.tickCount + partialTicks;
        float radius = (float) ring.radius(partialTicks);
        double reach = ring.reach();
        state.radius = radius;
        float fadeIn = Math.min(FADE_IN, (float) reach * FADE_SHARE), fadeOut = Math.min(FADE_OUT, (float) reach * FADE_SHARE);
        state.fade = Mth.clamp(radius / fadeIn, 0, 1) * Mth.clamp((float) (reach - radius) / fadeOut, 0, 1);
        int count = Mth.clamp(Mth.ceil(Mth.TWO_PI * radius / SEGMENT), FEWEST, MOST_SEGMENTS);
        state.count = count;
        var low = ring.low();
        var high = ring.high();
        var level = ring.level();
        var cursor = new BlockPos.MutableBlockPos();
        double x0 = ring.getX(), y0 = ring.getY(), z0 = ring.getZ();
        for (int i = 0; i <= count; i++)
        {
            float angle = Mth.TWO_PI * i / count;
            double x = x0 + Mth.cos(angle) * radius, z = z0 + Mth.sin(angle) * radius;
            state.xs[i] = (float) (x - x0);
            state.zs[i] = (float) (z - z0);
            boolean inside = x >= low.getX() && x <= high.getX() + 1 && z >= low.getZ() && z <= high.getZ() + 1;
            double top = inside ? floorTop(level, cursor, x, low.getY(), z) : Double.NaN;
            state.open[i] = !Double.isNaN(top);
            state.ys[i] = state.open[i] ? (float) (top - y0) : 0;
        }
    }

    /**
     * The top of the floor of its hall at a place: from over the dais down to under the floor, or NaN where a wall or pillar stands higher than the dais
     * or nothing stands at all.
     */
    private static double floorTop(Level level, BlockPos.MutableBlockPos cursor, double x, int floor, double z)
    {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        cursor.set(bx, floor + ShoresCitadel.DAIS_RISE, bz);
        if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty())
            return Double.NaN;
        for (int y = floor + ShoresCitadel.DAIS_RISE - 1; y >= floor - 1; y--)
        {
            cursor.setY(y);
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (!shape.isEmpty())
                return y + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    @Override
    protected AABB getBoundingBoxForCulling(HymnRing ring, float partialTicks)
    {
        double radius = ring.radius(partialTicks) + ThuriferPattern.BAND;
        return new AABB(ring.getX() - radius, ring.getY() - 1, ring.getZ() - radius, ring.getX() + radius, ring.getY() + ShoresCitadel.DAIS_RISE + 2,
                ring.getZ() + radius);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.fade <= 0 || state.radius <= 0)
            return;
        int tint = ARGB.multiplyAlpha(TINT, state.fade);
        int light = ARGB.multiplyAlpha(LIGHT, state.fade);
        collector.submitCustomGeometry(poseStack, TINT_TYPE, (pose, buffer) -> draw(state, pose, buffer, tint));
        collector.order(1).submitCustomGeometry(poseStack, LIGHT_TYPE, (pose, buffer) -> draw(state, pose, buffer, light));
    }

    /**
     * Its wall of rays and its band on the floor, segment by segment where the floor is open at both ends; where the floor steps between two points,
     * each half of the segment keeps its own point's height, so the ring steps with the floor rather than slanting up it.
     */
    private static void draw(State state, PoseStack.Pose pose, VertexConsumer buffer, int color)
    {
        float half = (float) ThuriferPattern.BAND / 2;
        float inner = Math.max(0, state.radius - half) / state.radius, outer = (state.radius + half) / state.radius;
        float scroll = state.age * SCROLL;
        float around = Mth.TWO_PI * state.radius / state.count / SHEET_BLOCKS;
        for (int i = 0; i < state.count; i++)
        {
            if (!state.open[i] || !state.open[i + 1])
                continue;
            float xa = state.xs[i], za = state.zs[i], ya = state.ys[i];
            float xb = state.xs[i + 1], zb = state.zs[i + 1], yb = state.ys[i + 1];
            float u0 = i * around + scroll, u1 = u0 + around;
            if (Math.abs(ya - yb) <= STEP)
            {
                piece(pose, buffer, xa, ya, za, xb, yb, zb, u0, u1, inner, outer, color);
                continue;
            }
            float xm = (xa + xb) / 2, zm = (za + zb) / 2, um = (u0 + u1) / 2;
            piece(pose, buffer, xa, ya, za, xm, ya, zm, u0, um, inner, outer, color);
            piece(pose, buffer, xm, yb, zm, xb, yb, zb, um, u1, inner, outer, color);
        }
    }

    /** One piece of its wall, facing out from the ring's foot and drawn once, as the render types cull nothing, and of its band under it. */
    private static void piece(PoseStack.Pose pose, VertexConsumer buffer, float xa, float ya, float za, float xb, float yb, float zb, float u0, float u1,
                              float inner, float outer, int color)
    {
        float nx = (xa + xb) / 2, nz = (za + zb) / 2;
        float length = Mth.sqrt(nx * nx + nz * nz);
        nx /= length;
        nz /= length;
        vertex(pose, buffer, xa, ya, za, u0, RAYS_V1, color, nx, 0, nz);
        vertex(pose, buffer, xb, yb, zb, u1, RAYS_V1, color, nx, 0, nz);
        vertex(pose, buffer, xb, yb + WALL_HIGH, zb, u1, RAYS_V0, color, nx, 0, nz);
        vertex(pose, buffer, xa, ya + WALL_HIGH, za, u0, RAYS_V0, color, nx, 0, nz);
        vertex(pose, buffer, xa * inner, ya + OVER_FLOOR, za * inner, u0, BAND_V0, color, 0, 1, 0);
        vertex(pose, buffer, xa * outer, ya + OVER_FLOOR, za * outer, u0, BAND_V1, color, 0, 1, 0);
        vertex(pose, buffer, xb * outer, yb + OVER_FLOOR, zb * outer, u1, BAND_V1, color, 0, 1, 0);
        vertex(pose, buffer, xb * inner, yb + OVER_FLOOR, zb * inner, u1, BAND_V0, color, 0, 1, 0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL)
                .setNormal(pose, nx, ny, nz);
    }
}
