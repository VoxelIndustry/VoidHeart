package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.LiddedChests;
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A chest at the edge of the player's view lifts its lid a crack, two pale eyes in the gap, and snaps shut with a low thud the moment they look at it,
 * then another does, up to three times. A chest opened while it runs shows a mouth of teeth over its slots for a frame or two. Only this client sees any
 * of it: the chests themselves never open.
 */
public final class TabernacleCurse extends ClientCurse
{
    public static final int   PEEKS        = 3;
    public static final float LID_DEGREES  = 13;
    public static final int   FIRST_PEEK   = 40;
    public static final int   RISE_TICKS   = 20;
    public static final int   FLASH_FRAMES = 2;

    private static final int    PAUSE_MIN    = 60;
    private static final int    PAUSE_MORE   = 100;
    private static final int    SNAP_TICKS   = 2;
    private static final int    SINK_TICKS   = 30;
    // Left unseen this long, a lid sinks back without a sound
    private static final int    UNSEEN_HOLD  = 300;
    private static final int    SCAN_EVERY   = 10;
    private static final int    SETTLE_AFTER = 40;
    private static final double SIDE_NEAREST = Math.toRadians(30);
    private static final double SIDE_FARTHEST = Math.toRadians(75);
    private static final double STARED       = Math.toRadians(12);
    private static final float  SNAP_PITCH   = 0.5F;
    private static final float  SNAP_VOLUME  = 0.8F;
    // Under this the gap is too thin to show the eyes
    private static final float  EYES_FROM    = 6;

    // The nocturn's pale eye white, one texel of it
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_nocturn.png");
    private static final RenderType TYPE    = RenderTypes.eyes(TEXTURE);
    private static final float PIXEL      = 1 / 16F;
    private static final float EYE_WIDTH  = 2 * PIXEL;
    private static final float EYE_HEIGHT = PIXEL;
    private static final float EYES_APART = 5 * PIXEL;
    // In the gap under the lid, a pixel inside the chest's front and a pixel over the rim of its base
    private static final float EYES_IN    = 6 * PIXEL;
    private static final float EYES_UP    = 11 * PIXEL;

    private @Nullable Peek     peek;
    private int                peeks;
    private int                snaps;
    private int                nextPeekAt = FIRST_PEEK;
    private @Nullable BlockPos lastChest;
    private int                settleAt   = -1;
    private int                flashLeft;
    private int                flashes;
    private boolean            holdTeeth;
    private int[]              teeth;
    private int                teethColumns;
    private int                teethRows;
    private @Nullable AbstractContainerScreen<?> flashedFor;

    public TabernacleCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    /**
     * The chest peeking now, or null, for tests.
     */
    public @Nullable BlockPos peeking()
    {
        return peek == null || peek.endedAt >= 0 ? null : peek.pos;
    }

    public int peeks()
    {
        return peeks;
    }

    public int snaps()
    {
        return snaps;
    }

    public int flashes()
    {
        return flashes;
    }

    /**
     * For tests: keeps the teeth shown in an open chest, so a capture can find them.
     */
    public void holdTeeth(boolean hold)
    {
        holdTeeth = hold;
    }

    /**
     * Where the eyes look out of the peeking chest from, for tests.
     */
    public @Nullable Vec3 eyes()
    {
        return peek == null ? null : peek.eyes;
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        var level = player.level();
        if (peek != null)
        {
            if (peek.endedAt < 0)
            {
                if (!(level.getBlockEntity(peek.pos) instanceof LidBlockEntity))
                    end(peek, 0);
                else if (stared(player, level, peek))
                {
                    end(peek, SNAP_TICKS);
                    snaps++;
                    minecraft.getSoundManager().play(new SimpleSoundInstance(closeSound(level, peek.pos), SoundSource.BLOCKS, SNAP_VOLUME, SNAP_PITCH,
                            random, peek.eyes.x, peek.eyes.y, peek.eyes.z));
                }
                else if (age - peek.startedAt > UNSEEN_HOLD)
                    end(peek, SINK_TICKS);
            }
            else if (age - peek.endedAt > peek.endTicks)
            {
                lastChest = peek.pos;
                peek = null;
                nextPeekAt = age + PAUSE_MIN + random.nextInt(PAUSE_MORE);
                if (peeks >= PEEKS)
                    settleAt = age + SETTLE_AFTER;
            }
        }
        else if (peeks < PEEKS && age >= nextPeekAt && age % SCAN_EVERY == 0)
        {
            peek = choose(player, level);
            if (peek != null)
                peeks++;
        }
        if (settleAt >= 0 && age >= settleAt)
            settle();
    }

