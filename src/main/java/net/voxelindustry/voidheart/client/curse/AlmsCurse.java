package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.curse.AlmsSite;
import net.voxelindustry.voidheart.common.curse.PsalmSite;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A copy of the best thing the player carries lies on the ground a few steps ahead, bobbing and turning as a dropped item does. Come within reach of it
 * and a clawed hand bursts out of the ground under it, closes on it and drags it under in a spray of the ground. Only this client sees any of it.
 */
public final class AlmsCurse extends ClientCurse
{
    public static final double REACH       = 2;
    public static final int    RISE_TICKS  = 4;
    public static final int    CLOSE_TICKS = 2;
    public static final int    DRAG_TICKS  = 6;
    public static final int    GRAB_TICKS  = RISE_TICKS + CLOSE_TICKS + DRAG_TICKS;

    private static final int    GONE_AFTER  = 20;
    private static final float  BOB         = 0.1F;
    private static final float  ITEM_LIFT   = 0.1F;
    private static final float  SPIN_SPEED  = 1 / 20F;
    private static final float  HAND_SCALE  = 1.15F;
    private static final double RISE_FROM   = -1.3;
    private static final double SINK_TO     = -1.6;
    // How far under the item the wrist stops, so the fingers close round it
    private static final double WRIST_UNDER = 0.36;
    private static final int    BURST_BITS  = 14;
    private static final int    SINK_BITS   = 12;

    private static final float PALM_HALF_X   = 0.19F;
    private static final float PALM_HALF_Z   = 0.08F;
    private static final float PALM_HEIGHT   = 0.3F;
    private static final float ARM_HALF_X    = 0.13F;
    private static final float ARM_HALF_Z    = 0.11F;
    private static final float ARM_LENGTH    = 1.1F;
    private static final float FINGER_HALF   = 0.04F;
    private static final float[] FINGER_X     = { -0.14F, -0.047F, 0.047F, 0.14F };
    private static final float[] FINGER_FIRST = { 0.2F, 0.24F, 0.23F, 0.18F };
    private static final float FINGER_SECOND = 0.16F;
    private static final float CLAW_LENGTH   = 0.13F;
    private static final float CLAW_HALF     = 0.022F;
    private static final float SPREAD_OPEN   = 16;
    private static final float SPREAD_SHUT   = 4;
    private static final float CURL_OPEN     = 8;
    private static final float CURL_SHUT     = 55;
    private static final float CLAW_HOOK     = 30;
    private static final float THUMB_OPEN    = -55;
    private static final float THUMB_SHUT    = -15;

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_alms.png");
    private static final RenderType TYPE    = RenderTypes.entitySolid(TEXTURE);
    // Swatches on the sheet, by their top left pixel
    private static final int[] FLESH = { 0, 0 };
    private static final int[] LIT   = { 4, 0 };
    private static final int[] DARK  = { 8, 0 };
    private static final int[] BONE  = { 12, 0 };
    private static final int[] KNUCKLE = { 0, 4 };

    private AlmsSite.@Nullable Spot spot;
    private ItemStack bait = ItemStack.EMPTY;
    private final ItemStackRenderState item = new ItemStackRenderState();
    private float bobOffset;
    private int   grabbedAt = -1;
    private int   handsDrawn;
    private float caughtY;
    private float facing;

    public AlmsCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    public AlmsSite.@Nullable Spot spot()
    {
        return spot;
    }

    public ItemStack bait()
    {
        return bait;
    }

    public boolean grabbed()
    {
        return grabbedAt >= 0;
    }

    /**
     * Frames the hand was drawn on, for tests.
     */
    public int handsDrawn()
    {
        return handsDrawn;
    }

    /**
     * Ticks since the hand came up, for tests.
     */
    public int sinceGrabbed()
    {
        return grabbedAt < 0 ? 0 : age - grabbedAt;
    }

