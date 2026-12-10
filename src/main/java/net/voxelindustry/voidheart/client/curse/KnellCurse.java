package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.PsalmSite;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Something walks with the player. At first it is only heard: one step more behind them each time they stop. Then its prints press into the ground beside
 * theirs, bare and too long, in step with them, until it quickens, passes them and walks on into the nearest wall, its last print on the wall itself. The
 * prints fade, oldest first. Nothing of it exists outside this class, and nobody else sees it.
 */
public final class KnellCurse extends ClientCurse
{
    /** Until then only heard, from then on seen. */
    public static final int PRINTS_AT    = 400;
    /** How long it keeps step with the player at most, and in how many prints, before it leaves them. */
    public static final int BESIDE_TICKS  = 240;
    public static final int BESIDE_PRINTS = 9;

    private static final int    STEPS_AT_MOST  = 3;
    private static final double MOVING_SPEED   = 0.06;
    private static final double STOPPED_SPEED  = 0.01;
    private static final int    MOVING_FOR     = 8;
    private static final int    STEP_DELAY     = 5;
    private static final int    STEP_DELAY_MORE = 5;
    private static final double STEP_BEHIND    = 1.6;
    private static final float  STEP_VOLUME    = 0.32F;

    // Beside the player, on their left, as far as someone walking with them
    private static final double BESIDE        = 0.75;
    private static final int    LEAVE_STRIDES = 24;
    // Quicker than the player walks: a stride every three ticks
    private static final int    LEAVE_INTERVAL = 3;
    private static final float  LEAVE_VOLUME   = 0.22F;

    private static final int PRESS_TICKS = 2;
    private static final int PRINT_LIFE  = 360;
    private static final int FADE_TICKS  = 40;
    private static final int FADE_STEPS  = 4;

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_knell.png");
    private static final RenderType TYPE    = RenderTypes.entityTranslucent(TEXTURE);
    // Each print's cell in the texture is 8 pixels by 16, the foot within rows 1 to 13
    private static final float PRINT_WIDTH  = 8 / 16F;
    private static final float PRINT_LENGTH = 12 / 16F;
    private static final float V_TOP        = 1 / 16F;
    private static final float V_BOTTOM     = 13 / 16F;
    // A tenth of a pixel over what it lies on, as vanilla lays sculk veins
    private static final float LIFT         = 1 / 160F;

    private final List<Laid>             prints  = new ArrayList<>();
    private final ArrayDeque<KnellLayout.Print> leaving = new ArrayDeque<>();

    private @Nullable Vec3 last;
    private double lastDirX, lastDirZ = 1;
    private int  movingTicks;
    private int  steps;
    private int  stepAt = -1;
    private @Nullable Vec3 stepFrom;

    private double walked;
    private boolean nextLeft = true;
    private int  besidePrints;
    private boolean left;
    private int  nextLeaveAt;

    public KnellCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    public int steps()
    {
        return steps;
    }

    public boolean leftPlayer()
    {
        return left;
    }

    public List<KnellLayout.Print> prints()
    {
        return prints.stream().map(Laid::print).toList();
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        var at = player.position();
        double dx = last == null ? 0 : at.x - last.x;
        double dz = last == null ? 0 : at.z - last.z;
        double speed = Math.sqrt(dx * dx + dz * dz);
        last = at;
        if (speed > 1.0E-4 && speed < 2)
        {
            lastDirX = dx / speed;
            lastDirZ = dz / speed;
        }

        // A step already due still sounds once the prints have begun
        answer(minecraft, player);
        if (age < PRINTS_AT)
            listen(player, speed);
        else if (!left)
            keepStep(minecraft, player, speed);
        else
            leave(minecraft);

        prints.removeIf(laid -> age - laid.at >= PRINT_LIFE + FADE_TICKS);
    }

    /**
     * Sounds the step behind the player once it is due.
     */
    private void answer(Minecraft minecraft, LocalPlayer player)
    {
        if (stepAt < 0 || age < stepAt)
            return;
        stepAt = -1;
        var ground = BlockPos.containing(stepFrom.x, stepFrom.y - 0.2, stepFrom.z);
        var sound = player.level().getBlockState(ground).getSoundType();
        minecraft.getSoundManager().play(new SimpleSoundInstance(sound.getStepSound(), SoundSource.HOSTILE, STEP_VOLUME, sound.getPitch() * 0.9F, random,
                stepFrom.x, stepFrom.y, stepFrom.z));
        steps++;
    }

