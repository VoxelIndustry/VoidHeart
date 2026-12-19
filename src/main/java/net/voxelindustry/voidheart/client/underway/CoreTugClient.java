package net.voxelindustry.voidheart.client.underway;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.atelier.CoreTug;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Vector3f;

/**
 * Draws a held Kernacian Core's pull as a faint violet thread drifting off it toward the locks of those who made it, and hums, louder and higher the
 * nearer they are. The server says where it pulls; nothing here says how far, as no number shows.
 * <p>
 * Drawn through {@link VoidHeartRenderTypes#GLOW}: additive with no depth writes, so where the thread crosses itself it only brightens, in any order. It
 * floats in the air by the hand, sharing no surface. About forty quads a frame, rebuilt each frame from the hand and the time.
 */
public final class CoreTugClient
{
    /** Violet, as the core glows. */
    private static final int COLOUR = 0xA77BFF;
    private static final int SEGMENTS = 24;
    /** How far the thread reaches from the hand, in blocks, close to the locks and far from them. */
    private static final float LENGTH_NEAR = 7F, LENGTH_FAR = 4.5F;
    private static final float WIDTH = 0.05F;
    private static final int ALPHA_NEAR = 230, ALPHA_FAR = 120;
    private static final float SWAY = 0.12F;
    private static final float SWAY_SPEED = 0.09F;
    /** Past this many blocks the pull is as faint as it gets. */
    private static final double FARTHEST = 640;
    private static final float HUM_NEAR = 0.45F, HUM_FAR = 0.06F;
    private static final float PITCH_NEAR = 1.15F, PITCH_FAR = 0.7F;
    /** Where the held core sits seen from the eye in first person: to the side, down and ahead. */
    private static final double HAND_SIDE = 0.26, HAND_DOWN = 0.2, HAND_AHEAD = 0.6;

    private static volatile BlockPos toward;
    private static Hum hum;

    private CoreTugClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(CoreTug.Pull.TYPE, (payload, context) -> toward = payload.toward().orElse(null));
        LevelRenderEvents.COLLECT_SUBMITS.register(CoreTugClient::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(CoreTugClient::tick);
    }

    /** @return where the held core pulls, or null, for game tests */
    public static BlockPos toward()
    {
        return pulling(Minecraft.getInstance()) ? toward : null;
    }

    private static boolean pulling(Minecraft minecraft)
    {
        var player = minecraft.player;
        return toward != null && player != null && (CoreTug.isCore(player.getMainHandItem()) || CoreTug.isCore(player.getOffhandItem()));
    }

    /** @return how near the pull's end is, from 0 far off to 1 at it */
    private static float nearness(Vec3 from, BlockPos to)
    {
        return (float) Mth.clamp(1 - from.distanceTo(Vec3.atCenterOf(to)) / FARTHEST, 0, 1);
    }

