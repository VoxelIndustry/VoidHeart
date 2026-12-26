package net.voxelindustry.voidheart.client.shroud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.shroud.InkTug;

/**
 * Held Wraith Ink gives off motes that drift from the hand toward the nearest shroud gate. Only its holder sees them.
 */
public final class InkTugClient
{
    /** Where the motes leave from, seen from the eye: to the side, down and ahead. */
    private static final double HAND_SIDE = 0.3, HAND_DOWN = 0.25, HAND_AHEAD = 0.8;
    private static final double SPEED = 0.09;
    private static final double SPEED_SPREAD = 0.05;
    private static final double SCATTER = 0.08;

    private static volatile BlockPos toward;

    private InkTugClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(InkTug.Pull.TYPE, (payload, context) -> toward = payload.toward().orElse(null));
        ClientTickEvents.END_CLIENT_TICK.register(InkTugClient::tick);
    }

    /** @return where the held ink drifts, or null, for game tests */
    public static BlockPos toward()
    {
        var player = Minecraft.getInstance().player;
        return toward != null && player != null && (InkTug.isInk(player.getMainHandItem()) || InkTug.isInk(player.getOffhandItem())) ? toward : null;
    }

    private static void tick(Minecraft minecraft)
    {
        if (minecraft.level == null)
        {
            toward = null;
            return;
        }
        var target = toward();
        if (target == null || minecraft.isPaused())
            return;

        var player = minecraft.player;
        var arm = InkTug.isInk(player.getMainHandItem()) ? player.getMainArm() : player.getMainArm().getOpposite();
        var look = player.getViewVector(1);
        var right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        var hand = player.getEyePosition().add(right.scale(HAND_SIDE * (arm == HumanoidArm.RIGHT ? 1 : -1))).add(0, -HAND_DOWN, 0)
                .add(look.scale(HAND_AHEAD));
        var way = Vec3.atCenterOf(target).subtract(hand);
        if (way.lengthSqr() < 1)
            return;

        var random = minecraft.level.getRandom();
        var motion = way.normalize().scale(SPEED + random.nextDouble() * SPEED_SPREAD);
        minecraft.level.addParticle(VoidHeart.SHROUD_MOTE_PARTICLE, hand.x + (random.nextDouble() - 0.5) * SCATTER,
                hand.y + (random.nextDouble() - 0.5) * SCATTER, hand.z + (random.nextDouble() - 0.5) * SCATTER, motion.x, motion.y, motion.z);
    }
}
