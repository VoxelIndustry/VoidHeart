package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import net.voxelindustry.voidheart.common.content.glebe.Lids;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The eyes of a garden where several lineages show Teeming: in what each ripe plant bears, looking out of whichever side of it faces who it watches. Each is
 * worked out on this client alone ({@link LidWatch}), two quads at most, and only for the nearest plants; those further off show nothing, as shut ones hardly would.
 */
public final class LidRender
{
    /** How near a plant is drawn an eye, in blocks, and how many are at most. */
    private static final int    REACH   = 24;
    private static final int    MOST    = 200;
    /** How near someone has to come for one to open, and how far off they are let go again. */
    private static final double WATCHES = 12, LETS_GO = 14;
    /** How often the plants near are looked for again, in ticks. */
    private static final int    LOOKS_EVERY = 10;
    /** How near an eye someone's gaze passes to be staring at it, and how much further off for each block between them. */
    private static final double STARE = 0.17, STARE_WIDENS = 0.008;
    /** How much more another side has to face them before it is looked out of instead. */
    private static final float  KEEPS = 0.2F;

    private static final RenderType TYPE  = RenderTypes.entityCutoutCull(Identifier.fromNamespaceAndPath(MODID, "textures/entity/glebe_lids.png"));
    private static final float      WIDE  = 32, HIGH = 16;
    /** Where the lids' rows of the sheet start, then the eyes', for one 4 pixels high; one of 3 has the rows under them. */
    private static final int        LIDS  = 0, EYES = 8;

    // How bright a side is by the way it faces, as blocks are
    private static final float SHADE_X    = 0.6F;
    private static final float SHADE_Z    = 0.8F;
    private static final float SHADE_DOWN = 0.5F;

    private static final class Eye
    {
        final BlockPos         pos;
        final BlockState       state;
        final @Nullable LidSeat seat;
        /** How its plant bowed as it was found. */
        final @Nullable Leaning leaning;
        final LidWatch         watch;
        final Vec3             middle;
        boolean                watching;
        LidSeat.@Nullable Spot spot;
        int                    light;

        Eye(BlockPos pos, BlockState state, @Nullable LidSeat seat, @Nullable Leaning leaning)
        {
            this.leaning = leaning;
            this.pos = pos;
            this.state = state;
            this.seat = seat;
            watch = new LidWatch(Mth.getSeed(pos));
            middle = seat == null ? Vec3.atCenterOf(pos) : new Vec3(seat.middle()).scale(1D / GlebeLids.PIXELS).add(pos.getX(), pos.getY(), pos.getZ());
        }
    }

    private static final Long2ObjectOpenHashMap<Eye> EYES_NEAR = new Long2ObjectOpenHashMap<>();
    private static @Nullable ClientLevel             in;