    /**
     * Heard only: once the player has walked a little and stops, one more step is due behind them.
     */
    private void listen(LocalPlayer player, double speed)
    {
        if (speed > MOVING_SPEED)
            movingTicks++;
        else if (speed < STOPPED_SPEED)
        {
            if (movingTicks >= MOVING_FOR && stepAt < 0 && steps < STEPS_AT_MOST)
            {
                stepAt = age + STEP_DELAY + random.nextInt(STEP_DELAY_MORE);
                stepFrom = player.position().subtract(lastDirX * STEP_BEHIND, 0, lastDirZ * STEP_BEHIND);
            }
            movingTicks = 0;
        }
    }

    /**
     * Prints beside the player's, one for each stride they take, until it has had enough of their pace.
     */
    private void keepStep(Minecraft minecraft, LocalPlayer player, double speed)
    {
        if (speed < 2)
            walked += speed;
        if (walked >= KnellLayout.STRIDE)
        {
            walked -= KnellLayout.STRIDE;
            // Facing along lastDir, the left hand lies toward (dirZ, -dirX)
            double sideX = lastDirZ;
            double sideZ = -lastDirX;
            double offset = BESIDE + (nextLeft ? KnellLayout.SPREAD : -KnellLayout.SPREAD);
            double x = player.getX() + sideX * offset;
            double z = player.getZ() + sideZ * offset;
            var terrain = PsalmSite.terrainOf(player.level());
            int ground = PsalmSite.ground(terrain, Mth.floor(x), Mth.floor(player.getY() + 0.5), Mth.floor(z));
            if (ground != Integer.MIN_VALUE)
                lay(new KnellLayout.Print(x, ground, z, yawOf(lastDirX, lastDirZ), nextLeft, 0, 0, random.nextInt(2)));
            nextLeft = !nextLeft;
            besidePrints++;
        }

        if (besidePrints >= BESIDE_PRINTS || age >= PRINTS_AT + BESIDE_TICKS)
        {
            left = true;
            nextLeaveAt = age;
            double sideX = lastDirZ;
            double sideZ = -lastDirX;
            double fromX = player.getX() + sideX * BESIDE;
            double fromZ = player.getZ() + sideZ * BESIDE;
            var terrain = PsalmSite.terrainOf(player.level());
            leaving.addAll(KnellLayout.towardWall(terrain, fromX, fromZ, Mth.floor(player.getY() + 0.5), player.getYRot(), LEAVE_STRIDES, nextLeft, seed));
        }
    }

    /**
     * On ahead of the player, quicker than they walk, heard going.
     */
    private void leave(Minecraft minecraft)
    {
        if (leaving.isEmpty() || age < nextLeaveAt)
            return;
        nextLeaveAt = age + LEAVE_INTERVAL;
        var print = leaving.poll();
        lay(print);
        if (!print.onWall())
        {
            var ground = BlockPos.containing(print.x(), print.y() - 0.5, print.z());
            var sound = minecraft.level.getBlockState(ground).getSoundType();
            minecraft.getSoundManager().play(new SimpleSoundInstance(sound.getStepSound(), SoundSource.HOSTILE, LEAVE_VOLUME, sound.getPitch() * 0.85F, random,
                    print.x(), print.y(), print.z()));
        }
    }

    private void lay(KnellLayout.Print print)
    {
        prints.add(new Laid(print, age));
    }

    private static float yawOf(double dirX, double dirZ)
    {
        return (float) (Mth.atan2(dirZ, dirX) * Mth.RAD_TO_DEG) - 90;
    }

