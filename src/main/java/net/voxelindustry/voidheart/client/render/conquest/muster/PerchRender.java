package net.voxelindustry.voidheart.client.render.conquest.muster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.daylight.Seam;
import net.voxelindustry.voidheart.client.render.conquest.daylight.SeamLight;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes.Metal;
import net.voxelindustry.voidheart.client.render.overgrowth.Lumps;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.muster.Departure;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.Musters;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchGeometry;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** What moves on a perch: the hood, lifted off a skull and hung on its hook, and the bone and lead lying at its foot. */
public class PerchRender implements BlockEntityRenderer<PerchTile, PerchRender.State>
{
    private static final List<Lumps.Face<SkullShape.Kind>> HOOD = SkullShape.hood();

    /** Where the hood's middle hangs, in blocks from the middle of the perch, how it is turned there, in degrees, and how it shrinks with nothing in it. */
    private static final float HUNG_X = (PerchGeometry.HOOK_X + 0.6F) / 16 - 0.5F, HUNG_Y = (PerchGeometry.HOOK_Y - 6.4F) / 16, HUNG_TURN = 24, HUNG_LEAN = -9, HUNG_SIZE = 0.8F;
    /** How high it is lifted before it goes aside, in blocks, how far back it tips, in degrees, and how much of the way it only goes up. */
    private static final float LIFTS = 0.5F, TIPS = 26, UP_FIRST = 0.35F;
    private static final int   LAID = 3;
    private static final float PX = 1 / 16F;

    static class State extends BlockEntityRenderState
    {
        final Matrix4f perch = new Matrix4f();
        float turned, off, daylight, age;
        double away;
        int   bones, ingots, overLight;
    }

    public PerchRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(PerchTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        if (level == null)
            return;
        stand(state, tile.front(), tile.getItem(PerchTile.BONE).getCount(), tile.getItem(PerchTile.LEAD).getCount());
        float bared = Departure.bared((float) Math.min(Departure.HOOD, GameClock.exact(level.getGameTime(), partialTicks) - tile.hoodedAt()));
        state.off = tile.hooded() ? 1 - bared : bared;
        state.daylight = SeamLight.shown(tile, tile.daylight(), GameClock.exact(level.getGameTime(), partialTicks));
        state.age = GameClock.looping(level.getGameTime(), partialTicks);
        state.away = Vec3.atCenterOf(tile.getBlockPos()).distanceTo(cameraPosition);
        state.overLight = LightCoordsUtil.getLightCoords(level, tile.getBlockPos().above());
    }

    static void stand(State state, Direction front, int bones, int leads)
    {
        state.turned = -90 * StationGeometry.turns(front);
        state.perch.translation(0.5F, 0, 0.5F).rotateY(state.turned * Mth.DEG_TO_RAD);
        state.bones = laid(bones, MusterBalance.BONES);
        state.ingots = laid(leads, MusterBalance.LEADS);
    }

    /** One lies there for each skull's worth, or what is left of one. */
    private static int laid(int count, int each)
    {
        return Math.min(LAID, Mth.positiveCeilDiv(count, each));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        draw(state, poseStack, collector);
    }

    static void draw(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        SeamLight.submit(poseStack, collector, Seam.PERCH, state.perch, Betterment.PERCH, state.daylight, state.age, state.away);
        if (state.bones + state.ingots > 0)
            collector.submitCustomGeometry(poseStack, LineBoxes.SOLID, (pose, buffer) -> stock(new LineBoxes(pose, buffer, state.lightCoords), state));

        float aside = Mth.smoothstep(Math.clamp((state.off - UP_FIRST) / (1 - UP_FIRST), 0, 1)), swung = Mth.sin(Mth.PI * state.off);
        float worn = (float) Musters.PERCHED - SkullShape.REST * PX;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.rotate(Axis.YP.rotationDegrees(state.turned));
        poseStack.translate(HUNG_X * aside, Mth.lerp(aside, worn, HUNG_Y) + swung * LIFTS, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(HUNG_TURN * aside));
        poseStack.rotate(Axis.XP.rotationDegrees(-TIPS * swung));
        poseStack.rotate(Axis.ZP.rotationDegrees(HUNG_LEAN * aside));
        float size = Mth.lerp(aside, 1, HUNG_SIZE);
        poseStack.scale(size, size, size);
        collector.submitCustomGeometry(poseStack, CommandingSkullRender.BODY, (pose, buffer) ->
        {
            for (var face : HOOD)
                CommandingSkullRender.face(pose, buffer, face, -1, state.overLight);
        });
        poseStack.popPose();
    }

    private static void stock(LineBoxes boxes, State state)
    {
        for (int i = 0; i < state.ingots; i++)
            lay(boxes, state, 1.4F + i * 0.3F, 3 + i * 3.4F, 2.4F, 1.6F, 5, 7 - i * 5, Metal.DULL_LEAD);
        for (int i = 0; i < state.bones; i++)
        {
            lay(boxes, state, 12.6F, 3 + i * 3.6F, 1, 1, 6, -14 + i * 11, Metal.BONE);
            lay(boxes, state, 12.2F, 2.6F + i * 3.6F, 1.8F, 1.4F, 1.4F, -14 + i * 11, Metal.BONE);
        }
    }

    /** Something lying on the perch's step, turned a little. */
    private static void lay(LineBoxes boxes, State state, float x, float z, float wide, float tall, float deep, float turned, Metal metal)
    {
        var at = new Matrix4f(state.perch).translate(x * PX - 0.5F, PerchGeometry.STEP * PX, z * PX - 0.5F).rotateY(turned * Mth.DEG_TO_RAD);
        boxes.box(at, 0, 0, 0, wide * PX, tall * PX, deep * PX, metal);
    }
}