    /**
     * Where the bait lies, or is held, at its middle.
     */
    public double baitY(float partialTicks)
    {
        return spot == null ? 0 : itemY(age - 1 + partialTicks);
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        var level = player.level();
        if (age == 0)
        {
            bait = mostWorth(player);
            spot = bait.isEmpty() ? null : AlmsSite.find(PsalmSite.terrainOf(level), player.getX(), player.getY(), player.getZ(), player.getYRot(), seed);
            if (spot == null)
            {
                settle();
                return;
            }
            bobOffset = random.nextFloat() * Mth.TWO_PI;
        }
        if (spot == null)
            return;

        if (grabbedAt < 0)
        {
            double away = Math.hypot(player.getX() - spot.centerX(), player.getZ() - spot.centerZ());
            // Passing over it high up doesn't reach it
            if (away <= REACH && Math.abs(player.getY() - spot.y()) <= REACH)
            {
                // Where it bobbed when caught, read before the grab starts so it is still the bobbing height
                caughtY = (float) itemY(age);
                grabbedAt = age;
                // The hand rises facing whoever came for it
                facing = (float) Math.toDegrees(Math.atan2(player.getX() - spot.centerX(), player.getZ() - spot.centerZ()));
                burst(level, BURST_BITS, 0.32);
                play(minecraft, SoundEvents.MUD_BREAK, 1, 0.7F);
                play(minecraft, SoundEvents.SLIME_SQUISH, 0.9F, 0.5F);
            }
            return;
        }
        int since = age - grabbedAt;
        if (since == RISE_TICKS + CLOSE_TICKS)
            play(minecraft, SoundEvents.HONEY_BLOCK_SLIDE, 1, 0.6F);
        if (since == GRAB_TICKS)
        {
            burst(level, SINK_BITS, 0.18);
            play(minecraft, SoundEvents.SLIME_SQUISH, 0.7F, 0.4F);
        }
        if (since >= GRAB_TICKS + GONE_AFTER)
            settle();
    }