    /**
     * How much of the print shows, in a few flat steps: pressed in over two ticks, held, then fading out.
     */
    static float alpha(float sinceLaid)
    {
        if (sinceLaid < PRESS_TICKS)
            return 0.5F;
        float fading = sinceLaid - PRINT_LIFE;
        if (fading <= 0)
            return 1;
        int step = Mth.floor(fading / FADE_TICKS * FADE_STEPS) + 1;
        return Math.max(0, 1 - step / (float) FADE_STEPS);
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        if (prints.isEmpty() || minecraft.level == null)
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        for (var laid : prints)
        {
            float alpha = alpha(age - 1 - laid.at + partialTicks);
            if (alpha <= 0)
                continue;
            var print = laid.print;
            int color = ARGB.white(alpha);
            float u0 = print.variant() * 0.5F;
            float u1 = u0 + 0.5F;
            // The texture draws a left foot, its big toe on the texture's right; a right foot is its mirror
            float uLeft = print.left() ? u0 : u1;
            float uRight = print.left() ? u1 : u0;

            poseStack.pushPose();
            if (print.onWall())
            {
                var lightAt = BlockPos.containing(print.x() + print.wallX() * 0.5, print.y(), print.z() + print.wallZ() * 0.5);
                int light = LightCoordsUtil.getLightCoords(minecraft.level, lightAt);
                poseStack.translate((float) (print.x() + print.wallX() * LIFT - camera.x), (float) (print.y() - camera.y),
                        (float) (print.z() + print.wallZ() * LIFT - camera.z));
                context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (entry, buffer) -> wall(entry, buffer, print, light, color, uLeft, uRight));
            }
            else
            {
                int light = LightCoordsUtil.getLightCoords(minecraft.level, BlockPos.containing(print.x(), print.y() + 0.1, print.z()));
                poseStack.translate((float) (print.x() - camera.x), (float) (print.y() + LIFT - camera.y), (float) (print.z() - camera.z));
                // Local +Z along where the toes point
                poseStack.rotateDegrees(Axis.YP, -print.yaw());
                context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (entry, buffer) -> floor(entry, buffer, light, color, uLeft, uRight));
            }
            poseStack.popPose();
        }
    }

    /**
     * Flat on the floor, toes toward local +Z, counter-clockwise seen from above. Facing +Z the right hand lies toward -X, where the texture's right goes.
     */
    private static void floor(PoseStack.Pose entry, VertexConsumer buffer, int light, int color, float uLeft, float uRight)
    {
        float halfWidth = PRINT_WIDTH / 2;
        float halfLength = PRINT_LENGTH / 2;
        vertex(entry, buffer, -halfWidth, 0, -halfLength, uRight, V_BOTTOM, light, color, 0, 1, 0);
        vertex(entry, buffer, -halfWidth, 0, halfLength, uRight, V_TOP, light, color, 0, 1, 0);
        vertex(entry, buffer, halfWidth, 0, halfLength, uLeft, V_TOP, light, color, 0, 1, 0);
        vertex(entry, buffer, halfWidth, 0, -halfLength, uLeft, V_BOTTOM, light, color, 0, 1, 0);
    }

    /**
     * Upright on the wall's face, toes up, counter-clockwise seen from in front of it.
     */
    private static void wall(PoseStack.Pose entry, VertexConsumer buffer, KnellLayout.Print print, int light, int color, float uLeft, float uRight)
    {
        // Seen from in front, looking along -face, the right hand lies toward (face.z, -face.x)
        float rightX = print.wallZ() * PRINT_WIDTH / 2;
        float rightZ = -print.wallX() * PRINT_WIDTH / 2;
        int nx = print.wallX();
        int nz = print.wallZ();
        vertex(entry, buffer, -rightX, 0, -rightZ, uLeft, V_BOTTOM, light, color, nx, 0, nz);
        vertex(entry, buffer, rightX, 0, rightZ, uRight, V_BOTTOM, light, color, nx, 0, nz);
        vertex(entry, buffer, rightX, PRINT_LENGTH, rightZ, uRight, V_TOP, light, color, nx, 0, nz);
        vertex(entry, buffer, -rightX, PRINT_LENGTH, -rightZ, uLeft, V_TOP, light, color, nx, 0, nz);
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, int color,
                               float nx, float ny, float nz)
    {
        buffer.addVertex(entry, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
    }

    private record Laid(KnellLayout.Print print, int at)
    {
    }
}
