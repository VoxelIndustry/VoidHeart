package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import org.joml.Vector3f;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a portal shows of a haul over the folding of its land: the chains run out of its frame and, once that world has given in, the light it leaves. */
final class HaulRender
{
    /** Half a link's length and width, half the breadth and thickness of its rim, and how far on the next starts: a mooring's own links, in small. */
    private static final float LINK = 0.44F, WIDE = 0.19F, RIM = 0.064F, THIN = 0.042F, NEXT = 0.75F;
    /** How thin the plate over a flat link's eyes is, and how much longer a link runs through the next than its rim. */
    private static final float PLATE = 0.022F;
    /** How far off a link is drawn by its two sides alone, then as one bar. */
    private static final float SIDES_FROM = 15, BAR_FROM = 32;
    private static final int   IRON = 0xFFFFFF, WORN = 0xD8D8DC;
    private static final float SHARD = 0.7F, TURNS = 0.75F, LEANS = 0.35F, GLOW_WIDE = 1.1F, GLOW_ALPHA = 0.3F;
    private static final int   GLOW = 0xFFD27A;

    private static final Identifier MOORING = Identifier.fromNamespaceAndPath(MODID, "block/shores/mooring_");

    private record Iron(TextureAtlasSprite iron, TextureAtlasSprite plate, TextureAtlasSprite rust)
    {
    }

    private HaulRender()
    {
    }

    static void chains(Door door, Door.Seen seen, FarLanding landing, int slot, SubmitNodeCollector collector, float partial)
    {
        double seconds = door.pulled(partial);
        if (seconds <= 0)
            return;
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var iron = new Iron(atlas.getSprite(MOORING.withSuffix("iron")), atlas.getSprite(MOORING.withSuffix("plate")), atlas.getSprite(MOORING.withSuffix("rust")));
        var fold = FarFold.of(seconds);
        var poseStack = new PoseStack();
        poseStack.mulPose(seen.fromDoor());
        collector.submitCustomGeometry(poseStack, GatePipelines.body(TextureAtlas.LOCATION_BLOCKS, slot), (pose, buffer) ->
        {
            for (int chain = 0; chain < FarChain.CHAINS; chain++)
                links(pose, buffer, iron, FarChain.path(chain, seconds, fold, seen.half(), seen.tall(), landing::height));
        });
    }

    private static void links(PoseStack.Pose pose, VertexConsumer buffer, Iron iron, List<Vector3f> path)
    {
        float left = LINK;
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
            for (; left < length; left += NEXT, link++)
                link(pose, buffer, iron, new Vector3f(from).fma(left, along), along, link % 2 == 0 ? side : up, link % 2 == 0 ? up : side, link % 2 == 0);
            left -= length;
        }
    }

    /** A flat link is plated over its eyes either side of a stud, as a mooring's is to be walked, and an upright one is an open ring. Both rust at their ends. */
    private static void link(PoseStack.Pose pose, VertexConsumer buffer, Iron iron, Vector3f at, Vector3f along, Vector3f side, Vector3f up, boolean flat)
    {
        var axes = new Vector3f[] { along, side, up };
        float off = at.length();
        if (off > BAR_FROM)
        {
            bar(pose, buffer, iron.iron, at, axes, LINK, WIDE * 0.85F, THIN, IRON);
            return;
        }
        for (int end = -1; end <= 1; end += 2)
        {
            bar(pose, buffer, iron.iron, new Vector3f(at).fma(end * (WIDE - RIM), side), axes, LINK - RIM, RIM, THIN, IRON);
            if (off < SIDES_FROM)
                bar(pose, buffer, iron.rust, new Vector3f(at).fma(end * (LINK - RIM), along), axes, RIM, WIDE - RIM, THIN * 0.96F, WORN);
            if (flat)
                bar(pose, buffer, iron.plate, new Vector3f(at).fma(end * LINK * 0.45F, along), axes, LINK * 0.45F - RIM, WIDE - RIM, PLATE, WORN);
        }
        if (flat)
            bar(pose, buffer, iron.iron, at, axes, RIM, WIDE - RIM, THIN * 0.96F, IRON);
    }

    private static void bar(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite iron, Vector3f middle, Vector3f[] axes, float long_, float wide, float high, int rgb)
    {
        float[] halves = { long_, wide, high };
        for (int axis = 0; axis < 3; axis++)
        {
            var one = axes[(axis + 1) % 3];
            var other = axes[(axis + 2) % 3];
            float oneHalf = halves[(axis + 1) % 3], otherHalf = halves[(axis + 2) % 3];
            for (int sign = -1; sign <= 1; sign += 2)
                for (int corner = 0; corner < 4; corner++)
                {
                    float first = corner == 1 || corner == 2 ? 1 : -1, second = corner >= 2 ? 1 : -1;
                    var at = new Vector3f(middle).fma(sign * halves[axis], axes[axis]).fma((sign > 0 ? first : second) * oneHalf, one)
                            .fma((sign > 0 ? second : first) * otherHalf, other);
                    buffer.addVertex(pose, at.x, at.y, at.z).setColor(0xFF000000 | rgb)
                            .setUv(iron.getU(0.5F + 0.5F * first * Math.min(1, oneHalf * 2)), iron.getV(0.5F + 0.5F * second * Math.min(1, otherHalf * 2)))
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                            .setNormal(pose, sign * axes[axis].x, sign * axes[axis].y, sign * axes[axis].z);
                }
        }
    }

    /** The light it leaves comes out on this side of it, so it is drawn in the world like anything else. */
    static void lights(Door door, SubmitNodeCollector collector, CameraRenderState camera, float partial)
    {
        var leaving = door.leaving;
        var level = Minecraft.getInstance().level;
        if (leaving == null || level == null)
            return;
        float seconds = door.leftFor(partial);
        for (int shard = 0; shard < leaving.shards(); shard++)
        {
            float along = DriftingLight.along(shard, seconds), size = along <= 0 || along >= 1 ? 0 : DriftingLight.size(along);
            if (size > 0.01F)
                light(leaving.at(shard, along).subtract(camera.pos), (float) Math.atan2(leaving.out().x, leaving.out().z), shard, size, seconds, collector);
        }
    }

    private static void light(Vec3 at, float facing, int shard, float size, float seconds, SubmitNodeCollector collector)
    {
        var poseStack = new PoseStack();
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
                GlowDraw.softDot(buffer, pose, at.toVector3f(), GLOW_WIDE * size, GLOW, GLOW_ALPHA * size));
        poseStack.translate(at.x, at.y, at.z);
        poseStack.rotate(Axis.YP, facing + (float) Math.sin(seconds * 0.6F + shard * 1.9F) * TURNS);
        poseStack.rotate(Axis.ZP, (float) Math.sin(seconds * 0.8F + shard * 2.1F) * LEANS);
        poseStack.scale(SHARD * size, SHARD * size, SHARD * size);
        var state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, new ItemStack(HaulContent.FIRSTLIGHT), ItemDisplayContext.NONE, Minecraft.getInstance().level,
                null, shard);
        state.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }
}
