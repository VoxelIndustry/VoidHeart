package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.CreedSite;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Something creaks in a dark stretch of wall nearby, and the player's view drifts toward it, slowly enough for any turn of the mouse to undo. Given in
 * to, looked at a while, a door stands ajar in that wall, a voidstone corridor lit beyond it, and swings slowly shut as they come, its latch clicking a
 * few steps off, leaving only the wall. Resisted to the end, something breathes out right behind them and the dark creeps in from the edges of their
 * sight. Only this client sees and hears any of it.
 */
public final class CreedCurse extends ClientCurse
{
    public static final int    CREAK_AT      = 20;
    public static final int    GIVE_IN_TICKS = 40;
    public static final float  AJAR          = 28;
    public static final double LATCH         = 3;
    /** How far above or below the doorway's middle the player's eyes may be and still count as coming to it. */
    public static final double LATCH_HEIGHT  = 1.5;
    public static final int    RESIST_TICKS  = 100;

    private static final int    CREAK_EVERY      = 160;
    private static final float  PULL_DEGREES     = 1;
    // Past this, the player has left the doorway behind and it lets go of their view
    private static final double PULL_RANGE       = CreedSite.FARTHEST + 2;
    // Near enough to the door that the pull rests
    private static final double PULLED           = Math.toRadians(3);
    private static final double GAZE             = Math.toRadians(10);
    private static final int    SWING_OPEN_TICKS = 20;
    private static final int    GONE_AFTER       = 20;
    private static final float  CREAK_PITCH      = 0.55F;
    private static final float  CREAK_VOLUME     = 0.7F;
    private static final float  LATCH_PITCH      = 1.1F;
    private static final float  EXHALE_PITCH     = 0.45F;
    private static final double EXHALE_BEHIND    = 0.7;
    private static final float  VIGNETTE_MOST    = 0.88F;
    private static final int    VIGNETTE_BANDS   = 24;
    // How far in from the edges the dark reaches, as a share of the screen's shorter side
    private static final float  VIGNETTE_DEPTH   = 0.34F;
    private static final int    VIGNETTE_COLOR   = 0x07040A;
    private static final int    WOOD_REACH       = 6;
    private static final float  GLIMPSE_LIFT     = 0.003F;

    private static final Identifier GLIMPSE      = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_creed.png");
    // Unlit: the corridor beyond is lit by its own lamp, not by the dark this side of the door
    private static final RenderType GLIMPSE_TYPE = RenderTypes.eyes(GLIMPSE);

    private CreedSite.@Nullable Site site;
    private BlockState door = Blocks.OAK_DOOR.defaultBlockState();
    private int        gazeTicks;
    private int        givenInAt = -1;
    private double     startDistance;
    private int        latchedAt = -1;

    private final MovingBlockRenderState lower = new MovingBlockRenderState();
    private final MovingBlockRenderState upper = new MovingBlockRenderState();

    public CreedCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    public CreedSite.@Nullable Site site()
    {
        return site;
    }

    public boolean givenIn()
    {
        return givenInAt >= 0;
    }

    public boolean latched()
    {
        return latchedAt >= 0;
    }

    public BlockState door()
    {
        return door;
    }

    /**
     * How far the door stands ajar now, in degrees, or 0 when there is none.
     */
    public float ajar()
    {
        var player = Minecraft.getInstance().player;
        return player == null ? 0 : ajar(age, player.getEyePosition());
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        var level = player.level();
        if (age == 0)
        {
            site = CreedSite.find(CreedSite.terrainOf(level), player.getX(), player.getY(), player.getZ(), seed);
            if (site == null)
            {
                settle();
                return;
            }
            door = doorNear(level, site);
        }
        if (site == null)
            return;
        var doorway = doorway();

        if (latchedAt >= 0)
        {
            if (age - latchedAt >= GONE_AFTER)
                settle();
            return;
        }
        if (givenInAt >= 0)
        {
            if (reach(player.getEyePosition(), doorway) <= LATCH)
            {
                latchedAt = age;
                play(minecraft, doorSet(door, true), CREAK_VOLUME, LATCH_PITCH, doorway);
            }
            return;
        }

        if (age >= CREAK_AT && (age - CREAK_AT) % CREAK_EVERY == 0)
            play(minecraft, doorSet(door, false), CREAK_VOLUME, CREAK_PITCH, doorway);
        // With a screen open the mouse can't turn back against the pull, nor is the player looking anywhere
        boolean free = minecraft.gui.screen() == null;
        if (age >= CREAK_AT && free && reach(player.getEyePosition(), doorway) <= PULL_RANGE)
            pull(player, doorway);

        gazeTicks = free && off(player, doorway) < GAZE && inSight(player, level, doorway) ? gazeTicks + 1 : 0;
        if (gazeTicks >= GIVE_IN_TICKS)
        {
            givenInAt = age;
            startDistance = Math.max(reach(player.getEyePosition(), doorway), LATCH + 1);
            play(minecraft, doorSet(door, false), CREAK_VOLUME, 0.8F, doorway);
            return;
        }
        if (age == duration - RESIST_TICKS)
        {
            var behind = player.getEyePosition().subtract(player.getLookAngle().scale(EXHALE_BEHIND));
            play(minecraft, SoundEvents.PLAYER_BREATH, 1, EXHALE_PITCH, behind);
        }
    }