    private static ItemStack mostWorth(LocalPlayer player)
    {
        var inventory = player.getInventory();
        ItemStack best = ItemStack.EMPTY;
        int bestWorth = Integer.MIN_VALUE;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty())
                continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            int worth = AlmsSite.worth(id.getNamespace(), id.getPath(), stack.getRarity().ordinal(), stack.isEnchanted(), stack.getCount());
            if (worth > bestWorth)
            {
                best = stack;
                bestWorth = worth;
            }
        }
        return best.copy();
    }

    private void burst(Level level, int bits, double speed)
    {
        var floor = level.getBlockState(new BlockPos(spot.x(), spot.y() - 1, spot.z()));
        if (floor.isAir())
            return;
        var particle = new BlockParticleOption(ParticleTypes.BLOCK, floor);
        for (int bit = 0; bit < bits; bit++)
        {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double out = random.nextDouble() * speed;
            level.addParticle(particle, spot.centerX() + Math.cos(angle) * 0.2, spot.y() + 0.05, spot.centerZ() + Math.sin(angle) * 0.2,
                    Math.cos(angle) * out, speed + random.nextDouble() * speed, Math.sin(angle) * out);
        }
    }

    private void play(Minecraft minecraft, SoundEvent sound, float volume, float pitch)
    {
        minecraft.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE, volume, pitch, random, spot.centerX(), spot.y(), spot.centerZ()));
    }

    /**
     * The height of the bait's middle: bobbing on the ground, then held still once caught and carried down with the hand.
     */
    private double itemY(float time)
    {
        if (grabbedAt < 0 || time < grabbedAt)
            return spot.y() + ITEM_LIFT + BOB + Mth.sin(time / 10 + bobOffset) * BOB;
        // Held where it was caught while the hand rises to it, then carried down
        return caughtY + handOffset(Math.max(time - grabbedAt, RISE_TICKS)) - handOffset(RISE_TICKS);
    }

    /**
     * How high the wrist stands over where it stops to catch the bait: rising out of the ground, still while closing, then sinking back under.
     */
    private static double handOffset(float since)
    {
        if (since < RISE_TICKS)
        {
            float rise = since / RISE_TICKS;
            return RISE_FROM * (1 - rise) * (1 - rise);
        }
        if (since < RISE_TICKS + CLOSE_TICKS)
            return 0;
        float sink = Math.min(1, (since - RISE_TICKS - CLOSE_TICKS) / DRAG_TICKS);
        return SINK_TO * sink * sink;
    }

    private static float closed(float since)
    {
        return Mth.clamp((since - RISE_TICKS) / CLOSE_TICKS, 0, 1);
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        if (spot == null || bait.isEmpty())
            return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null)
            return;
        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = age - 1 + partialTicks;
        if (grabbedAt >= 0 && time - grabbedAt > GRAB_TICKS + 1)
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        int light = LightCoordsUtil.getLightCoords(level, new BlockPos(spot.x(), spot.y(), spot.z()));

        poseStack.pushPose();
        poseStack.translate((float) (spot.centerX() - camera.x), (float) (itemY(time) - camera.y), (float) (spot.centerZ() - camera.z));
        if (grabbedAt < 0)
            poseStack.rotate(Axis.YP, time * SPIN_SPEED + bobOffset);
        else
            poseStack.rotate(Axis.YP, (float) Math.toRadians(facing));
        minecraft.getItemModelResolver().updateForTopItem(item, bait, ItemDisplayContext.GROUND, level, null, (int) seed);
        // The ground model sits on its lowest point, so lower it by half its height to hang from its middle
        poseStack.translate(0, -0.125F, 0);
        item.submit(poseStack, context.submitNodeCollector(), light, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();

        if (grabbedAt < 0)
            return;
        float since = time - grabbedAt;
        float shut = closed(since);
        double wrist = caughtY - WRIST_UNDER + handOffset(since);
        poseStack.pushPose();
        poseStack.translate((float) (spot.centerX() - camera.x), (float) (wrist - camera.y), (float) (spot.centerZ() - camera.z));
        poseStack.rotate(Axis.YP, (float) Math.toRadians(facing));
        poseStack.scale(HAND_SCALE, HAND_SCALE, HAND_SCALE);
        context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (entry, buffer) -> hand(entry, buffer, shut, light));
        handsDrawn++;
        poseStack.popPose();
    }

    /**
     * The hand from the wrist up, palm toward +z: an arm reaching down into the ground, a palm, four jointed clawed fingers fanned open then curled
     * shut over the palm's front, and a thumb.
     */
    private static void hand(PoseStack.Pose entry, VertexConsumer buffer, float shut, int light)
    {
        var pose = new PoseStack();
        pose.last().pose().set(entry.pose());
        pose.last().normal().set(entry.normal());
        box(pose, buffer, -ARM_HALF_X, -ARM_LENGTH, -ARM_HALF_Z, ARM_HALF_X, 0.01F, ARM_HALF_Z, FLESH, light);
        box(pose, buffer, -PALM_HALF_X, 0, -PALM_HALF_Z, PALM_HALF_X, PALM_HEIGHT, PALM_HALF_Z, FLESH, light);

        float spread = Mth.lerp(shut, SPREAD_OPEN, SPREAD_SHUT);
        float curl = Mth.lerp(shut, CURL_OPEN, CURL_SHUT);
        for (int finger = 0; finger < FINGER_X.length; finger++)
        {
            pose.pushPose();
            pose.translate(FINGER_X[finger], PALM_HEIGHT, 0);
            pose.rotateDegrees(Axis.ZP, -(finger - 1.5F) * spread);
            joint(pose, buffer, FINGER_FIRST[finger], curl, light);
            joint(pose, buffer, FINGER_SECOND, curl, light);
            pose.rotateDegrees(Axis.XP, CLAW_HOOK);
            box(pose, buffer, -CLAW_HALF, 0, -CLAW_HALF, CLAW_HALF, CLAW_LENGTH, CLAW_HALF, BONE, light);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(PALM_HALF_X, 0.06F, 0.02F);
        pose.rotateDegrees(Axis.ZP, Mth.lerp(shut, THUMB_OPEN, THUMB_SHUT));
        joint(pose, buffer, 0.18F, curl * 0.6F, light);
        joint(pose, buffer, 0.14F, curl * 0.6F, light);
        box(pose, buffer, -CLAW_HALF, 0, -CLAW_HALF, CLAW_HALF, CLAW_LENGTH * 0.8F, CLAW_HALF, BONE, light);
        pose.popPose();
    }

    /**
     * One knuckle bent toward the palm's front, then a segment of finger out from it, leaving the pose at its tip.
     */
    private static void joint(PoseStack pose, VertexConsumer buffer, float length, float curl, int light)
    {
        pose.rotateDegrees(Axis.XP, curl);
        box(pose, buffer, -FINGER_HALF, 0, -FINGER_HALF, FINGER_HALF, length, FINGER_HALF, KNUCKLE, light);
        pose.translate(0, length, 0);
    }

    /**
     * A box with lit flesh on top and dark under, the given swatch on its sides, each face listed counter-clockwise seen from outside.
     */
    private static void box(PoseStack pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int[] side, int light)
    {
        var entry = pose.last();
        int[] top = side == BONE ? BONE : LIT;
        int[] bottom = side == BONE ? BONE : DARK;
        // Up
        face(entry, buffer, top, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        // Down
        face(entry, buffer, bottom, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        // South, +z
        face(entry, buffer, side, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        // North, -z
        face(entry, buffer, side, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        // East, +x
        face(entry, buffer, side, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        // West, -x
        face(entry, buffer, side, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
    }

    private static void face(PoseStack.Pose entry, VertexConsumer buffer, int[] swatch, int light, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz)
    {
        float u0 = swatch[0] / 16F;
        float v0 = swatch[1] / 16F;
        float u1 = u0 + 4 / 16F;
        float v1 = v0 + 4 / 16F;
        vertex(entry, buffer, ax, ay, az, u0, v1, light, nx, ny, nz);
        vertex(entry, buffer, bx, by, bz, u1, v1, light, nx, ny, nz);
        vertex(entry, buffer, cx, cy, cz, u1, v0, light, nx, ny, nz);
        vertex(entry, buffer, dx, dy, dz, u0, v0, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float nx, float ny,
                               float nz)
    {
        buffer.addVertex(entry, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
    }
}
