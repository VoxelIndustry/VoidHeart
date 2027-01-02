package net.voxelindustry.voidheart.client.render.conquest.muster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.PlacementPrediction;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.BlockQuads;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterRanks;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchBlock;
import net.voxelindustry.voidheart.common.content.conquest.muster.RoadSight;
import net.voxelindustry.voidheart.common.content.conquest.muster.WaymarkBlock;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What whoever holds a waymark sees of the roads near them, as chevrons walking along the ground, rose where a squad couldn't pass, and where the one in their
 * hand would lie. Holding a perch shows where its ranks would stand instead. Blended over the ground without writing depth, so nothing flickers.
 */
final class RoadRender
{
    /** Chevrons a block, how fast they walk in blocks a tick, how far over the ground they lie, and how long and thick their arms are. */
    private static final float APART = 1.5F, WALKS = 0.04F, OVER = 0.07F, ARM = 0.34F, THICK = 0.09F;
    private static final int   NEW = 0xE68CF06A, LAID = 0x96C9A060, BLOCKED = 0xE6EF8A98, GHOST_ALPHA = 150;
    /** How long before its end a road's chevrons fade, in blocks, and how wide a cross marks where it stops. */
    private static final float FADES = 1, CROSS = 0.45F;
    /** The corner marks of a place in the ranks: half its width, and how long each arm is. */
    private static final float PLACE = 0.45F, CORNER = 0.22F;

    private static RoadSight sight = RoadSight.NONE;

    private RoadRender()
    {
    }

    static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(RoadSight.TYPE, (told, context) -> sight = told);
        ClientPlayConnectionEvents.DISCONNECT.register((listener, minecraft) -> sight = RoadSight.NONE);
        LevelRenderEvents.COLLECT_SUBMITS.register(RoadRender::collectSubmits);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || player.isSpectator())
            return;
        if (player.isHolding(MusterContent.WAYMARK.asItem()))
            roads(context, level, minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        else if (player.isHolding(MusterContent.PERCH.asItem()) && placed(player, level, minecraft.hitResult) instanceof PlacementPrediction.Placed placed)
            ranks(context, level, placed.pos(), placed.state());
    }

    // Roads -----------------------------------------------------------------------------------------------------------

    private static void roads(LevelRenderContext context, Level level, float partialTicks)
    {
        var shown = sight;
        var camera = context.levelState().cameraRenderState.pos;
        float walked = GameClock.looping(level.getGameTime(), partialTicks, Math.round(APART / WALKS * 40)) * WALKS % APART;
        if (!shown.legs().isEmpty())
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                for (var leg : shown.legs())
                    leg(pose, buffer, camera, leg, walked);
            });
        shown.set().ifPresent(set -> shown.last().ifPresentOrElse(last -> ghost(context, level, set, MusterContent.WAYMARK.defaultBlockState()
                .setValue(WaymarkBlock.POINTS, WaymarkBlock.toward(last, set))), () -> ghost(context, level, set, MusterContent.WAYMARK.defaultBlockState())));
    }

    private static void leg(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, RoadSight.Leg leg, float walked)
    {
        var points = leg.points();
        if (points.size() < 2)
            return;
        int color = !leg.whole() ? BLOCKED : leg.laid() ? LAID : NEW;
        double length = 0;
        for (int i = 1; i < points.size(); i++)
            length += points.get(i).subtract(points.get(i - 1)).horizontalDistance();
        double passed = 0, next = walked;
        for (int i = 1; i < points.size(); i++)
        {
            var from = points.get(i - 1);
            var to = points.get(i);
            double step = to.subtract(from).horizontalDistance();
            for (; step > 0 && next < passed + step; next += APART)
            {
                double shown = Math.min(1, Math.min(next, length - next) / FADES);
                chevron(pose, buffer, from.lerp(to, (next - passed) / step).subtract(camera), to.subtract(from), ARGB.multiplyAlpha(color, (float) Math.max(0, shown)));
            }
            passed += step;
        }
        if (!leg.whole())
            cross(pose, buffer, points.getLast().subtract(camera));
    }

    private static void chevron(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 way, int color)
    {
        var along = new Vec3(way.x, 0, way.z).normalize();
        var aside = new Vec3(-along.z, 0, along.x);
        var tip = at.add(along.scale(ARM / 2));
        for (int side = -1; side <= 1; side += 2)
            bar(pose, buffer, tip, at.subtract(along.scale(ARM / 2)).add(aside.scale(ARM * side)), along.scale(-THICK * 2), color);
    }

    private static void cross(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at)
    {
        for (int side = -1; side <= 1; side += 2)
        {
            var arm = new Vec3(CROSS, 0, CROSS * side);
            bar(pose, buffer, at.subtract(arm).add(-THICK, 0, 0), at.add(arm).add(-THICK, 0, 0), new Vec3(THICK * 2, 0, 0), BLOCKED);
        }
    }

    /** A stroke flat on the ground from one point to another, as thick as it is told. */
    private static void bar(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, Vec3 thick, int color)
    {
        for (var corner : new Vec3[] {from, to, to.add(thick), from.add(thick)})
            buffer.addVertex(pose, (float) corner.x, (float) corner.y + OVER, (float) corner.z).setColor(color);
    }

    // Setting things down ---------------------------------------------------------------------------------------------

    private static PlacementPrediction.@Nullable Placed placed(Player player, Level level, @Nullable HitResult hit)
    {
        var hand = PlacementPrediction.hand(player, stack -> stack.is(MusterContent.PERCH.asItem()));
        return hand == null || !(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK ? null : PlacementPrediction.of(player, level, hand, block);
    }

    private static void ranks(LevelRenderContext context, Level level, BlockPos pos, BlockState state)
    {
        var front = state.getValue(PerchBlock.FRONT);
        ghost(context, level, pos, state);
        ghost(context, level, pos.above(), state.setValue(PerchBlock.HALF, DoubleBlockHalf.UPPER));
        var camera = context.levelState().cameraRenderState.pos;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int place = 0; place < MusterBalance.MOST; place++)
            {
                var at = MusterRanks.at(pos, front, place);
                corners(pose, buffer, at.subtract(camera), stands(level, BlockPos.containing(at)) ? NEW : BLOCKED);
            }
        });
    }

    private static boolean stands(Level level, BlockPos pos)
    {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    private static void corners(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int color)
    {
        for (int x = -1; x <= 1; x += 2)
            for (int z = -1; z <= 1; z += 2)
            {
                var corner = at.add(x * PLACE, 0, z * PLACE);
                bar(pose, buffer, corner, corner.add(-x * CORNER, 0, 0), new Vec3(0, 0, -z * THICK), color);
                bar(pose, buffer, corner.add(0, 0, -z * THICK), corner.add(0, 0, -z * CORNER), new Vec3(-x * THICK, 0, 0), color);
            }
    }

    private static void ghost(LevelRenderContext context, Level level, BlockPos pos, BlockState state)
    {
        var quads = BlockQuads.of(state);
        var ghost = new QuadInstance();
        ghost.setColor(ARGB.color(GHOST_ALPHA, 255, 255, 255));
        ghost.setLightCoords(LightCoordsUtil.getLightCoords(level, pos));
        ghost.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
        {
            for (var quad : quads)
                buffer.putBakedQuad(pose, quad, ghost);
        });
        poseStack.popPose();
    }
}
