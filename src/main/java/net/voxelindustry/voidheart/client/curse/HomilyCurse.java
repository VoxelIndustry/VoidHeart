package net.voxelindustry.voidheart.client.curse;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;
import net.voxelindustry.voidheart.mixin.client.HudAccessor;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The game lies about the player, in its own words and its own type: their chat says they left, a subtitle names footsteps behind them that never sounded,
 * the name over the hotbar reads theirs, a sign nearby reads their name until they look straight at it, and last the chat says they fell out of the world.
 * The chat's lies take themselves back whenever the chat is opened, and all of them when it ends, so nothing is left to show anyone.
 */
public final class HomilyCurse extends ClientCurse
{
    public static final int LEFT_AT      = 100;
    public static final int SUBTITLE_AT  = 360;
    public static final int NAME_FROM    = 700;
    public static final int NAME_UNTIL   = 1000;
    public static final int SIGN_FROM    = 1000;
    public static final int SIGN_UNTIL   = 1500;
    public static final int DEATH_AT     = 1500;

    // The subtitle shown as vanilla shows a sound a few times over, from just behind
    private static final int    SUBTITLE_REPEATS  = 4;
    private static final int    SUBTITLE_EVERY    = 9;
    private static final double SUBTITLE_BEHIND   = 3;
    private static final String SUBTITLE          = "subtitles.block.generic.footsteps";

    // As long as vanilla shows the name of an item just picked
    private static final int NAME_TICKS = 40;

    private static final double SIGN_RANGE     = 20;
    private static final double SIGN_MIN_ANGLE = Math.toRadians(14);
    private static final double SIGN_MAX_ANGLE = Math.toRadians(58);
    private static final double SIGN_STARED    = Math.toRadians(7);
    private static final int    SIGN_LOOK_EVERY = 5;

    private final Set<Component> written = Collections.newSetFromMap(new IdentityHashMap<>());
    private int nameShownAt = -1;
    private @Nullable BlockPos sign;
    private boolean signSeen;
    private @Nullable Component name;
    private @Nullable Component plainName;

    public HomilyCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    public int lines()
    {
        return written.size();
    }

    public @Nullable BlockPos sign()
    {
        return sign;
    }

    public boolean signSeen()
    {
        return signSeen;
    }

    public boolean nameShown()
    {
        return nameShownAt >= 0;
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        name = player.getDisplayName();
        plainName = Component.literal(player.getName().getString());
        if (minecraft.gui.screen() instanceof ChatScreen)
            takeBack(minecraft);

        if (age == LEFT_AT)
            write(minecraft, Component.translatable("multiplayer.player.left", player.getDisplayName()).withStyle(ChatFormatting.YELLOW));
        if (age >= SUBTITLE_AT && age < SUBTITLE_AT + SUBTITLE_REPEATS * SUBTITLE_EVERY && (age - SUBTITLE_AT) % SUBTITLE_EVERY == 0)
            subtitle(minecraft, player);
        if (age >= NAME_FROM && age < NAME_UNTIL && nameShownAt < 0 && !player.getInventory().getSelectedItem().isEmpty())
        {
            nameShownAt = age;
            ((HudAccessor) minecraft.gui.hud).voidheart$setToolHighlightTimer(NAME_TICKS);
        }
        if (age >= SIGN_FROM && age < SIGN_UNTIL && !signSeen)
            watchSign(minecraft, player);
        if (age >= SIGN_UNTIL)
            sign = null;
        if (age == DEATH_AT)
            write(minecraft, Component.translatable("death.attack.outOfWorld", player.getDisplayName()));
    }

    private void write(Minecraft minecraft, Component line)
    {
        written.add(line);
        minecraft.gui.hud.getChat().addServerSystemMessage(line);
    }

    /**
     * Takes every line it wrote out of the chat and its history, as if they had never been.
     */
    private void takeBack(Minecraft minecraft)
    {
        if (written.isEmpty())
            return;
        var chat = (ChatComponentAccessor) minecraft.gui.hud.getChat();
        if (chat.voidheart$allMessages().removeIf(message -> written.contains(message.content())))
            chat.voidheart$refreshTrimmedMessages();
        written.clear();
    }

