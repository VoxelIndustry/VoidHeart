package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Pale eyes open in the dark corners the player can see, a pair at a time, and shut wherever they look straight at one, opening again elsewhere. In the
 * end they all close at once but one pair, far nearer than the rest, which stays until it is looked at and then shuts on a breath. Only this client
 * sees them, and they are nothing a crosshair can find.
 */
public final class NocturnCurse extends ClientCurse
{
    /** At most this light where an eye opens: unlit rooms and caves by day, or any shade by night. */
    public static final int DARK = CurseKind.DARK;

    public static final int OPENING_UNTIL = 300;
    public static final int ALL_SHUT_AT   = 700;
    public static final int LAST_AT       = ALL_SHUT_AT + 30;
    public static final int MOST          = 20;

    private static final int    OPEN_EVERY    = 12;
    private static final int    RAYS          = 14;
    private static final double VIEW_CONE     = Math.toRadians(42);
    private static final double NEAREST       = 4;
    private static final double FARTHEST      = 24;
    private static final double LAST_NEAREST  = 3;
    private static final double LAST_FARTHEST = 4.5;
    private static final double LAST_GIVE_UP  = 8;
    private static final double STARED        = Math.toRadians(6);
    // Never opens nearer the middle of the view than this, or it would be stared shut as it opens
    private static final double AVERTED       = Math.toRadians(12);
    private static final int    REOPEN_MIN    = 10;
    private static final int    REOPEN_MORE   = 25;
    private static final int    BLINK_MIN     = 60;
    private static final int    BLINK_MORE    = 160;
    private static final int    BLINK_TICKS   = 3;
    private static final int    OPEN_TICKS    = 2;
    private static final float  BREATH_PITCH  = 0.55F;

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_nocturn.png");
    // Unshaded on any face, unlike the emissive entity type, so the eyes keep their pale colour on side walls
    private static final RenderType TYPE    = RenderTypes.eyes(TEXTURE);
    private static final float PIXEL       = 1 / 16F;
    // Each eye 4 pixels by 3 in the sheet's top row
    private static final float EYE_WIDTH   = 4 * PIXEL;
    private static final float EYE_HEIGHT  = 3 * PIXEL;
    private static final float LIFT        = 0.004F;
    // No two open pairs nearer than this, so pairs never run together into a row of eyes
    private static final double APART      = 1.5;

    private final List<Pair> pairs = new ArrayList<>();
    private int reopenDue;
    private @Nullable Pair last;
    private boolean lastSeen;

    public NocturnCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    public List<Pair> pairs()
    {
        return pairs;
    }

    public @Nullable Pair last()
    {
        return last;
    }

    public boolean lastSeen()
    {
        return lastSeen;
    }

    public long open()
    {
        return pairs.stream().filter(pair -> pair.closedAt < 0).count();
    }

    private long watching()
    {
        return pairs.stream().filter(Pair::watching).count();
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        var level = player.level();
        pairs.removeIf(pair -> pair.closedAt >= 0 && age - pair.closedAt > BLINK_TICKS && pair.reopenAt < 0);

        if (age < ALL_SHUT_AT)
        {
            for (var pair : pairs)
                watch(player, level, pair);
            boolean due = age < OPENING_UNTIL ? age % OPEN_EVERY == 0 : reopenDue > 0 && age % 4 == 0;
            if (due && watching() < MOST)
            {
                var pair = place(player, level, NEAREST, FARTHEST);
                if (pair != null)
                {
                    pairs.add(pair);
                    if (age >= OPENING_UNTIL)
                        reopenDue--;
                }
            }
            return;
        }

        if (age == ALL_SHUT_AT)
        {
            // A pair caught mid-blink stays shut too, or it would keep its place from the last pair forever
            for (var pair : pairs)
                pair.close(pair.closedAt < 0 ? age : pair.closedAt, -1);
        }
        if (age == LAST_AT)
        {
            last = place(player, level, LAST_NEAREST, LAST_FARTHEST);
            if (last == null)
                last = place(player, level, LAST_NEAREST, LAST_GIVE_UP);
            if (last != null)
                pairs.add(last);
            else
                settle();
        }
        if (last != null && !lastSeen && last.closedAt < 0 && stared(player, last))
        {
            lastSeen = true;
            last.close(age, -1);
            minecraft.getSoundManager().play(new SimpleSoundInstance(SoundEvents.PLAYER_BREATH, SoundSource.HOSTILE, 1, BREATH_PITCH, random,
                    last.x, last.y, last.z));
        }
        if (lastSeen && age - last.closedAt > BLINK_TICKS + 10)
            settle();
    }

