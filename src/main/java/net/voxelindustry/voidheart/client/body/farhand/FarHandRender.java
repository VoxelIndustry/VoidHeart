package net.voxelindustry.voidheart.client.body.farhand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.WraithInk;

/**
 * Draws the far hands out now, each in its bearer's own skin, out of a stain of wraith ink and holding what they hold. Per hand: one quad a block face
 * under its stain and some thirty boxes of a few pixels.
 */
public final class FarHandRender
{
    private static final float STAIN = 0.42F;
    private static final float OFF_FACE = 0.004F;
    private static final double SEEN = 64;
    /** A pose's units are a sixteenth of a block, and a hand's pixels a little over one. */
    private static final float SCALE = FarHandShape.PX * 16;
    /** How much further a hand swings what it carries than it knocks with its fingers. */
    private static final float HEAVED = 2.2F;
    /** Where vanilla holds an item in a hand, from the shoulder down an arm, and how far down one the wrist is. */
    private static final float WRIST = 7;

    private FarHandRender()
    {
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        var state = context.levelState();
        double now = level.getGameTime() + (double) state.worldPartialTicks;
        var camera = state.cameraRenderState.pos;
        FarHands.out().forEach((id, hands) ->
        {
            if (!(level.getEntity(id) instanceof AbstractClientPlayer player))
                return;
            for (var hand : hands)
                if (hand.seat.at().distanceToSqr(camera) < SEEN * SEEN)
                    submit(context, player, hand, hand.seat.at().subtract(camera), now, state.worldPartialTicks);
        });
    }

    private static void submit(LevelRenderContext context, AbstractClientPlayer player, FarHands.Hand hand, Vec3 at, double now, float partialTicks)
    {
        var pose = context.poseStack();
        var collector = context.submitNodeCollector();
        var seat = hand.seat;
        float age = (float) (now - hand.born), letGo = hand.letGoFor(now);
        int light = LightCoordsUtil.getLightCoords(player.level(), seat.cell());

        pose.pushPose();
        pose.translate(at.x, at.y, at.z);

        pose.pushPose();
        var off = seat.out().getUnitVec3f();
        pose.translate(off.x() * OFF_FACE, off.y() * OFF_FACE, off.z() * OFF_FACE);
        var variant = WraithInk.variant(seat.out(), seat.at(), STAIN, STAIN);
        float spread = WraithInk.SPREAD_FULL * HandMotion.stain(age, letGo);
        float glow = letGo < 0 ? 1 - Mth.clamp((age - HandMotion.RISE) / HandMotion.RISE, 0, 1) : 0;
        var parts = seat.hung() ? java.util.List.of(new float[]{-STAIN, -STAIN, STAIN, STAIN})
                                : WraithInk.holding(player.level(), seat.out(), seat.at(), STAIN, STAIN);
        WraithInk.submit(pose, collector, seat.out(), STAIN, STAIN, variant, WraithInk.color(spread, 0, glow, WraithInk.Mode.MARK), light, parts);
        pose.popPose();

        float out = HandMotion.out(age, letGo);
        if (out > 0)
        {
            var touch = hand.touching(now).subtract(seat.at()).toVector3f();
            var away = hand.full ? HandPose.holding(seat.out(), touch) : HandPose.touching(seat.out(), touch);
            boolean right = FarHands.rightArm(player, hand.off);
            var swing = player.getCurrentSwing();
            boolean swings = swing != null && swing.hand() == (hand.off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            float bend = away.bend() + (swings ? HandMotion.knock(player.getSwingAnimation(partialTicks)) * (hand.full ? HEAVED : 1) : 0);
            float length = away.length() / FarHandShape.PX;
            float sunk = (1 - out) * (length + HandPose.HAND / FarHandShape.PX);
            var shape = FarHandShape.of(right, player.getSkin().model() == PlayerModelType.SLIM);

            pose.mulPose(away.turn());
            pose.scale(SCALE, SCALE, SCALE);
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(player.getSkin().body().texturePath()), (last, buffer) ->
            {
                var stack = new PoseStack();
                stack.last().pose().set(last.pose());
                stack.last().normal().set(last.normal());
                shape.draw(stack, buffer, light, length, sunk, bend, hand.full ? 1 : 0);
            });
            if (hand.full && length > sunk)
            {
                pose.translate(0, (length - sunk) / 16, 0);
                pose.rotate(Axis.XP, bend);
                // From the space of this hand to that of vanilla's arm, whose front is the other way
                pose.rotateDegrees(Axis.YP, 180);
                pose.translate(0, -WRIST / 16, 0);
                pose.rotateDegrees(Axis.XP, -90);
                pose.rotateDegrees(Axis.YP, 180);
                pose.translate((right ? 1 : -1) / 16F, 2 / 16F, -10 / 16F);
                hand.held.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            }
        }
        pose.popPose();
    }
}