    private LidRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(LidRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            if (client.level != in)
            {
                in = client.level;
                EYES_NEAR.clear();
            }
            if (client.level == null || client.isPaused())
                return;
            var camera = client.getCameraEntity();
            if (camera == null)
                return;
            if (client.level.getGameTime() % LOOKS_EVERY == 0)
                look(client, client.level, camera.blockPosition());
            for (var eye : EYES_NEAR.values())
                tick(client, client.level, eye);
        });
    }

    /** How many rows of its eye the plant at a place shows, none when it is shut, or -1 when none is drawn there, for game tests. */
    public static int rows(BlockPos pos)
    {
        var eye = EYES_NEAR.get(pos.asLong());
        return eye == null || eye.spot == null ? -1 : eye.watch.rows(eye.spot.pixels());
    }

    /** Where the plant at a place has its eye, or null for one with none, for game tests. */
    public static @Nullable Vec3 at(BlockPos pos)
    {
        var eye = EYES_NEAR.get(pos.asLong());
        return eye == null || eye.seat == null ? null : eye.middle;
    }

    /** Finds the nearest plants to have eyes, those already watching left as they are. */
    private static void look(Minecraft client, ClientLevel level, BlockPos near)
    {
        var found = new ArrayList<BlockPos>();
        ShownTempers.opening(near, REACH, at ->
        {
            if (GlebeLids.ripe(level.getBlockState(at)))
                found.add(at.immutable());
        });
        if (found.size() > MOST)
        {
            found.sort(Comparator.comparingDouble(at -> at.distSqr(near)));
            found.subList(MOST, found.size()).clear();
        }
        var kept = new Long2ObjectOpenHashMap<Eye>(found.size());
        for (var at : found)
        {
            var state = level.getBlockState(at);
            var eye = EYES_NEAR.get(at.asLong());
            var leaning = ShownLeaning.at(level, at);
            if (eye == null || eye.state != state || !Objects.equals(eye.leaning, leaning))
                eye = new Eye(at, state, client.getModelManager().getBlockStateModelSet().get(state) instanceof GlebeCellModel model ? model.seat(level, at, state) : null,
                        leaning);
            kept.put(at.asLong(), eye);
        }
        EYES_NEAR.clear();
        EYES_NEAR.putAll(kept);
    }

    private static void tick(Minecraft client, ClientLevel level, Eye eye)
    {
        if (eye.seat == null)
            return;
        double reach = eye.watching ? LETS_GO : WATCHES;
        var watched = level.getNearestPlayer(eye.middle.x, eye.middle.y, eye.middle.z, reach, entity -> !entity.isSpectator());
        eye.watching = watched != null;
        Entity seenFrom = watched == null ? client.getCameraEntity() : watched;
        if (seenFrom == null)
            return;
        var to = seenFrom.getEyePosition().subtract(eye.middle);
        var way = to.normalize().toVector3f();
        int facing = eye.seat.facing(way, eye.watch.side(), KEEPS);
        if (facing < 0)
            return;
        var spot = eye.seat.spot(facing, new Vector3f(way).negate());
        float out = Math.max(0.05F, way.dot(spot.out()));
        eye.watch.tick(watched != null, watched != null && stares(watched, eye.middle), facing, way.dot(spot.across()) / out, way.dot(spot.up()) / out);
        // While it still looks out of another side, that is the one drawn
        eye.spot = eye.watch.side() == facing ? spot : eye.seat.spot(eye.watch.side(), new Vector3f(way).negate());
        var lit = eye.state.is(GlebeContent.GLEBE_ROOT) ? eye.pos.above() : eye.pos;
        eye.light = GlebeCellBlock.yieldOf(eye.state) == Allele.GLOW ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, lit);
    }

    private static boolean stares(Player player, Vec3 at)
    {
        var to = at.subtract(player.getEyePosition());
        var gaze = player.getViewVector(1);
        double along = to.dot(gaze);
        return along > 0 && to.subtract(gaze.scale(along)).length() < STARE + along * STARE_WIDENS;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        if (EYES_NEAR.isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var shown = EYES_NEAR.values().stream().filter(eye -> eye.spot != null).toList();
        if (!shown.isEmpty())
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) -> shown.forEach(eye -> draw(pose, buffer, eye, camera)));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Eye eye, Vec3 camera)
    {
        var spot = eye.spot;
        int pixels = spot.pixels();
        int row = pixels == 4 ? 0 : 4;
        float shade = eye.light == LightCoordsUtil.FULL_BRIGHT ? 1 : shade(spot.out());
        // The lid and the eye never share a pixel, so both lie as near what they are on
        quad(pose, buffer, eye, spot, camera, eye.watch.rows(pixels) * 4, LIDS + row, ARGB.scaleRGB(GlebeLids.marks(eye.state), shade));
        int picture = eye.watch.picture(pixels);
        if (picture >= 0)
            quad(pose, buffer, eye, spot, camera, picture * 4, EYES + row, ARGB.scaleRGB(0xFFFFFFFF, shade));
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Eye eye, LidSeat.Spot spot, Vec3 camera, int u, int v, int color)
    {
        for (int i = 0; i < 4; i++)
        {
            var corner = spot.corner(i, GlebeLids.OFF).div(GlebeLids.PIXELS);
            buffer.addVertex(pose, (float) (eye.pos.getX() - camera.x) + corner.x, (float) (eye.pos.getY() - camera.y) + corner.y, (float) (eye.pos.getZ() - camera.z) + corner.z)
                    .setColor(color)
                    .setUv((u + (i >= 2 ? spot.pixels() : 0)) / WIDE, (v + (i == 1 || i == 2 ? spot.pixels() : 0)) / HIGH)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(eye.light)
                    .setNormal(pose, 0, 1, 0);
        }
    }

    private static float shade(Vector3f out)
    {
        return out.x * out.x * SHADE_X + out.z * out.z * SHADE_Z + out.y * out.y * (out.y < 0 ? SHADE_DOWN : 1);
    }
}