    /**
     * Shuts a pair that is looked at, or whose dark is lit, to open again elsewhere, and now and then blinks one of its own accord.
     */
    private void watch(LocalPlayer player, Level level, Pair pair)
    {
        if (pair.closedAt >= 0)
        {
            if (pair.reopenAt >= 0 && age >= pair.reopenAt)
            {
                pair.closedAt = -1;
                pair.reopenAt = -1;
                pair.openedAt = age;
                pair.nextBlink = age + BLINK_MIN + random.nextInt(BLINK_MORE);
            }
            return;
        }
        if (stared(player, pair) || level.getMaxLocalRawBrightness(pair.air) > DARK)
        {
            pair.close(age, -1);
            reopenDue++;
        }
        else if (age >= pair.nextBlink)
            pair.close(age, age + BLINK_TICKS + 1);
    }

    private static boolean stared(LocalPlayer player, Pair pair)
    {
        var to = new Vec3(pair.x, pair.y, pair.z).subtract(player.getEyePosition());
        double length = to.length();
        return length < 1.0E-3 || Math.acos(Mth.clamp(player.getLookAngle().dot(to) / length, -1, 1)) < STARED;
    }

    /**
     * A pair on a dark wall the player can see from where they stand: a ray cast at random within their view that stops on an upright face, with
     * little enough light before it.
     */
    private @Nullable Pair place(LocalPlayer player, Level level, double nearest, double farthest)
    {
        var eye = player.getEyePosition();
        var look = player.getLookAngle();
        for (int ray = 0; ray < RAYS; ray++)
        {
            var direction = within(look, VIEW_CONE);
            if (Math.acos(Mth.clamp(direction.dot(look), -1, 1)) < AVERTED)
                continue;
            var hit = level.clip(new ClipContext(eye, eye.add(direction.scale(farthest)), ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, player));
            if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK || blockHit.getDirection().getAxis() == Direction.Axis.Y)
                continue;
            if (hit.getLocation().distanceTo(eye) < nearest)
                continue;
            var air = blockHit.getBlockPos().relative(blockHit.getDirection());
            if (level.getMaxLocalRawBrightness(air) > DARK || tooClose(hit.getLocation()))
                continue;
            var face = blockHit.getDirection();
            var at = hit.getLocation();
            int shape = random.nextInt(3);
            float gap = (2 + random.nextInt(3)) * PIXEL;
            float slant = (random.nextInt(3) - 1) * PIXEL;
            var pair = new Pair(at.x, at.y, at.z, face, air, shape, gap, slant);
            pair.openedAt = age;
            pair.nextBlink = age + BLINK_MIN + random.nextInt(BLINK_MORE);
            return pair;
        }
        return null;
    }

    private boolean tooClose(Vec3 at)
    {
        for (var pair : pairs)
            if (pair.watching() && at.distanceToSqr(pair.x, pair.y, pair.z) < APART * APART)
                return true;
        return false;
    }

    // A direction within the cone around look, spread evenly over its disc
    private Vec3 within(Vec3 look, double cone)
    {
        var side = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : look.cross(new Vec3(0, 1, 0)).normalize();
        var up = side.cross(look).normalize();
        double radius = Math.tan(cone) * Math.sqrt(random.nextDouble());
        double angle = random.nextDouble() * Math.PI * 2;
        return look.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius)).normalize();
    }

    /**
     * How open a pair stands, from 0 shut to 1: half on the tick it opens, full after, a line while it blinks shut.
     */
    static float openness(Pair pair, float age)
    {
        if (pair.closedAt >= 0)
        {
            float since = age - pair.closedAt;
            return since < 1 ? 0.5F : 0;
        }
        return age - pair.openedAt < OPEN_TICKS ? 0.5F : 1;
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        if (pairs.isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (var pair : pairs)
        {
            float open = openness(pair, age - 1 + partialTicks);
            if (open <= 0)
                continue;
            poseStack.pushPose();
            poseStack.translate((float) (pair.x - camera.x), (float) (pair.y - camera.y), (float) (pair.z - camera.z));
            context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (entry, buffer) -> pair(entry, buffer, pair, open));
            poseStack.popPose();
        }
    }

    private static void pair(PoseStack.Pose entry, VertexConsumer buffer, Pair pair, float open)
    {
        var normal = pair.face.getUnitVec3();
        // Seen from in front, looking along -normal, the right hand lies toward (normal.z, 0, -normal.x)
        float rightX = (float) normal.z;
        float rightZ = (float) -normal.x;
        float nx = (float) normal.x;
        float nz = (float) normal.z;
        float half = (pair.gap + EYE_WIDTH) / 2;
        float height = EYE_HEIGHT * (open < 1 ? 0.34F : 1);

        float u0 = pair.shape * 4 / 16F;
        float u1 = u0 + 4 / 16F;
        int color = ARGB.white(open < 1 ? 0.6F : 1);
        // The texture's eye is a left one; the right is its mirror
        quad(entry, buffer, rightX, rightZ, nx, nz, -half, -pair.slant / 2, LIFT, EYE_WIDTH, height, u0, 0, u1, 3 / 16F, color);
        quad(entry, buffer, rightX, rightZ, nx, nz, half, pair.slant / 2, LIFT, EYE_WIDTH, height, u1, 0, u0, 3 / 16F, color);
    }

    /**
     * A quad flat on the face, centered {@code across} to the right and {@code up} above the pair's point, counter-clockwise seen from in front.
     */
    private static void quad(PoseStack.Pose entry, VertexConsumer buffer, float rightX, float rightZ, float nx, float nz, float across, float up, float lift,
                             float width, float height, float u0, float v0, float u1, float v1, int color)
    {
        float cx = rightX * across + nx * lift;
        float cz = rightZ * across + nz * lift;
        float hx = rightX * width / 2;
        float hz = rightZ * width / 2;
        float bottom = up - height / 2;
        float top = up + height / 2;
        vertex(entry, buffer, cx - hx, bottom, cz - hz, u0, v1, color, nx, nz);
        vertex(entry, buffer, cx + hx, bottom, cz + hz, u1, v1, color, nx, nz);
        vertex(entry, buffer, cx + hx, top, cz + hz, u1, v0, color, nx, nz);
        vertex(entry, buffer, cx - hx, top, cz - hz, u0, v0, color, nx, nz);
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float nx, float nz)
    {
        buffer.addVertex(entry, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(entry, nx, 0, nz);
    }

    public static final class Pair
    {
        public final double    x, y, z;
        public final Direction face;
        final BlockPos air;
        final int   shape;
        final float gap;
        final float slant;
        int openedAt;
        int closedAt = -1;
        int reopenAt = -1;
        int nextBlink;

        Pair(double x, double y, double z, Direction face, BlockPos air, int shape, float gap, float slant)
        {
            this.x = x;
            this.y = y;
            this.z = z;
            this.face = face;
            this.air = air;
            this.shape = shape;
            this.gap = gap;
            this.slant = slant;
        }

        public boolean isOpen()
        {
            return closedAt < 0;
        }

        /**
         * Open, or only blinking and due to open again: it keeps its place and counts toward {@link #MOST} until it closes for good.
         */
        boolean watching()
        {
            return closedAt < 0 || reopenAt >= 0;
        }

        void close(int age, int reopenAt)
        {
            closedAt = age;
            this.reopenAt = reopenAt;
        }
    }
}