    private void end(Peek peek, int ticks)
    {
        peek.angleAtEnd = peek.angle(age);
        peek.endedAt = age;
        peek.endTicks = ticks;
    }

    /**
     * A chest within reach at the side of the view, in sight and shut, other than the last one that peeked when there is a choice.
     */
    private @Nullable Peek choose(LocalPlayer player, Level level)
    {
        var eye = player.getEyePosition();
        var look = player.getLookAngle();
        var fresh = new ArrayList<Peek>();
        var any = new ArrayList<Peek>();
        for (var pos : LiddedChests.near(level, eye, CurseKind.CHEST_REACH))
        {
            var peek = peekAt(level, pos);
            if (peek == null || ((LidBlockEntity) level.getBlockEntity(pos)).getOpenNess(1) > 0)
                continue;
            if (level.getBlockState(pos.above()).isRedstoneConductor(level, pos.above()))
                continue;
            var to = peek.eyes.subtract(eye);
            double off = Math.acos(Mth.clamp(look.dot(to.normalize()), -1, 1));
            if (off < SIDE_NEAREST || off > SIDE_FARTHEST || !inSight(player, level, peek))
                continue;
            any.add(peek);
            if (lastChest == null || !lastChest.equals(pos) && !lastChest.equals(peek.partner))
                fresh.add(peek);
        }
        var pool = fresh.isEmpty() ? any : fresh;
        if (pool.isEmpty())
            return null;
        var chosen = pool.get(random.nextInt(pool.size()));
        chosen.startedAt = age;
        return chosen;
    }

