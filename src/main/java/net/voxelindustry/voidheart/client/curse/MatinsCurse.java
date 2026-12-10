package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.curse.MatinsFigure.*;

/**
 * Struck as the player lies down. Once the sleep has darkened the screen, it lifts again as if on waking, but the sky outside is black and starless and
 * nothing makes a sound. There is no leaving the bed, only turning the head. Something too tall for the room stands at the foot of the bed, stooped
 * under the ceiling and looking down. After a while it bends over the bed until its face hangs before the sleeper's, then all goes black on one breath,
 * and the night passes as it would have. The server holds the night until then, and only this client sees any of it.
 */
public final class MatinsCurse extends ClientCurse
{
    /** The sleep timer at which vanilla's sleep has darkened the screen. */
    private static final int ASLEEP = 100;
    /** How long the screen stays dark once the dream takes over, then how long it takes to lift. */
    public static final int  HOLD_TICKS  = 10;
    public static final int  WAKE_TICKS  = 30;
    /** How long it stands still before leaning in, then how long it takes to lean. */
    public static final int  STARE_TICKS = 120;
    public static final int  LEAN_TICKS  = 40;
    public static final int  LEAN_AT     = HOLD_TICKS + WAKE_TICKS + STARE_TICKS;
    public static final int  CUT_AT      = LEAN_AT + LEAN_TICKS;
    /** How long the black lasts before the server may let the night pass, then how long to wait for morning before giving up on it. */
    public static final int  RELEASE_AT  = CUT_AT + 30;
    private static final int MORNING_WAIT = 60;
    /** How long the client may take to see the player lying down at all. */
    private static final int BED_WAIT     = 40;

    /** How dark vanilla's sleep overlay gets, which the dream starts from. */
    private static final float SLEEP_DARK   = 220 / 255F;
    private static final float BASE_PITCH   = -10;
    private static final float YAW_LIMIT    = 70;
    private static final float PITCH_UP     = 60;
    private static final float PITCH_DOWN   = 25;
    private static final float BREATH_PITCH = 0.5F;
    // Its pale skin stays faintly visible in an unlit room
    private static final int   LEAST_LIGHT  = 5;
    private static final float CEILING_OPEN = 4;
    // Standing on the foot of the bed, over its mattress
    // How far the camera lifts a sleeper's view over their eyes
    private static final double SLEEPER_VIEW_LIFT = 0.15;
    private static final float ON_BED       = 0.5625F;

    private static final float LEG_X      = 0.11F;
    private static final float LEG_HALF   = 0.065F;
    private static final float ARM_X      = 0.26F;
    private static final float ARM_HALF   = 0.055F;
    private static final float ELBOW      = 14;
    private static final float SPREAD     = 4;
    private static final float SPREAD_OUT = 22;
    private static final float FINGER     = 0.3F;
    private static final float CURL       = 12;
    private static final float CURL_LEANT = 35;

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_matins.png");
    private static final RenderType TYPE    = RenderTypes.entitySolid(TEXTURE);
    private static final int        SHEET_W = 32;
    private static final int        SHEET_H = 16;

    // Swatches of the sheet, {u, v, width, height} in pixels
    private static final int[] SKIN    = { 0, 0, 4, 4 };
    private static final int[] LIT     = { 4, 0, 4, 4 };
    private static final int[] SHADE   = { 8, 0, 4, 4 };
    private static final int[] HOLLOW  = { 12, 0, 4, 4 };
    private static final int[] NAIL    = { 0, 4, 4, 4 };
    private static final int[] KNUCKLE = { 4, 4, 4, 4 };
    private static final int[] RIBS    = { 16, 0, 8, 8 };
    private static final int[] FACE    = { 24, 0, 8, 12 };

    private int  dreamAt = -1;
    private boolean slept;
    private boolean released;
    private boolean woken;