    private Vec3 doorway()
    {
        return new Vec3(site.doorX(), site.doorY(), site.doorZ());
    }

    /**
     * Turns the view toward the doorway by at most a degree each way a tick, on top of whatever the mouse does.
     */
    private static void pull(LocalPlayer player, Vec3 doorway)
    {
        if (off(player, doorway) < PULLED)
            return;
        var to = doorway.subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
        float yawStep = Mth.clamp(Mth.wrapDegrees(yaw - player.getYRot()), -PULL_DEGREES, PULL_DEGREES);
        float pitchStep = Mth.clamp(pitch - player.getXRot(), -PULL_DEGREES, PULL_DEGREES);
        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90, 90));
    }

    private static double off(LocalPlayer player, Vec3 at)
    {
        var to = at.subtract(player.getEyePosition()).normalize();
        return Math.acos(Mth.clamp(player.getLookAngle().dot(to), -1, 1));
    }

    private boolean inSight(LocalPlayer player, Level level, Vec3 doorway)
    {
        // Just short of the wall, so the wall itself never counts as in the way
        var short_ = doorway.add(site.faceX() * 0.05, 0, site.faceZ() * 0.05);
        var hit = level.clip(new ClipContext(player.getEyePosition(), short_, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    /**
     * How far the eyes are from coming to the doorway: across the floor, plus however far they are above or below its height.
     */
    private static double reach(Vec3 eye, Vec3 doorway)
    {
        return Math.hypot(doorway.x - eye.x, doorway.z - eye.z) + Math.max(0, Math.abs(doorway.y - eye.y) - LATCH_HEIGHT);
    }

    private void play(Minecraft minecraft, SoundEvent sound, float volume, float pitch, Vec3 at)
    {
        minecraft.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE, volume, pitch, random, at.x, at.y, at.z));
    }

    private static SoundEvent doorSet(BlockState door, boolean close)
    {
        if (door.getBlock() instanceof DoorBlock block)
            return close ? block.type().doorClose() : block.type().doorOpen();
        return close ? SoundEvents.WOODEN_DOOR_CLOSE : SoundEvents.WOODEN_DOOR_OPEN;
    }

    /**
     * A door of the wood nearest the doorway, oak if none is near or that wood makes no door.
     */
    private static BlockState doorNear(Level level, CreedSite.Site site)
    {
        var pos = new BlockPos.MutableBlockPos();
        BlockState best = Blocks.OAK_DOOR.defaultBlockState();
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -WOOD_REACH; dx <= WOOD_REACH; dx++)
            for (int dy = -2; dy <= 3; dy++)
                for (int dz = -WOOD_REACH; dz <= WOOD_REACH; dz++)
                {
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance >= bestDistance)
                        continue;
                    var path = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.set(site.airX() + dx, site.y() + dy, site.airZ() + dz)).getBlock());
                    var wood = woodOf(path.getPath());
                    if (wood == null)
                        continue;
                    var door = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(path.getNamespace(), wood + "_door"));
                    if (door.isPresent() && door.get() instanceof DoorBlock)
                    {
                        best = door.get().defaultBlockState();
                        bestDistance = distance;
                    }
                }
        return best.setValue(DoorBlock.FACING, site.face()).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT).setValue(DoorBlock.OPEN, false);
    }

    private static @Nullable String woodOf(String path)
    {
        for (var suffix : new String[] { "_planks", "_log", "_wood", "_stem", "_hyphae" })
            if (path.endsWith(suffix))
            {
                var wood = path.substring(0, path.length() - suffix.length());
                return wood.startsWith("stripped_") ? wood.substring("stripped_".length()) : wood;
            }
        return null;
    }

    /**
     * Swinging open once given in to, then shutting as the player closes in, all of it gone once it latches.
     */
    private float ajar(float time, Vec3 eye)
    {
        if (site == null || givenInAt < 0 || latchedAt >= 0)
            return 0;
        float open = Mth.clamp((time - givenInAt) / SWING_OPEN_TICKS, 0, 1);
        open = open * open * (3 - 2 * open);
        double closing = Mth.clamp((reach(eye, doorway()) - LATCH) / (startDistance - LATCH), 0, 1);
        return (float) (AJAR * open * closing);
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        if (site == null || givenInAt < 0 || latchedAt >= 0)
            return;
        var minecraft = Minecraft.getInstance();
        if (!(minecraft.level instanceof ClientLevel level) || minecraft.player == null)
            return;
        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float angle = ajar(age - 1 + partialTicks, minecraft.player.getEyePosition(partialTicks));
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        var air = new BlockPos(site.airX(), site.y(), site.airZ());

        // The corridor, on the wall's face behind the door
        poseStack.pushPose();
        poseStack.translate((float) (site.doorX() - camera.x), (float) (site.doorY() - camera.y), (float) (site.doorZ() - camera.z));
        context.submitNodeCollector().submitCustomGeometry(poseStack, GLIMPSE_TYPE, this::glimpse);
        poseStack.popPose();

        // The door, hinged on the wall at its right as seen from the doorway, swung out toward the player
        poseStack.pushPose();
        poseStack.translate((float) (air.getX() - camera.x), (float) (air.getY() - camera.y), (float) (air.getZ() - camera.z));
        var right = site.face().getClockWise();
        float pivotX = 0.5F - site.faceX() * 0.5F + right.getStepX() * 0.5F;
        float pivotZ = 0.5F - site.faceZ() * 0.5F + right.getStepZ() * 0.5F;
        poseStack.translate(pivotX, 0, pivotZ);
        poseStack.rotateDegrees(Axis.YP, -angle);
        poseStack.translate(-pivotX, 0, -pivotZ);
        fill(lower, level, air, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        context.submitNodeCollector().submitMovingBlock(poseStack, lower, 0);
        poseStack.translate(0, 1, 0);
        fill(upper, level, air.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        context.submitNodeCollector().submitMovingBlock(poseStack, upper, 0);
        poseStack.popPose();
    }

    private static void fill(MovingBlockRenderState state, ClientLevel level, BlockPos pos, BlockState block)
    {
        state.randomSeedPos = pos;
        state.blockPos = pos;
        state.blockState = block;
        state.biome = level.getBiome(pos);
        state.cardinalLighting = level.cardinalLighting();
        state.lightEngine = level.getLightEngine();
    }

    private void glimpse(PoseStack.Pose entry, VertexConsumer buffer)
    {
        // Seen from in front, looking along -face, the right hand lies toward (face.z, 0, -face.x)
        float nx = site.faceX();
        float nz = site.faceZ();
        float rightX = nz;
        float rightZ = -nx;
        float cx = nx * GLIMPSE_LIFT;
        float cz = nz * GLIMPSE_LIFT;
        float hx = rightX * 0.5F;
        float hz = rightZ * 0.5F;
        int color = ARGB.white(1F);
        vertex(entry, buffer, cx - hx, -1, cz - hz, 0, 1, color, nx, nz);
        vertex(entry, buffer, cx + hx, -1, cz + hz, 1, 1, color, nx, nz);
        vertex(entry, buffer, cx + hx, 1, cz + hz, 1, 0, color, nx, nz);
        vertex(entry, buffer, cx - hx, 1, cz - hz, 0, 0, color, nx, nz);
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float nx, float nz)
    {
        buffer.addVertex(entry, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(entry, nx, 0, nz);
    }

    @Override
    public void extractHud(GuiGraphicsExtractor graphics, float partialTicks)
    {
        if (site == null || givenInAt >= 0)
            return;
        float since = age + partialTicks - (duration - RESIST_TICKS);
        if (since <= 0)
            return;
        float strength = Mth.clamp(since / (RESIST_TICKS - 20), 0, 1) * VIGNETTE_MOST;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float band = Math.min(width, height) * VIGNETTE_DEPTH / VIGNETTE_BANDS;
        // Rings that don't overlap, darkest at the edge
        for (int ring = 0; ring < VIGNETTE_BANDS; ring++)
        {
            float fade = 1 - ring / (float) VIGNETTE_BANDS;
            int color = ARGB.color(Math.round(255 * strength * fade * fade), VIGNETTE_COLOR);
            int inner = Math.round(ring * band);
            int outer = Math.round((ring + 1) * band);
            if (outer <= inner)
                continue;
            graphics.fill(inner, inner, width - inner, outer, color);
            graphics.fill(inner, height - outer, width - inner, height - inner, color);
            graphics.fill(inner, outer, outer, height - outer, color);
            graphics.fill(width - outer, outer, width - inner, height - outer, color);
        }
    }
}
