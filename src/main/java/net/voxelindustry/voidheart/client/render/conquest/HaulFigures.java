package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Vector3f;

import java.util.List;

/**
 * What a table shows round a land as it is hauled in: the chains and the rings they run from, the pieces that shear off it, the light out of its cracks and,
 * once it has given, the sky it leaves. The land itself is bent in its shader.
 */
final class HaulFigures
{
    private static final double SEEN_FROM    = 24;
    private static final float  RING_INSET   = 0.065F;
    private static final float  RING_RISES   = 0.8F;
    private static final int    RING         = 0x2C2634, BRASS = 0x7F6B47;
    private static final float  LINK         = 0.95F, LINK_STEP = 2.7F * LINK;
    /** A mooring's own iron, its plate, what rusts where links pass through each other, and the sea's salt on some of it. */
    private static final int    IRON         = 0x55555E, PLATE = 0x3A3A42, RUST = 0x6A3F26, SALT = 0x96938A;
    private static final double SALTED       = 0.22;

    private static final int    PIECES       = 11;
    private static final float  PIECE_FROM   = 26, PIECE_EVERY = 10.5F;
    private static final int    PIECE        = 0x2A2036, PIECE_TOP = 0x3A2654;
    private static final int    LUMP_TALL    = 3;
    private static final float[] LUMP_RAGGED = { 0.2F, 0.3F, 0.72F };
    private static final float  LUMP_LIT     = 0.07F;

    private static final int    SEAM         = 0xFFD27A;
    private static final float  SEAM_WIDE    = 5, SEAM_ALPHA = 0.28F;
    private static final float  HEART_WIDE   = 27, HEART_ALPHA = 0.19F;

    private static final float  SHARDS_WIDE  = 30;
    private static final float  SHARD_TALL   = 15, SHARD_WIDE = 19, SHARD_ALPHA = 0.13F;
    private static final float  SHARD_DRIFTS = 5;
    /** When the first of them is drawn off through the portal and how long after each the next. */
    private static final float  SHARD_LEAVES = 3.5F, SHARD_NEXT = 1.2F;
    private static final int    MOTES        = 60;
    private static final int[]  GOLD         = { 0xFFF2C2, 0xFFDB85, 0xFAB36B };

    private final WarGround       ground;
    private final OculusFootprint footprint;
    private final HaulPose        pose;
    private final WarBrush        brush;
    private final float           time;
    private final float           since;
    private final int             shards;