    private void subtitle(Minecraft minecraft, LocalPlayer player)
    {
        if (!minecraft.options.showSubtitles().get())
            return;
        var look = player.getLookAngle();
        var flat = new Vec3(look.x, 0, look.z);
        var behind = player.position().subtract(flat.lengthSqr() > 1.0E-4 ? flat.normalize().scale(SUBTITLE_BEHIND) : new Vec3(0, 0, SUBTITLE_BEHIND));
        // Never played, only announced
        var sound = new SimpleSoundInstance(SoundEvents.STONE_STEP, SoundSource.HOSTILE, 1, 1, random, behind.x, behind.y, behind.z);
        var events = new WeighedSoundEvents(SoundEvents.STONE_STEP.location(), SUBTITLE);
        ((HudAccessor) minecraft.gui.hud).voidheart$subtitleOverlay().onPlaySound(sound, events, 16);
    }

    private void watchSign(Minecraft minecraft, LocalPlayer player)
    {
        if (sign != null)
        {
            if (!(player.level().getBlockEntity(sign) instanceof SignBlockEntity))
                sign = null;
            else if (staredAt(minecraft, player, sign))
            {
                sign = null;
                signSeen = true;
            }
            return;
        }
        if (age % SIGN_LOOK_EVERY == 0)
            sign = findSign(player);
    }

    private static boolean staredAt(Minecraft minecraft, LocalPlayer player, BlockPos pos)
    {
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos))
            return true;
        return angleTo(player, pos) < SIGN_STARED;
    }

    /**
     * The nearest sign in clear sight, in the player's view but not where they look.
     */
    private static @Nullable BlockPos findSign(LocalPlayer player)
    {
        var level = player.level();
        int chunkX = SectionPos.blockToSectionCoord(player.getBlockX());
        int chunkZ = SectionPos.blockToSectionCoord(player.getBlockZ());
        int reach = Mth.ceil(SIGN_RANGE / 16);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        var eye = player.getEyePosition();
        for (int cx = chunkX - reach; cx <= chunkX + reach; cx++)
            for (int cz = chunkZ - reach; cz <= chunkZ + reach; cz++)
            {
                if (!level.hasChunk(cx, cz))
                    continue;
                for (var entity : level.getChunk(cx, cz).getBlockEntities().values())
                {
                    if (!(entity instanceof SignBlockEntity))
                        continue;
                    var pos = entity.getBlockPos();
                    double distance = eye.distanceTo(Vec3.atCenterOf(pos));
                    if (distance > SIGN_RANGE || distance >= bestDistance)
                        continue;
                    double angle = angleTo(player, pos);
                    if (angle < SIGN_MIN_ANGLE || angle > SIGN_MAX_ANGLE || !inSight(player, pos))
                        continue;
                    best = pos;
                    bestDistance = distance;
                }
            }
        return best;
    }

    private static double angleTo(LocalPlayer player, BlockPos pos)
    {
        var to = Vec3.atCenterOf(pos).subtract(player.getEyePosition());
        double length = to.length();
        if (length < 1.0E-3)
            return 0;
        return Math.acos(Mth.clamp(player.getLookAngle().dot(to) / length, -1, 1));
    }

    private static boolean inSight(LocalPlayer player, BlockPos pos)
    {
        var hit = player.level().clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(pos), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    @Override
    public @Nullable Component selectedItemName()
    {
        return nameShownAt >= 0 && age - nameShownAt < NAME_TICKS ? plainName : null;
    }

    @Override
    public SignText signText(BlockPos pos, SignText text)
    {
        if (plainName == null || !pos.equals(sign))
            return text;
        var lines = List.of(Component.empty(), plainName, Component.empty(), Component.empty());
        return new SignText(lines, lines, text.getColor(), text.hasGlowingText());
    }

    @Override
    protected void onEnd()
    {
        takeBack(Minecraft.getInstance());
    }
}
