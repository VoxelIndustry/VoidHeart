package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Almoner's biting coin: a gold coin twelve block pixels across and two thick, a lid over a base hinged at its back. Flung, it flies its arc from the
 * purse turning end over end; landed, it lies still with a star of light glinting on it now and then, more often as its time runs out; then its lid creaks
 * open on a red mouth ringed with teeth, slams shut, chews a moment if it bit someone, and shrinks away. Landed in a drift, it isn't drawn until it opens. The coin takes the hall's light, the glint is lit
 * whatever the light. Its sides are worked out once, a face for each edge of its round, so it reads as a coin edge on.
 */
public class BitingCoinRender extends EntityRenderer<BitingCoin, BitingCoinRender.State>
{
    public static final Identifier  TEXTURE    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/biting_coin.png");
    private static final RenderType TYPE       = RenderTypes.entityCutout(TEXTURE);
    private static final RenderType GLINT_TYPE = RenderTypes.entityTranslucentEmissive(TEXTURE);
    private static final float      SHEET_W    = 64;
    private static final float      SHEET_H    = 32;
    private static final float      PIXEL      = 1 / 16F;
    private static final int        GLOW_LIGHT = LightCoordsUtil.pack(15, 15);

    /** How many pixels across it is, and where its faces lie on the sheet: its gold face, the roof and floor of its mouth and its gold back. */
    public static final int  DIAMETER = 12;
    private static final int FACE_U   = 0;
    private static final int ROOF_U   = 16;
    private static final int FLOOR_U  = 32;
    private static final int BACK_U   = 48;
    /** Its milled edge, a strip of a few texels its sides take in turn, and the glint's star. */
    private static final int RIM_U    = 0;
    private static final int RIM_V    = 16;
    private static final int RIM_TEXELS = 4;
    private static final int GLINT_U  = 8;
    private static final int GLINT_V  = 16;
    private static final int GLINT_W  = 5;

    /** How far its lid gapes at the most, in degrees, how fast it turns in flight, and how its lid works while it chews. */
    private static final float GAPE_DEGREES = 75;
    private static final float SPIN         = 40;
    private static final float CHEW_DEGREES = 14;
    private static final float CHEW_RATE    = 0.9F;
    private static final float SHAKE        = 0.5F * PIXEL;
    /** How long it takes to shrink away at its end, and how far over the floor it lies. */
    private static final float VANISH       = 4;
    private static final float LIFT         = 0.004F;
    /** How far apart its lid's underside sits from its base's top while shut, so the two never fight. */
    private static final float SEAM         = 0.002F;
    /** The glint: ticks between glints once landed and just before it opens, how long one lasts, how big it grows and how bright. */
    private static final float GLINT_SLOW   = 22;
    private static final float GLINT_FAST   = 8;
    private static final float GLINT_TICKS  = 5;
    private static final float GLINT_SIZE   = 0.32F;
    private static final int   GLINT_ALPHA  = 235;
    private static final float GLINT_OVER   = 0.12F;

    private static final float      RADIUS = DIAMETER / 2F * PIXEL;
    private static final boolean[][] ROUND = new boolean[DIAMETER][DIAMETER];
    /** Each edge of its round: the pixel's column and row and which way the edge faces, 0 -x, 1 +x, 2 -z, 3 +z. */
    private static final List<int[]> EDGES = new ArrayList<>();

    static
    {
        float half = DIAMETER / 2F;
        for (int i = 0; i < DIAMETER; i++)
            for (int j = 0; j < DIAMETER; j++)
            {
                float x = i + 0.5F - half, z = j + 0.5F - half;
                ROUND[i][j] = x * x + z * z <= half * half;
            }
        for (int i = 0; i < DIAMETER; i++)
            for (int j = 0; j < DIAMETER; j++)
            {
                if (!ROUND[i][j])
                    continue;
                if (!inside(i - 1, j))
                    EDGES.add(new int[] { i, j, 0 });
                if (!inside(i + 1, j))
                    EDGES.add(new int[] { i, j, 1 });
                if (!inside(i, j - 1))
                    EDGES.add(new int[] { i, j, 2 });
                if (!inside(i, j + 1))
                    EDGES.add(new int[] { i, j, 3 });
            }
    }

    private static boolean inside(int i, int j)
    {
        return i >= 0 && j >= 0 && i < DIAMETER && j < DIAMETER && ROUND[i][j];
    }

    /** Whether a pixel of its face lies inside its round, for the texture's script to match. */
    public static boolean round(int i, int j)
    {
        return inside(i, j);
    }

    public static class State extends EntityRenderState
    {
        float   age;
        int     flight;
        int     snaps;
        int     opens;
        float   fromX;
        float   fromY;
        float   fromZ;
        boolean bit;
        boolean hidden;
        float   heading;
        int     seed;
    }