    private static @Nullable Peek peekAt(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            return null;
        var facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos partner = null;
        var center = Vec3.atCenterOf(pos);
        if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE)
        {
            partner = pos.relative(ChestBlock.getConnectedDirection(state));
            center = center.add(Vec3.atCenterOf(partner)).scale(0.5);
        }
        var front = facing.getUnitVec3();
        var eyes = new Vec3(center.x + front.x * EYES_IN, pos.getY() + EYES_UP, center.z + front.z * EYES_IN);
        return new Peek(pos, partner, facing, eyes);
    }

    private static boolean inSight(LocalPlayer player, Level level, Peek peek)
    {
        var hit = level.clip(new ClipContext(player.getEyePosition(), peek.eyes, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || peek.covers(hit.getBlockPos());
    }

    private static boolean stared(LocalPlayer player, Level level, Peek peek)
    {
        var minecraft = Minecraft.getInstance();
        // The crosshair's target follows whatever the camera is, so it only counts while that is the player
        if (minecraft.getCameraEntity() == player && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && peek.covers(hit.getBlockPos()))
            return true;
        var to = peek.eyes.subtract(player.getEyePosition());
        return Math.acos(Mth.clamp(player.getLookAngle().dot(to.normalize()), -1, 1)) < STARED && inSight(player, level, peek);
    }

    private static SoundEvent closeSound(Level level, BlockPos pos)
    {
        return level.getBlockState(pos).getBlock() instanceof ChestBlock chest ? chest.getCloseChestSound() : SoundEvents.ENDER_CHEST_CLOSE;
    }

    private static float partialTicks()
    {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    @Override
    public float chestLid(BlockPos pos, float real)
    {
        if (peek == null || !peek.covers(pos))
            return real;
        float eased = peek.angle(age - 1 + partialTicks()) / 90;
        // The renderer eases the lid as 1 - (1 - open)^3, so undo that to lift it to the angle wanted
        float open = 1 - (float) Math.cbrt(1 - eased);
        return Math.max(real, open);
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        if (peek == null)
            return;
        float angle = peek.angle(age - 1 + partialTicks());
        if (angle < EYES_FROM)
            return;
        float alpha = Mth.clamp((angle - EYES_FROM) / (LID_DEGREES - EYES_FROM), 0, 1);
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate((float) (peek.eyes.x - camera.x), (float) (peek.eyes.y - camera.y), (float) (peek.eyes.z - camera.z));
        var front = peek.facing.getUnitVec3();
        context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (entry, buffer) ->
        {
            eye(entry, buffer, front, -EYES_APART / 2, alpha);
            eye(entry, buffer, front, EYES_APART / 2, alpha);
        });
        poseStack.popPose();
    }

    private static void eye(PoseStack.Pose entry, VertexConsumer buffer, Vec3 front, float across, float alpha)
    {
        // Seen from in front, looking along -front, the right hand lies toward (front.z, 0, -front.x)
        float rightX = (float) front.z;
        float rightZ = (float) -front.x;
        float nx = (float) front.x;
        float nz = (float) front.z;
        float cx = rightX * across;
        float cz = rightZ * across;
        float hx = rightX * EYE_WIDTH / 2;
        float hz = rightZ * EYE_WIDTH / 2;
        float bottom = -EYE_HEIGHT / 2;
        float top = EYE_HEIGHT / 2;
        int color = ARGB.white(alpha);
        float u0 = 1 / 16F;
        float u1 = 2 / 16F;
        float v0 = 0;
        float v1 = 1 / 16F;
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

    @Override
    public void onContainerOpened(Minecraft minecraft, AbstractContainerScreen<?> screen)
    {
        // Only a chest's own menu, and only once: the player's inventory opened facing a chest isn't it, and a resize opens the same screen again
        if (screen == flashedFor || !(screen.getMenu() instanceof ChestMenu))
            return;
        if (minecraft.level == null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return;
        var blockEntity = minecraft.level.getBlockEntity(hit.getBlockPos());
        if (blockEntity == null || !LiddedChests.lidded(blockEntity))
            return;
        flashedFor = screen;
        flashLeft = FLASH_FRAMES;
        flashes++;
        teeth = null;
    }

    @Override
    public void extractOverContainer(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, float partialTicks)
    {
        if (flashLeft <= 0 && !holdTeeth || flashes == 0)
            return;
        flashLeft--;
        var player = Minecraft.getInstance().player;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (var slot : screen.getMenu().slots)
        {
            if (player != null && slot.container == player.getInventory())
                continue;
            minX = Math.min(minX, slot.x);
            minY = Math.min(minY, slot.y);
            maxX = Math.max(maxX, slot.x + 16);
            maxY = Math.max(maxY, slot.y + 16);
        }
        if (minX > maxX)
            return;
        var accessor = (ContainerScreenHoveredSlotAccessor) screen;
        int left = accessor.voidheart$leftPos() + minX - 1;
        int top = accessor.voidheart$topPos() + minY - 1;
        int columns = (maxX - minX + 2) / TabernacleShape.CELL;
        int rows = (maxY - minY + 2) / TabernacleShape.CELL;
        if (teeth == null || teethColumns != columns || teethRows != rows)
        {
            teeth = TabernacleShape.grid(columns, rows, seed + flashes);
            teethColumns = columns;
            teethRows = rows;
        }

        // Above the slots and their items, in runs of one colour along each row
        graphics.nextStratum();
        for (int row = 0; row < rows; row++)
        {
            int start = 0;
            for (int column = 1; column <= columns; column++)
                if (column == columns || teeth[row * columns + column] != teeth[row * columns + start])
                {
                    int x = left + start * TabernacleShape.CELL;
                    int y = top + row * TabernacleShape.CELL;
                    graphics.fill(x, y, left + column * TabernacleShape.CELL, y + TabernacleShape.CELL, teeth[row * columns + start]);
                    start = column;
                }
        }
    }

    private static final class Peek
    {
        final BlockPos           pos;
        final @Nullable BlockPos partner;
        final Direction          facing;
        final Vec3               eyes;
        int   startedAt;
        int   endedAt = -1;
        int   endTicks;
        float angleAtEnd;

        Peek(BlockPos pos, @Nullable BlockPos partner, Direction facing, Vec3 eyes)
        {
            this.pos = pos;
            this.partner = partner;
            this.facing = facing;
            this.eyes = eyes;
        }

        boolean covers(BlockPos at)
        {
            return pos.equals(at) || at.equals(partner);
        }

        /**
         * How far the lid stands open at this time, in degrees: easing up to its crack, then down to shut once it ends.
         */
        float angle(float time)
        {
            if (endedAt < 0)
            {
                float rise = Mth.clamp((time - startedAt) / RISE_TICKS, 0, 1);
                return LID_DEGREES * rise * rise * (3 - 2 * rise);
            }
            if (endTicks <= 0)
                return 0;
            return angleAtEnd * (1 - Mth.clamp((time - endedAt) / endTicks, 0, 1));
        }
    }
}