    HaulFigures(WarGround ground, OculusFootprint footprint, HaulPose pose, WarBrush brush, float time)
    {
        this.ground = ground;
        this.footprint = footprint;
        this.pose = pose;
        this.brush = brush;
        this.time = time;
        this.since = pose.seconds() - HaulBalance.SECONDS;
        shards = HaulBalance.gives(ground.land().plan.spec().size());
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (brush.away() >= SEEN_FROM)
            return;
        collector.submitCustomGeometry(poseStack, WarPipelines.FIGURES, (entry, buffer) ->
        {
            for (int chain = 0; chain < HaulChain.CHAINS; chain++)
                chain(entry, buffer, chain);
            if (since < 0)
                pieces(entry, buffer);
            else
                motes(entry, buffer);
        });
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, this::glows);
        if (pose.gone())
            for (int shard = 0; shard < shards; shard++)
                shard(poseStack, collector, shard);
    }

    private Vector3f ring(int chain)
    {
        var place = brush.place;
        float halfWide = (footprint.width() / 2F - RING_INSET) / place.cell();
        float halfDeep = (footprint.depth() / 2F - RING_INSET) / place.cell();
        return HaulChain.ring(chain, (footprint.width() / 2F - place.x()) / place.cell(), (footprint.depth() / 2F - place.z()) / place.cell(), halfWide, halfDeep);
    }

    private void chain(PoseStack.Pose entry, VertexConsumer buffer, int chain)
    {
        var ring = ring(chain);
        float risen = Math.clamp(pose.seconds() / RING_RISES, 0, 1);
        var level = new Vector3f[] { new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1) };
        float down = (risen - 1) * 3;
        brush.solid(entry, buffer, new Vector3f(ring.x, 0.9F + down, ring.z), level, new float[] { 2.6F, 1, 2.6F }, RING);
        brush.solid(entry, buffer, new Vector3f(ring.x, 2.1F + down, ring.z), level, new float[] { 1.4F, 0.5F, 1.4F }, BRASS);
        links(entry, buffer, HaulChain.path(pose, chain, ring));
    }

    private void links(PoseStack.Pose entry, VertexConsumer buffer, List<Vector3f> path)
    {
        float left = 0;
        int link = 0;
        for (int index = 1; index < path.size(); index++)
        {
            var from = path.get(index - 1);
            var along = new Vector3f(path.get(index)).sub(from);
            float length = along.length();
            if (length < 1E-4F)
                continue;
            along.div(length);
            var side = new Vector3f(along).cross(Math.abs(along.y) > 0.95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
            var up = new Vector3f(side).cross(along);
            for (; left < length; left += LINK_STEP, link++)
                link(entry, buffer, new Vector3f(from).fma(left, along), along, link % 2 == 0 ? up : side, link % 2 == 0 ? side : new Vector3f(up).negate(), link);
            left -= length;
        }
    }

    private void link(PoseStack.Pose entry, VertexConsumer buffer, Vector3f middle, Vector3f along, Vector3f up, Vector3f side, int link)
    {
        var axes = new Vector3f[] { along, up, side };
        double worn = 0.94 + 0.16 * WarLand.chance(link, 5, 9);
        boolean flat = link % 2 == 0;
        for (int end = -1; end <= 1; end += 2)
        {
            brush.solid(entry, buffer, new Vector3f(middle).fma(end * LINK, side), axes, new float[] { 1.7F * LINK, 0.31F * LINK, 0.31F * LINK },
                    WarLand.shade(WarLand.chance(link, 6 + end, 9) < SALTED ? SALT : IRON, worn));
            brush.solid(entry, buffer, new Vector3f(middle).fma(end * 1.55F * LINK, along), axes, new float[] { 0.31F * LINK, 0.31F * LINK, 1.25F * LINK },
                    WarLand.shade(RUST, worn));
            if (flat)
                brush.solid(entry, buffer, new Vector3f(middle).fma(end * 0.72F * LINK, along), axes, new float[] { 0.55F * LINK, 0.12F * LINK, 0.75F * LINK },
                        WarLand.shade(PLATE, worn));
        }
        if (flat)
            brush.solid(entry, buffer, middle, axes, new float[] { 0.24F * LINK, 0.28F * LINK, 0.75F * LINK }, WarLand.shade(IRON, worn));
    }

    /** Lumps of its edge that come away one by one and hang beside it, never quite still, until it gives. */
    private void pieces(PoseStack.Pose entry, VertexConsumer buffer)
    {
        var bend = pose.bend();
        for (int piece = 0; piece < PIECES; piece++)
        {
            float loose = pose.seconds() - PIECE_FROM - piece * PIECE_EVERY - 4 * own(piece, 1);
            if (loose <= 0)
                continue;
            double way = (piece * 0.382 + own(piece, 2) * 0.1) * Math.PI * 2;
            float outX = (float) Math.cos(way);
            float outZ = (float) Math.sin(way);
            float reach = bend.reach(outX, outZ) * 0.97F;
            var edge = pose.at(bend.middleX + outX * reach, -1, bend.middleZ + outZ * reach);
            var heart = bend.heart(pose.bent(), pose.lift());
            var away = new Vector3f(edge.x - heart.x, 0, edge.z - heart.z);
            away = away.lengthSquared() < 1 ? new Vector3f(outX, 0, outZ) : away.normalize();
            float drifted = (4 + 9 * own(piece, 3)) * (1 - (float) Math.exp(-loose / 6));
            var at = edge.fma(drifted + 3, away).add(0, (float) Math.sin(time * 0.03F + piece) * 0.5F - drifted * 0.35F, 0);
            float turned = own(piece, 4) * 6 + loose * 0.05F * (own(piece, 5) - 0.5F);
            float tipped = (own(piece, 6) - 0.5F) * Math.min(1, loose / 5);
            var along = new Vector3f((float) Math.cos(turned) * (float) Math.cos(tipped), (float) Math.sin(tipped), (float) Math.sin(turned) * (float) Math.cos(tipped));
            var side = new Vector3f(along).cross(0, 1, 0).normalize();
            var axes = new Vector3f[] { along, new Vector3f(side).cross(along), side };
            lump(entry, buffer, piece, at, axes, Math.min(1, loose * 2));
        }
    }

    /** A clod of cells like those of the land it broke from, ragged at its corners and thinner underneath. */
    private void lump(PoseStack.Pose entry, VertexConsumer buffer, int piece, Vector3f middle, Vector3f[] axes, float grown)
    {
        int wide = 2 + (int) (own(piece, 7) * 2.99F), deep = 2 + (int) (own(piece, 8) * 1.99F);
        float half = 0.5F * grown;
        for (int layer = 0; layer < LUMP_TALL; layer++)
            for (int x = 0; x < wide; x++)
                for (int z = 0; z < deep; z++)
                {
                    int cell = piece * 64 + layer * 16 + x * 4 + z;
                    boolean edge = x == 0 || x == wide - 1 || z == 0 || z == deep - 1;
                    if (edge && own(cell, 21) < LUMP_RAGGED[layer])
                        continue;
                    var at = new Vector3f(middle).fma((x - (wide - 1) / 2F) * grown, axes[0]).fma((1 - layer) * grown, axes[1]).fma((z - (deep - 1) / 2F) * grown, axes[2]);
                    boolean lit = layer > 0 && own(cell, 23) < LUMP_LIT;
                    brush.solid(entry, buffer, at, axes, new float[] { half, half, half },
                            lit ? SEAM : WarLand.shade(layer == 0 ? PIECE_TOP : PIECE, 0.8 + 0.45 * own(cell, 22)));
                }
    }

    private static float own(int which, int what)
    {
        return (float) WarLand.chance(which, 131 + what, 7);
    }

    /** What the cracks let out hangs where the land was a while. */
    private void motes(PoseStack.Pose entry, VertexConsumer buffer)
    {
        var heart = pose.bend().heart(pose.bent(), pose.lift());
        for (int mote = 0; mote < MOTES; mote++)
        {
            double way = own(mote, 11) * Math.PI * 2;
            float out = 4 + 38 * own(mote, 12) * (1 - (float) Math.exp(-since / 3));
            float up = (own(mote, 13) * 34 + 2 - heart.y) * (1 - (float) Math.exp(-since / 3)) + heart.y + (float) Math.sin(time * 0.02F + mote) * 0.8F;
            float lasts = 7 + 15 * own(mote, 14);
            float side = 0.5F * Math.clamp((lasts - since) / 3, 0, 1);
            if (side > 0.02F)
                cube(entry, buffer, heart.x + (float) Math.cos(way) * out, up, heart.z + (float) Math.sin(way) * out, side, GOLD[mote % GOLD.length]);
        }
    }

    private void cube(PoseStack.Pose entry, VertexConsumer buffer, float x, float y, float z, float side, int rgb)
    {
        var axes = new Vector3f[] { new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1) };
        brush.solid(entry, buffer, new Vector3f(x, y, z), axes, new float[] { side / 2, side / 2, side / 2 }, rgb);
    }

    private void glows(PoseStack.Pose entry, VertexConsumer buffer)
    {
        var heart = pose.bend().heart(pose.bent(), pose.lift());
        if (since < 0)
        {
            for (var glow : ground.glows())
                if (WarLand.chance(glow[0], 9, glow[1]) < pose.cracked())
                    brush.halo(entry, buffer, glow[0] + 0.5F, -glow[2] - 0.5F, glow[1] + 0.5F, SEAM_WIDE, SEAM, SEAM_ALPHA * pose.cracked());
        }
        float gives = since < 0 ? 0 : Math.max(0, 1 - since / 1.5F);
        halo(entry, buffer, heart, HEART_WIDE, SEAM, HEART_ALPHA * Math.max(since < 0 ? pose.cracked() * pose.cracked() : 0, 1.3F * gives));
        if (pose.gone())
            for (int shard = 0; shard < shards; shard++)
                halo(entry, buffer, shardAt(shard), SHARD_WIDE, SEAM, SHARD_ALPHA * there(shard));
    }

    private void halo(PoseStack.Pose entry, VertexConsumer buffer, Vector3f at, float wide, int rgb, float alpha)
    {
        GlowDraw.softDot(buffer, entry, brush.still(at.x, at.y, at.z), wide * brush.place.cell(), rgb, alpha);
    }

    private float there(int shard)
    {
        return Math.clamp((SHARD_LEAVES + shard * SHARD_NEXT - since) / 1.2F, 0, 1);
    }

    private Vector3f shardAt(int shard)
    {
        var heart = pose.bend().heart(pose.bent(), pose.lift());
        float drifted = 1 - (float) Math.exp(-since / SHARD_DRIFTS * 2.2F);
        double way = shard * 2.4 + since * 0.02;
        float out = (6 + SHARDS_WIDE * shard / (shards - 1)) * drifted;
        float high = heart.y + (19 + 4 * (float) Math.sin(shard * 1.7) - heart.y) * drifted + (float) Math.sin(time * 0.025F + shard * 2) * 0.9F;
        return new Vector3f(heart.x + (float) Math.cos(way) * out, high, heart.z + (float) Math.sin(way) * out);
    }

    private void shard(PoseStack poseStack, SubmitNodeCollector collector, int shard)
    {
        float there = there(shard);
        var level = Minecraft.getInstance().level;
        if (there <= 0 || level == null)
            return;
        var spot = shardAt(shard);
        var at = brush.still(spot.x, spot.y, spot.z);
        var state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, new ItemStack(HaulContent.FIRSTLIGHT), ItemDisplayContext.NONE, level, null, shard);
        var poses = poseStack;
        poses.pushPose();
        poses.translate(at.x, at.y, at.z);
        poses.rotate(Axis.YP, shard * 1.3F + (float) Math.sin(time * 0.012F + shard * 3) * 0.5F);
        poses.rotate(Axis.ZP, (float) Math.sin(shard * 2.1F) * 0.3F);
        float size = SHARD_TALL * brush.place.cell() * there * Math.min(1, 0.35F + since * 0.5F);
        poses.scale(size, size, size);
        state.submit(poses, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        poses.popPose();
    }
}