    public BitingCoinRender(EntityRendererProvider.Context context)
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
    public void extractRenderState(BitingCoin coin, State state, float partialTicks)
    {
        super.extractRenderState(coin, state, partialTicks);
        state.age = coin.age(partialTicks);
        state.flight = coin.flight();
        state.snaps = coin.snaps();
        state.opens = coin.opens();
        var from = coin.from();
        state.fromX = from.x();
        state.fromY = from.y();
        state.fromZ = from.z();
        state.bit = coin.bit();
        state.hidden = coin.hidden();
        state.heading = coin.getYRot();
        state.seed = coin.getId();
    }

    @Override
    protected AABB getBoundingBoxForCulling(BitingCoin coin, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(coin, partialTicks).inflate(RADIUS);
        if (coin.tickCount > coin.flight())
            return box;
        var from = coin.from();
        return box.expandTowards(from.x(), from.y(), from.z()).expandTowards(0, AlmonerPattern.arc(Math.hypot(from.x(), from.z())) + 1, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float age = state.age;
        int flight = state.flight;
        int snaps = state.snaps;
        int life = AlmonerPattern.lifeFrom(snaps, state.bit);
        float size = Mth.clamp((life - age) / VANISH, 0, 1);
        if (size <= 0)
            return;
        int light = state.lightCoords;

        poseStack.pushPose();
        if (age < flight)
        {
            // Along its arc from the purse, turning end over end about the line across its way
            float t = AlmonerPattern.thrown(age, flight);
            float flat = Mth.sqrt(state.fromX * state.fromX + state.fromZ * state.fromZ);
            float rise = (float) AlmonerPattern.arc(flat) * 4 * t * (1 - t);
            poseStack.translate(state.fromX * (1 - t), state.fromY * (1 - t) + rise + RADIUS, state.fromZ * (1 - t));
            poseStack.rotate(Axis.YP.rotation((float) Mth.atan2(-state.fromX, -state.fromZ)));
            poseStack.rotate(Axis.XP.rotationDegrees(age * SPIN));
            poseStack.translate(0, -PIXEL, 0);
            collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
            {
                disc(pose, buffer, light, 0, PIXEL, FLOOR_U, BACK_U);
                disc(pose, buffer, light, PIXEL + SEAM, 2 * PIXEL, FACE_U, ROOF_U);
            });
            poseStack.popPose();
            return;
        }

        float open = AlmonerPattern.open(age, snaps, state.opens);
        // In a drift it lies out of sight until it opens
        if (state.hidden && age < snaps && open <= 0)
        {
            poseStack.popPose();
            return;
        }
        float chewing = state.bit && age > snaps + AlmonerPattern.SNAP ? age - snaps - AlmonerPattern.SNAP : -1;
        float gape = open * GAPE_DEGREES;
        if (chewing >= 0)
            gape = Math.abs(Mth.sin(chewing * CHEW_RATE)) * CHEW_DEGREES;
        poseStack.translate(chewing >= 0 ? Mth.sin(age * 2.3F) * SHAKE : 0, LIFT, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.heading));
        poseStack.scale(size, size, size);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> disc(pose, buffer, light, 0, PIXEL, FLOOR_U, BACK_U));
        // The lid, hinged along its back edge at the base's top
        poseStack.pushPose();
        poseStack.translate(0, PIXEL, -RADIUS);
        poseStack.rotate(Axis.XP.rotationDegrees(-gape));
        poseStack.translate(0, -PIXEL, RADIUS);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> disc(pose, buffer, light, PIXEL + SEAM, 2 * PIXEL, FACE_U, ROOF_U));
        poseStack.popPose();
        poseStack.popPose();

        float glint = state.hidden ? 0 : glint(age, flight, snaps - state.opens, state.seed);
        if (glint > 0)
        {
            poseStack.pushPose();
            float spread = RADIUS * 0.6F;
            poseStack.translate(Mth.sin(state.seed * 1.7F + Mth.floor(age / GLINT_FAST)) * spread, GLINT_OVER,
                    Mth.cos(state.seed * 2.3F + Mth.floor(age / GLINT_FAST)) * spread);
            poseStack.rotate(camera.orientation);
            float half = GLINT_SIZE * glint / 2;
            int color = ARGB.color(GLINT_ALPHA, 0xFFFFFF);
            collector.submitCustomGeometry(poseStack, GLINT_TYPE, (pose, buffer) -> glintQuad(pose, buffer, half, color));
            poseStack.popPose();
        }
    }

    /**
     * How big its glint is now, 0 for none: once landed it glints in windows that shorten as its time runs out, at a turn of each window its own, growing
     * and shrinking over a few ticks, and stops as it starts to open. A coin that lies until something steps on it glints slowly until near its end.
     */
    private static float glint(float age, int landed, int opens, int seed)
    {
        float start = landed;
        int window = 0;
        while (start < opens && start <= age)
        {
            float through = (start - landed) / Math.max(1, opens - landed);
            float length = Mth.lerp(through, GLINT_SLOW, GLINT_FAST);
            float at = start + Mth.frac(Mth.sin(seed * 12.9898F + window * 78.233F) * 43758.547F) * (length - GLINT_TICKS);
            if (age >= at && age < at + GLINT_TICKS && at + GLINT_TICKS <= opens)
                return Mth.sin((age - at) / GLINT_TICKS * Mth.PI);
            start += length;
            window++;
        }
        return 0;
    }

    /** One disc of the coin between two heights, its top and bottom taking faces from the sheet and its round edge a face for each pixel. */
    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, int light, float y0, float y1, int topU, int bottomU)
    {
        float v0 = 0, v1 = DIAMETER / SHEET_H;
        quad(pose, buffer, light, 0, 1, 0,
                -RADIUS, y1, RADIUS, RADIUS, y1, RADIUS, RADIUS, y1, -RADIUS, -RADIUS, y1, -RADIUS,
                topU / SHEET_W, v1, (topU + DIAMETER) / SHEET_W, v1, (topU + DIAMETER) / SHEET_W, v0, topU / SHEET_W, v0);
        quad(pose, buffer, light, 0, -1, 0,
                -RADIUS, y0, -RADIUS, RADIUS, y0, -RADIUS, RADIUS, y0, RADIUS, -RADIUS, y0, RADIUS,
                bottomU / SHEET_W, v0, (bottomU + DIAMETER) / SHEET_W, v0, (bottomU + DIAMETER) / SHEET_W, v1, bottomU / SHEET_W, v1);
        float rv0 = RIM_V / SHEET_H, rv1 = (RIM_V + 1) / SHEET_H;
        for (int[] edge : EDGES)
        {
            int i = edge[0], j = edge[1];
            int texel = RIM_U + (i + j) % RIM_TEXELS;
            float u0 = texel / SHEET_W, u1 = (texel + 1) / SHEET_W;
            float xa = (i - DIAMETER / 2F) * PIXEL, xb = xa + PIXEL;
            float za = (j - DIAMETER / 2F) * PIXEL, zb = za + PIXEL;
            switch (edge[2])
            {
                case 0 -> quad(pose, buffer, light, -1, 0, 0, xa, y0, za, xa, y0, zb, xa, y1, zb, xa, y1, za, u0, rv1, u1, rv1, u1, rv0, u0, rv0);
                case 1 -> quad(pose, buffer, light, 1, 0, 0, xb, y0, zb, xb, y0, za, xb, y1, za, xb, y1, zb, u0, rv1, u1, rv1, u1, rv0, u0, rv0);
                case 2 -> quad(pose, buffer, light, 0, 0, -1, xb, y0, za, xa, y0, za, xa, y1, za, xb, y1, za, u0, rv1, u1, rv1, u1, rv0, u0, rv0);
                default -> quad(pose, buffer, light, 0, 0, 1, xa, y0, zb, xb, y0, zb, xb, y1, zb, xa, y1, zb, u0, rv1, u1, rv1, u1, rv0, u0, rv0);
            }
        }
    }

    private static void glintQuad(PoseStack.Pose pose, VertexConsumer buffer, float half, int color)
    {
        float u0 = GLINT_U / SHEET_W, u1 = (GLINT_U + GLINT_W) / SHEET_W, v0 = GLINT_V / SHEET_H, v1 = (GLINT_V + GLINT_W) / SHEET_H;
        vertex(pose, buffer, -half, -half, 0, u0, v1, color, GLOW_LIGHT, 0, 0, 1);
        vertex(pose, buffer, half, -half, 0, u1, v1, color, GLOW_LIGHT, 0, 0, 1);
        vertex(pose, buffer, half, half, 0, u1, v0, color, GLOW_LIGHT, 0, 0, 1);
        vertex(pose, buffer, -half, half, 0, u0, v0, color, GLOW_LIGHT, 0, 0, 1);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3)
    {
        vertex(pose, buffer, x0, y0, z0, u0, v0, -1, light, nx, ny, nz);
        vertex(pose, buffer, x1, y1, z1, u1, v1, -1, light, nx, ny, nz);
        vertex(pose, buffer, x2, y2, z2, u2, v2, -1, light, nx, ny, nz);
        vertex(pose, buffer, x3, y3, z3, u3, v3, -1, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light,
                               float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