    private static void tick(Minecraft minecraft)
    {
        if (minecraft.level == null)
        {
            toward = null;
            return;
        }
        // The engine drops every sound when it reloads or the player changes level, so a hum it no longer plays is begun again
        if (pulling(minecraft) && (hum == null || hum.isStopped() || !minecraft.getSoundManager().isActive(hum)))
        {
            if (hum != null)
                minecraft.getSoundManager().stop(hum);
            hum = new Hum(minecraft.level.getRandom());
            minecraft.getSoundManager().play(hum);
        }
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        if (!pulling(minecraft))
            return;
        var player = minecraft.player;
        var target = toward;
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = context.levelState().cameraRenderState.pos;

        boolean mainHand = CoreTug.isCore(player.getMainHandItem());
        var arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        var look = player.getViewVector(partial);
        var right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 hand;
        if (minecraft.options.getCameraType().isFirstPerson())
            hand = camera.add(right.scale(HAND_SIDE * side)).add(0, -HAND_DOWN, 0).add(look.scale(HAND_AHEAD));
        else
            hand = player.getPosition(partial).add(0, player.getBbHeight() * 0.45, 0).add(right.scale(0.4 * side)).add(look.scale(0.3));

        float near = nearness(hand, target);
        var way = Vec3.atCenterOf(target).subtract(hand);
        if (way.lengthSqr() < 1.0E-4)
            return;
        way = way.normalize();
        float length = Mth.lerp(near, LENGTH_FAR, LENGTH_NEAR);
        int alpha = (int) Mth.lerp(near, ALPHA_FAR, ALPHA_NEAR);
        float time = player.tickCount + partial;

        var relative = hand.subtract(camera);
        var direction = way;
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(relative.x, relative.y, relative.z);
        context.submitNodeCollector().submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW,
                (pose, buffer) -> thread(pose, buffer, direction, relative, length, alpha, time));
        poseStack.popPose();
    }

    /** A ribbon facing the camera from the hand along the pull, swaying a little, widest and brightest a short way out, thinning to nothing at its end. */
    private static void thread(PoseStack.Pose pose, VertexConsumer buffer, Vec3 way, Vec3 origin, float length, int alpha, float time)
    {
        var up = Math.abs(way.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        var across = way.cross(up).normalize();
        var lift = across.cross(way).normalize();
        Vec3[] points = new Vec3[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++)
        {
            float along = (float) i / SEGMENTS;
            // The sway grows from the hand outward, as a thread held at one end drifts
            float drift = SWAY * along * along;
            double wave = Mth.sin(time * SWAY_SPEED + along * 5) * drift;
            double rise = Mth.cos(time * SWAY_SPEED * 0.7F + along * 4) * drift * 0.6;
            points[i] = way.scale(along * length).add(across.scale(wave)).add(lift.scale(rise));
        }
        for (int i = 0; i < SEGMENTS; i++)
        {
            var a = points[i];
            var b = points[i + 1];
            float t0 = (float) i / SEGMENTS, t1 = (float) (i + 1) / SEGMENTS;
            var sideA = width(a, b, origin, t0);
            var sideB = width(a, b, origin, t1);
            int colourA = ARGB.color((int) (alpha * fade(t0)), ARGB.red(COLOUR), ARGB.green(COLOUR), ARGB.blue(COLOUR));
            int colourB = ARGB.color((int) (alpha * fade(t1)), ARGB.red(COLOUR), ARGB.green(COLOUR), ARGB.blue(COLOUR));
            buffer.addVertex(pose, (float) (a.x - sideA.x), (float) (a.y - sideA.y), (float) (a.z - sideA.z)).setColor(colourA);
            buffer.addVertex(pose, (float) (b.x - sideB.x), (float) (b.y - sideB.y), (float) (b.z - sideB.z)).setColor(colourB);
            buffer.addVertex(pose, (float) (b.x + sideB.x), (float) (b.y + sideB.y), (float) (b.z + sideB.z)).setColor(colourB);
            buffer.addVertex(pose, (float) (a.x + sideA.x), (float) (a.y + sideA.y), (float) (a.z + sideA.z)).setColor(colourA);
        }
    }

    /** @return half the ribbon's width at a point, square to both the thread and the way to the camera */
    private static Vector3f width(Vec3 a, Vec3 b, Vec3 origin, float along)
    {
        var toCamera = origin.add(a).scale(-1);
        var side = b.subtract(a).cross(toCamera);
        if (side.lengthSqr() < 1.0E-8)
            side = new Vec3(0, 1, 0);
        float half = WIDTH * (1 - along * 0.85F);
        var normal = side.normalize().scale(half);
        return new Vector3f((float) normal.x, (float) normal.y, (float) normal.z);
    }

    /** @return the thread's brightness along it: rising from the hand over its first tenth, then fading to nothing at its end */
    private static float fade(float along)
    {
        return along < 0.1F ? along / 0.1F : 1 - (along - 0.1F) / 0.9F;
    }

    /** The hum of a held core, following the player, its loudness and pitch eased toward how near the pull's end is. */
    private static final class Hum extends AbstractTickableSoundInstance
    {
        Hum(RandomSource random)
        {
            super(VoidHeartSounds.KERNACIAN_CORE_TUG, SoundSource.PLAYERS, random);
            looping = true;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = 0;
        }

        @Override
        public void tick()
        {
            var minecraft = Minecraft.getInstance();
            if (!pulling(minecraft))
            {
                volume = Math.max(0, volume - 0.03F);
                if (volume <= 0)
                    stop();
                return;
            }
            float near = nearness(minecraft.player.position(), toward);
            volume += (Mth.lerp(near, HUM_FAR, HUM_NEAR) - volume) * 0.1F;
            pitch = Mth.lerp(near, PITCH_FAR, PITCH_NEAR);
        }

        @Override
        public boolean canStartSilent()
        {
            return true;
        }
    }
}