    private @Nullable Vec3 feet;
    private @Nullable Vec3 eyes;
    private float facingX;
    private float facingZ;
    private float ceiling;
    private MatinsFigure.@Nullable Plan plan;
    private float baseYaw;
    private float basePitch;
    private @Nullable SoundInstance breath;

    public MatinsCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        if (player.isSleeping())
            slept = true;
        else if (slept || age > BED_WAIT)
        {
            // Woken, or never lay down: nothing more to dream
            if (released)
                stop();
            else
                settle();
            return;
        }

        if (dreamAt < 0)
        {
            if (slept && player.getSleepTimer() >= ASLEEP)
                dream(minecraft, player);
            return;
        }

        holdHead(player);
        int since = age - dreamAt;
        if (since == CUT_AT && eyes != null)
        {
            breath = new SimpleSoundInstance(SoundEvents.PLAYER_BREATH, SoundSource.HOSTILE, 1, BREATH_PITCH, random, eyes.x, eyes.y, eyes.z);
            minecraft.getSoundManager().play(breath);
        }
        if (since == RELEASE_AT)
        {
            release();
            released = true;
        }
        if (since >= RELEASE_AT + MORNING_WAIT)
            stop();
    }

    private void dream(Minecraft minecraft, LocalPlayer player)
    {
        var level = minecraft.level;
        var head = player.getSleepingPos().orElse(null);
        Direction bed = player.getBedOrientation();
        if (level == null || head == null || bed == null)
        {
            settle();
            return;
        }

        var toFoot = bed.getOpposite();
        var foot = head.relative(toFoot);
        var past = foot.relative(toFoot);
        if (open(level, past) && open(level, past.above()) && !open(level, past.below()))
            feet = Vec3.atBottomCenterOf(past);
        else
            feet = Vec3.atBottomCenterOf(foot).add(0, ON_BED, 0);
        facingX = bed.getStepX();
        facingZ = bed.getStepZ();
        ceiling = ceilingOver(level, feet);
        // Too low a room for it even bent double: the night passes as any other
        if (!MatinsFigure.fits(ceiling))
        {
            settle();
            return;
        }

        // Where the sleeper's own eyes see from, as the camera sets them in first person, whatever view the player has
        eyes = player.getEyePosition(1).add(0, SLEEPER_VIEW_LIFT, 0);
        float eyesForward = (float) ((eyes.x - feet.x) * facingX + (eyes.z - feet.z) * facingZ);
        plan = MatinsFigure.plan(ceiling, eyesForward, (float) (eyes.y - feet.y));
        baseYaw = player.getYRot();
        basePitch = player.getXRot();

        // Whatever was playing falls silent while the screen is still dark, and nothing new is heard until it ends. Muted rather than stopped, since
        // looping sounds tied to creatures and blocks, such as bees and minecarts, are never started again once stopped
        dreamAt = age;
        minecraft.getMusicManager().stopPlaying();
        minecraft.getSoundManager().refreshCategoryVolume(SoundSource.MASTER);
    }

    @Override
    protected void onEnd()
    {
        if (!dreaming() || woken)
            return;
        // Lets whatever is still playing be heard again
        woken = true;
        Minecraft.getInstance().getSoundManager().refreshCategoryVolume(SoundSource.MASTER);
    }

    private static boolean open(Level level, BlockPos pos)
    {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static float ceilingOver(Level level, Vec3 feet)
    {
        var pos = BlockPos.containing(feet.x, feet.y + 0.01, feet.z).mutable();
        for (int up = 0; up < CEILING_OPEN; up++)
        {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty())
            {
                double bottom = pos.getY() + shape.min(Direction.Axis.Y);
                if (bottom > feet.y + 0.01)
                    return (float) (bottom - feet.y);
            }
            pos.move(Direction.UP);
        }
        return CEILING_OPEN;
    }

    /**
     * Keeps the player's own turning within what a head turns, so the view never winds past it.
     */
    private void holdHead(LocalPlayer player)
    {
        float yaw = Mth.wrapDegrees(player.getYRot() - baseYaw);
        if (Math.abs(yaw) > YAW_LIMIT)
        {
            player.setYRot(baseYaw + Math.copySign(YAW_LIMIT, yaw));
            player.yRotO = player.getYRot();
        }
        float pitch = player.getXRot() - basePitch;
        if (pitch < -PITCH_UP || pitch > PITCH_DOWN)
        {
            player.setXRot(basePitch + Mth.clamp(pitch, -PITCH_UP, PITCH_DOWN));
            player.xRotO = player.getXRot();
        }
    }

    private float since(float partialTicks)
    {
        return age - 1 + partialTicks - dreamAt;
    }

    private float lean(float partialTicks)
    {
        return Mth.clamp((since(partialTicks) - LEAN_AT) / LEAN_TICKS, 0, 1);
    }

    /**
     * Its pose a part of the way through leaning in, for this frame.
     */
    public MatinsFigure.Pose pose(float partialTicks)
    {
        return plan.pose(lean(partialTicks));
    }

    private boolean dreaming()
    {
        return dreamAt >= 0 && plan != null;
    }

    @Override
    public int shownSleepTimer(int real)
    {
        // The dream draws its own dark
        return dreaming() ? 0 : real;
    }

    @Override
    public boolean hidesBedScreen()
    {
        return dreaming();
    }

    @Override
    public boolean turnsSleepingHead()
    {
        return dreaming();
    }

    @Override
    public boolean blackSky()
    {
        return dreaming();
    }

    @Override
    public float heard(@Nullable SoundInstance sound, SoundSource source)
    {
        if (!dreaming() || woken || sound != null && sound == breath || source == SoundSource.MUSIC || source == SoundSource.UI || source == SoundSource.MASTER)
            return 1;
        return 0;
    }

    @Override
    public float sleepingYaw(float bedYaw, float partialTicks)
    {
        var player = Minecraft.getInstance().player;
        if (!dreaming() || player == null)
            return bedYaw;
        float own = bedYaw + Mth.clamp(Mth.wrapDegrees(player.getViewYRot(partialTicks) - baseYaw), -YAW_LIMIT, YAW_LIMIT);
        float drawn = drawnIn(partialTicks);
        if (drawn <= 0)
            return own;
        var toFace = headWorld(partialTicks).subtract(eyes);
        float faceYaw = (float) Math.toDegrees(Math.atan2(-toFace.x, toFace.z));
        return own + Mth.wrapDegrees(faceYaw - own) * drawn;
    }

    @Override
    public float sleepingPitch(float bedPitch, float partialTicks)
    {
        var player = Minecraft.getInstance().player;
        if (!dreaming() || player == null)
            return bedPitch;
        float own = bedPitch + BASE_PITCH + Mth.clamp(player.getViewXRot(partialTicks) - basePitch, -PITCH_UP, PITCH_DOWN);
        float drawn = drawnIn(partialTicks);
        if (drawn <= 0)
            return own;
        var toFace = headWorld(partialTicks).subtract(eyes);
        float facePitch = (float) -Math.toDegrees(Math.atan2(toFace.y, Math.hypot(toFace.x, toFace.z)));
        return own + (facePitch - own) * drawn;
    }

    /**
     * How far the view is drawn to its face as it leans in, all the way before it is done.
     */
    private float drawnIn(float partialTicks)
    {
        float lean = Mth.clamp(lean(partialTicks) * 1.6F, 0, 1);
        return lean * lean * (3 - 2 * lean);
    }

    /**
     * Where the middle of its head is in the world, this frame.
     */
    public Vec3 headWorld(float partialTicks)
    {
        var head = pose(partialTicks).head();
        return new Vec3(feet.x + head[0] * facingX, feet.y + head[1], feet.z + head[0] * facingZ);
    }

    @Override
    public void extractHud(GuiGraphicsExtractor graphics, float partialTicks)
    {
        if (!dreaming())
            return;
        float dark = darkness(since(partialTicks));
        if (dark <= 0)
            return;
        graphics.nextStratum();
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), Math.round(dark * 255) << 24);
    }

    /**
     * How dark the screen is this far into the dream: as dark as the sleep left it, lifting like eyes opening, then black from the cut.
     */
    static float darkness(float since)
    {
        if (since >= CUT_AT)
            return 1;
        if (since < HOLD_TICKS)
            return SLEEP_DARK;
        float lift = Mth.clamp((since - HOLD_TICKS) / WAKE_TICKS, 0, 1);
        return SLEEP_DARK * (1 - lift * lift * (3 - 2 * lift));
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        if (!dreaming() || feet == null)
            return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null)
            return;
        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (since(partialTicks) >= CUT_AT)
            return;

        var pose = pose(partialTicks);
        float lean = lean(partialTicks);
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        int real = LightCoordsUtil.getLightCoords(level, BlockPos.containing(feet.x, feet.y + LEG, feet.z));
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(real), LEAST_LIGHT), LightCoordsUtil.sky(real));

        poseStack.pushPose();
        poseStack.translate((float) (feet.x - camera.x), (float) (feet.y - camera.y), (float) (feet.z - camera.z));
        poseStack.rotate(Axis.YP, (float) Math.atan2(facingX, facingZ));
        context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (entry, buffer) -> figure(entry, buffer, pose, lean, light));
        poseStack.popPose();
    }

    /**
     * The figure from its feet up, facing +z: long thin legs, a narrow ribbed torso bent at the hips, arms hanging past its knees with long fingers, and
     * a long head on a thin neck.
     */
    private static void figure(PoseStack.Pose entry, VertexConsumer buffer, MatinsFigure.Pose pose, float lean, int light)
    {
        var stack = new PoseStack();
        stack.last().pose().set(entry.pose());
        stack.last().normal().set(entry.normal());
        stack.translate(0, 0, pose.glide());

        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * LEG_X;
            box(stack, buffer, x - LEG_HALF, 0, -LEG_HALF, x + LEG_HALF, LEG + 0.02F, LEG_HALF, SKIN, SKIN, light);
            box(stack, buffer, x - 0.07F, 0, -0.06F, x + 0.07F, 0.07F, 0.26F, SKIN, SKIN, light);
        }

        stack.translate(0, LEG, 0);
        stack.rotateDegrees(Axis.XP, pose.hipTilt());
        box(stack, buffer, -0.16F, -0.08F, -0.085F, 0.16F, 0.14F, 0.085F, SHADE, SHADE, light);
        box(stack, buffer, -0.19F, 0, -0.08F, 0.19F, TORSO, 0.08F, RIBS, SKIN, light);
        box(stack, buffer, -0.31F, TORSO - 0.13F, -0.095F, 0.31F, TORSO, 0.095F, SKIN, SKIN, light);

        float spread = Mth.lerp(lean, SPREAD, SPREAD_OUT);
        float curl = Mth.lerp(lean, CURL, CURL_LEANT);
        for (int side = -1; side <= 1; side += 2)
        {
            stack.pushPose();
            stack.translate(side * ARM_X, TORSO - 0.07F, 0);
            // Hanging straight down whatever the stoop, then reaching forward and out over the bed
            stack.rotateDegrees(Axis.XP, -(pose.armReach() + pose.hipTilt()));
            stack.rotateDegrees(Axis.ZP, side * spread);
            arm(stack, buffer, curl, light);
            stack.popPose();
        }

        stack.translate(0, TORSO, 0);
        box(stack, buffer, -0.055F, -0.03F, -0.055F, 0.055F, NECK + 0.03F, 0.055F, SKIN, SKIN, light);
        stack.translate(0, NECK, 0);
        stack.rotateDegrees(Axis.XP, pose.headPitch() - pose.hipTilt());
        box(stack, buffer, -0.15F, 0, -HEAD_D / 2, 0.15F, HEAD_H, HEAD_D / 2, FACE, SKIN, light);
        // A long jaw hanging a little open under the face
        stack.pushPose();
        stack.translate(0, 0.04F, HEAD_D / 2 - 0.02F);
        stack.rotateDegrees(Axis.XP, -12);
        box(stack, buffer, -0.1F, -0.12F, -0.1F, 0.1F, 0.02F, 0.03F, SKIN, SKIN, light);
        box(stack, buffer, -0.08F, -0.03F, 0.03F - 0.006F, 0.08F, 0.0F, 0.031F, HOLLOW, HOLLOW, light);
        stack.popPose();
    }

    /**
     * One arm from the shoulder down, a little bent at the elbow, ending in a narrow hand and three long jointed fingers.
     */
    private static void arm(PoseStack stack, VertexConsumer buffer, float curl, int light)
    {
        float half = ARM / 2;
        box(stack, buffer, -ARM_HALF, -half, -ARM_HALF, ARM_HALF, 0.02F, ARM_HALF, SKIN, SKIN, light);
        stack.translate(0, -half, 0);
        stack.rotateDegrees(Axis.XP, -ELBOW);
        box(stack, buffer, -ARM_HALF + 0.005F, -half, -ARM_HALF + 0.005F, ARM_HALF - 0.005F, 0.02F, ARM_HALF - 0.005F, SKIN, SKIN, light);
        stack.translate(0, -half, 0);
        box(stack, buffer, -0.07F, -0.15F, -0.035F, 0.07F, 0.01F, 0.035F, SKIN, SKIN, light);
        stack.translate(0, -0.15F, 0);
        for (int finger = -1; finger <= 1; finger++)
        {
            stack.pushPose();
            stack.translate(finger * 0.047F, 0, 0);
            stack.rotateDegrees(Axis.ZP, finger * 4);
            for (int joint = 0; joint < 2; joint++)
            {
                stack.rotateDegrees(Axis.XP, -curl);
                box(stack, buffer, -0.017F, -FINGER / 2, -0.017F, 0.017F, 0.005F, 0.017F, KNUCKLE, KNUCKLE, light);
                stack.translate(0, -FINGER / 2, 0);
            }
            box(stack, buffer, -0.014F, -0.06F, -0.014F, 0.014F, 0.005F, 0.014F, NAIL, NAIL, light);
            stack.popPose();
        }
    }

    /**
     * A box with the given swatch on its front, +z, another on its other sides, lit on top and shaded under, each face listed counter-clockwise seen
     * from outside.
     */
    private static void box(PoseStack pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int[] front, int[] side,
                            int light)
    {
        var entry = pose.last();
        int[] top = side == SKIN ? LIT : side;
        int[] bottom = side == SKIN ? SHADE : side;
        face(entry, buffer, top, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        face(entry, buffer, bottom, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(entry, buffer, front, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(entry, buffer, side, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(entry, buffer, side, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(entry, buffer, side, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
    }

    private static void face(PoseStack.Pose entry, VertexConsumer buffer, int[] swatch, int light, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz)
    {
        float u0 = swatch[0] / (float) SHEET_W;
        float v0 = swatch[1] / (float) SHEET_H;
        float u1 = (swatch[0] + swatch[2]) / (float) SHEET_W;
        float v1 = (swatch[1] + swatch[3]) / (float) SHEET_H;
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

    // For tests

    public boolean isDreaming()
    {
        return dreaming();
    }

    public int sinceDream()
    {
        return dreaming() ? age - dreamAt : -1;
    }

    public boolean released()
    {
        return released;
    }

    public @Nullable Vec3 feet()
    {
        return feet;
    }

    public @Nullable Vec3 eyes()
    {
        return eyes;
    }

    public float ceiling()
    {
        return ceiling;
    }

    public @Nullable SoundInstance breath()
    {
        return breath;
    }
}
