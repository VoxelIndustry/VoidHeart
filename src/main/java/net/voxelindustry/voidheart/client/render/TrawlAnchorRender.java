package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.state.TrawlAnchorRenderState;
import net.voxelindustry.voidheart.common.content.trawler.AnchorCharge;
import net.voxelindustry.voidheart.common.content.trawler.AnchorDefence;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Trawl Anchor set in its bubble: the anchor standing on its flukes with its rings lit for its depth, six thin voidstone ribs with gold joints arched
 * over it like the trawler's cage in miniature, and the dark filament climbing from it toward the roof as it charges. A broken rib is gone, and grows
 * back from the floor through the lull until it stands whole again; the flakes of its breaking are particles the server sends.
 * <p>
 * Render types. Ribs, joints and filament are {@link RenderTypes#entitySolid}: opaque, writing depth, lit by the world, every face wound
 * counter-clockwise seen from outside so the near faces are the ones kept. The anchor is its own item model at full light, so its rings glow.
 * <p>
 * Per frame: at most 6 ribs of {@value #RIB_SEGMENTS} four-sided segments, 13 joint boxes and a filament of {@value #FILAMENT_SEGMENTS} segments, all
 * rebuilt, nothing cached.
 */
public class TrawlAnchorRender extends EntityRenderer<TrawlAnchorEntity, TrawlAnchorRenderState>
{
    private static final Identifier STONE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/voidstone_polished.png");
    private static final Identifier GOLD_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/cut_ravenous_gold.png");
    private static final RenderType STONE_TYPE = RenderTypes.entitySolid(STONE_TEXTURE);
    private static final RenderType GOLD_TYPE = RenderTypes.entitySolid(GOLD_TEXTURE);

    // The anchor stands on its flukes, sunk a hair into the floor, and turns slowly, faster as the charge fills
    private static final float ANCHOR_SCALE = 1.3F;
    private static final float ANCHOR_LIFT = ANCHOR_SCALE / 2 - 0.06F;
    private static final float TURN_SPEED = 0.6F;
    private static final float TURN_SPEED_CHARGED = 2.4F;

    private static final float RIB_HALF = 1 / 16F;
    private static final int RIB_SEGMENTS = 9;
    /** Feet start a little under the floor so no seam shows where they stand. */
    private static final float RIB_SINK = 0.05F;
    // Voidstone sockets the ribs stand in, each with a thin band of gold round its lip, as the cage's inlays
    private static final float FOOT_HALF = 2F / 16;
    private static final float FOOT_HEIGHT = 2 / 16F;
    private static final float BAND_PROUD = 0.25F / 16;
    private static final float BAND_HEIGHT = 0.75F / 16;
    // Under the lip rather than flush with it, so the band's top and the socket's don't share a plane
    private static final float BAND_DROP = 0.25F / 16;
    // A thin collar of gold round each rib halfway up, only a little proud of it
    private static final float JOINT_HALF = 1.25F / 16;
    private static final float JOINT_HEIGHT = 0.6F / 16;
    private static final float JOINT_AT = 0.5F;
    private static final float CAP_HALF = 1.5F / 16;
    // Darkens Ravenous Gold to the cage's dull inlay gold
    private static final int GOLD_TINT = 0xFF9E9E9E;

    private static final float FILAMENT_HALF = 0.5F / 16;
    private static final int FILAMENT_SEGMENTS = 10;
    private static final float FILAMENT_START = ANCHOR_LIFT + ANCHOR_SCALE / 2 - 0.1F;
    private static final float FILAMENT_SWAY = 0.06F;
    private static final float FILAMENT_SWAY_RATE = 0.035F;
    private static final int FILAMENT_TINT = 0xFF7C6E98;
    private static final int WHITE = 0xFFFFFFFF;

    // One per depth, made on first use: item components are not bound yet when renderers are built
    private final ItemStack[] anchors = new ItemStack[TrawlBalance.MAX_DEPTH + 1];

    public TrawlAnchorRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public TrawlAnchorRenderState createRenderState()
    {
        return new TrawlAnchorRenderState();
    }

    @Override
    public void extractRenderState(TrawlAnchorEntity entity, TrawlAnchorRenderState state, float partialTicks)
    {
        super.extractRenderState(entity, state, partialTicks);
        state.charge = entity.chargeProgress();
        state.roof = entity.roof();
        float speed = entity.isLocked() ? 0 : Mth.lerp(state.charge, TURN_SPEED, TURN_SPEED_CHARGED);
        state.turn = (entity.tickCount + partialTicks) * speed;

        float regrowth = AnchorDefence.regrowth(Math.round(entity.ribLull + partialTicks));
        state.anyRib = false;
        for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
        {
            state.ribs[rib] = (entity.ribs() & 1 << rib) != 0 ? 1 : regrowth;
            state.anyRib |= state.ribs[rib] >= 1;
        }

        int depth = Mth.clamp(entity.rings(), 0, TrawlBalance.MAX_DEPTH);
        if (anchors[depth] == null)
        {
            var stack = new ItemStack(TrawlerContent.TRAWL_ANCHOR);
            stack.set(TrawlerContent.ANCHOR_CHARGE, new AnchorCharge(GlobalPos.of(Level.OVERWORLD, entity.blockPosition()), 0, depth * TrawlBalance.CONTRAVOID_PER_DEPTH));
            anchors[depth] = stack;
        }
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.anchor, anchors[depth], ItemDisplayContext.FIXED, entity.level(), null, entity.getId());
    }

    /** The ribs reach past the bare anchor's own box, and the filament climbs far over it. */
    @Override
    protected AABB getBoundingBoxForCulling(TrawlAnchorEntity entity, float partialTicks)
    {
        float reach = TrawlAnchorEntity.RIB_RADIUS + 0.5F;
        return new AABB(entity.getX() - reach, entity.getY() - 0.1, entity.getZ() - reach, entity.getX() + reach, entity.getY() + Math.max(entity.roof(), TrawlAnchorEntity.RIB_HEIGHT) + 0.2,
                entity.getZ() + reach);
    }

    @Override
    public void submit(TrawlAnchorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, STONE_TYPE, (pose, buffer) ->
        {
            for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
            {
                if (state.ribs[rib] > 0)
                    rib(pose, buffer, rib, state.ribs[rib], light);
            }
            if (state.charge > 0)
                filament(pose, buffer, state, light);
            for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
            {
                float x = footX(rib);
                float z = footZ(rib);
                // The socket stays when its rib is broken, the place it grows back from
                box(pose, buffer, x - FOOT_HALF, 0, z - FOOT_HALF, x + FOOT_HALF, FOOT_HEIGHT, z + FOOT_HALF, WHITE, light);
            }
        });
        collector.submitCustomGeometry(poseStack, GOLD_TYPE, (pose, buffer) ->
        {
            for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
            {
                float x = footX(rib);
                float z = footZ(rib);
                float band = FOOT_HALF + BAND_PROUD;
                float bandTop = FOOT_HEIGHT - BAND_DROP;
                box(pose, buffer, x - band, bandTop - BAND_HEIGHT, z - band, x + band, bandTop, z + band, GOLD_TINT, light);
                if (state.ribs[rib] >= JOINT_AT)
                {
                    var joint = arc(rib, JOINT_AT);
                    box(pose, buffer, joint.x - JOINT_HALF, joint.y - JOINT_HEIGHT, joint.z - JOINT_HALF, joint.x + JOINT_HALF, joint.y + JOINT_HEIGHT, joint.z + JOINT_HALF,
                        GOLD_TINT, light);
                }
            }
            if (state.anyRib)
            {
                float top = TrawlAnchorEntity.RIB_HEIGHT;
                box(pose, buffer, -CAP_HALF, top - CAP_HALF, -CAP_HALF, CAP_HALF, top + CAP_HALF, CAP_HALF, GOLD_TINT, light);
            }
        });

        poseStack.pushPose();
        poseStack.translate(0, ANCHOR_LIFT, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(state.turn));
        poseStack.scale(ANCHOR_SCALE, ANCHOR_SCALE, ANCHOR_SCALE);
        state.anchor.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();

        super.submit(state, poseStack, collector, camera);
    }

    /**
     * A point on a rib's arch: a quarter ellipse rising from its foot on the floor to the top over the anchor.
     *
     * @param along 0 at the foot, 1 at the top
     */
    private static Vector3f arc(int rib, float along)
    {
        double angle = AnchorDefence.angleOf(rib);
        float turn = along * Mth.HALF_PI;
        float reach = TrawlAnchorEntity.RIB_RADIUS * Mth.cos(turn);
        float height = Mth.lerp(along, -RIB_SINK, 0) + TrawlAnchorEntity.RIB_HEIGHT * Mth.sin(turn);
        return new Vector3f((float) Math.cos(angle) * reach, height, (float) Math.sin(angle) * reach);
    }

    /**
     * A rib as a square tube along its arch, up to how far it stands, with its corners shared between segments and the tip closed while it grows.
     */
    private static void rib(PoseStack.Pose pose, VertexConsumer buffer, int rib, float stands, int light)
    {
        double angle = AnchorDefence.angleOf(rib);
        // Across the rib, level and square to the plane it arches in
        var side = new Vector3f((float) -Math.sin(angle), 0, (float) Math.cos(angle)).mul(RIB_HALF);
        int segments = Math.max(1, Mth.ceil(RIB_SEGMENTS * stands));
        Vector3f[] previous = null;
        float vPrevious = 0;
        for (int i = 0; i <= segments; i++)
        {
            float along = Math.min(stands, i / (float) RIB_SEGMENTS);
            var point = arc(rib, along);
            var tangent = new Vector3f(arc(rib, Math.min(1, along + 0.01F))).sub(arc(rib, Math.max(0, along - 0.01F))).normalize();
            var up = new Vector3f(tangent).cross(side).normalize().mul(RIB_HALF);
            Vector3f[] ring = {
                    new Vector3f(point).add(side).add(up),
                    new Vector3f(point).sub(side).add(up),
                    new Vector3f(point).sub(side).sub(up),
                    new Vector3f(point).add(side).sub(up)
            };
            float v = along * 2.5F;
            if (previous != null)
            {
                for (int face = 0; face < 4; face++)
                {
                    int next = (face + 1) % 4;
                    var outward = new Vector3f(previous[face]).add(previous[next]).add(ring[face]).add(ring[next]).mul(0.25F).sub(point);
                    quad(pose, buffer, previous[face], previous[next], ring[next], ring[face], 0, vPrevious, 2 * RIB_HALF, v, outward, WHITE, light);
                }
            }
            previous = ring;
            vPrevious = v;
            if (along >= stands)
                break;
        }
        if (stands < 1 && previous != null)
        {
            var tip = arc(rib, stands);
            var outward = new Vector3f(arc(rib, Math.min(1, stands + 0.01F))).sub(tip);
            quad(pose, buffer, previous[0], previous[1], previous[2], previous[3], 0, 0, 2 * RIB_HALF, 2 * RIB_HALF, outward, WHITE, light);
        }
    }

    /**
     * The dark filament climbing from the anchor's top toward the roof, reaching it as the charge fills, swaying a little and held at the anchor.
     */
    private static void filament(PoseStack.Pose pose, VertexConsumer buffer, TrawlAnchorRenderState state, int light)
    {
        float top = FILAMENT_START + (state.roof - FILAMENT_START) * state.charge;
        if (top <= FILAMENT_START)
            return;
        var side = new Vector3f(FILAMENT_HALF, 0, 0);
        var depth = new Vector3f(0, 0, FILAMENT_HALF);
        Vector3f[] previous = null;
        float vPrevious = 0;
        for (int i = 0; i <= FILAMENT_SEGMENTS; i++)
        {
            float along = i / (float) FILAMENT_SEGMENTS;
            // Held still at the anchor, free at its climbing end
            float sway = Mth.sin(along * Mth.HALF_PI) * FILAMENT_SWAY;
            var point = new Vector3f(sway * Mth.sin(state.ageInTicks * FILAMENT_SWAY_RATE + along * 3), Mth.lerp(along, FILAMENT_START, top),
                    sway * Mth.cos(state.ageInTicks * FILAMENT_SWAY_RATE * 0.73F + along * 2));
            Vector3f[] ring = {
                    new Vector3f(point).add(side).add(depth),
                    new Vector3f(point).sub(side).add(depth),
                    new Vector3f(point).sub(side).sub(depth),
                    new Vector3f(point).add(side).sub(depth)
            };
            float v = -point.y;
            if (previous != null)
            {
                for (int face = 0; face < 4; face++)
                {
                    int next = (face + 1) % 4;
                    var outward = new Vector3f(previous[face]).add(previous[next]).add(ring[face]).add(ring[next]).mul(0.25F).sub(point);
                    outward.y = 0;
                    quad(pose, buffer, previous[face], previous[next], ring[next], ring[face], 0, vPrevious, 2 * FILAMENT_HALF, v, outward, FILAMENT_TINT, light);
                }
            }
            previous = ring;
            vPrevious = v;
        }
        if (previous != null)
            quad(pose, buffer, previous[0], previous[1], previous[2], previous[3], 0, 0, 2 * FILAMENT_HALF, 2 * FILAMENT_HALF, new Vector3f(0, 1, 0), FILAMENT_TINT, light);
    }

    private static float footX(int rib)
    {
        return (float) Math.cos(AnchorDefence.angleOf(rib)) * TrawlAnchorEntity.RIB_RADIUS;
    }

    private static float footZ(int rib)
    {
        return (float) Math.sin(AnchorDefence.angleOf(rib)) * TrawlAnchorEntity.RIB_RADIUS;
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light)
    {
        var a = new Vector3f(x0, y0, z0);
        var b = new Vector3f(x1, y0, z0);
        var c = new Vector3f(x1, y0, z1);
        var d = new Vector3f(x0, y0, z1);
        var e = new Vector3f(x0, y1, z0);
        var f = new Vector3f(x1, y1, z0);
        var g = new Vector3f(x1, y1, z1);
        var h = new Vector3f(x0, y1, z1);
        float du = x1 - x0;
        float dv = y1 - y0;
        float dw = z1 - z0;
        quad(pose, buffer, a, b, c, d, 0, 0, du, dw, new Vector3f(0, -1, 0), color, light);
        quad(pose, buffer, e, f, g, h, 0, 0, du, dw, new Vector3f(0, 1, 0), color, light);
        quad(pose, buffer, a, b, f, e, 0, 0, du, dv, new Vector3f(0, 0, -1), color, light);
        quad(pose, buffer, d, c, g, h, 0, 0, du, dv, new Vector3f(0, 0, 1), color, light);
        quad(pose, buffer, a, d, h, e, 0, 0, dw, dv, new Vector3f(-1, 0, 0), color, light);
        quad(pose, buffer, b, c, g, f, 0, 0, dw, dv, new Vector3f(1, 0, 0), color, light);
    }

    /**
     * A face through four corners in order round it, wound counter-clockwise seen from the side its outward normal points to, whichever way they came.
     */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                             float u0, float v0, float u1, float v1, Vector3f outward, int color, int light)
    {
        var normal = new Vector3f(outward).normalize();
        var turn = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
        if (turn.dot(normal) < 0)
        {
            vertex(pose, buffer, a, u0, v0, color, light, normal);
            vertex(pose, buffer, d, u0, v1, color, light, normal);
            vertex(pose, buffer, c, u1, v1, color, light, normal);
            vertex(pose, buffer, b, u1, v0, color, light, normal);
        }
        else
        {
            vertex(pose, buffer, a, u0, v0, color, light, normal);
            vertex(pose, buffer, b, u1, v0, color, light, normal);
            vertex(pose, buffer, c, u1, v1, color, light, normal);
            vertex(pose, buffer, d, u0, v1, color, light, normal);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color, int light, Vector3f normal)
    {
        buffer.addVertex(pose, at.x, at.y, at.z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }
}
