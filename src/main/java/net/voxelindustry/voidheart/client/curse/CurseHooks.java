package net.voxelindustry.voidheart.client.curse;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.SignText;
import org.jspecify.annotations.Nullable;

/**
 * Where the game's own drawing asks the running curse whether it changes what the afflicted player sees. Called from mixins, so each answer is cheap and
 * leaves things as they are when no curse runs.
 */
public final class CurseHooks
{
    private CurseHooks()
    {
    }

    /**
     * The name shown over the hotbar for the item just selected, or null to show the item's own.
     */
    public static @Nullable Component selectedItemName()
    {
        var curse = CurseDirector.active();
        return curse == null ? null : curse.selectedItemName();
    }

    public static float shownHealth(float real)
    {
        var curse = CurseDirector.active();
        return curse == null ? real : curse.shownHealth(real);
    }

    public static float shownAbsorption(float real)
    {
        var curse = CurseDirector.active();
        return curse == null ? real : curse.shownAbsorption(real);
    }

    /**
     * The player's hurt cooldown as the health bar reads it, to decide whether a change it shows blinks as a blow does.
     */
    public static int hurtCooldown(int real)
    {
        var curse = CurseDirector.active();
        return curse != null && curse.blinksHealth() ? Math.max(real, 1) : real;
    }

    /**
     * What one side of the sign at this position reads.
     */
    public static SignText signText(BlockPos pos, SignText text)
    {
        var curse = CurseDirector.active();
        return curse == null ? text : curse.signText(pos, text);
    }

    /**
     * How far the lid of the chest at this position stands open, before the renderer eases it.
     */
    public static float chestLid(BlockPos pos, float real)
    {
        var curse = CurseDirector.active();
        return curse == null ? real : curse.chestLid(pos, real);
    }

    public static int shownSleepTimer(int real)
    {
        var curse = CurseDirector.active();
        return curse == null ? real : curse.shownSleepTimer(real);
    }

    public static boolean hidesBedScreen()
    {
        var curse = CurseDirector.active();
        return curse != null && curse.hidesBedScreen();
    }

    /**
     * Whether a sleeping player keeps the pitch they turn to, rather than having it levelled every tick.
     */
    public static boolean turnsSleepingHead()
    {
        var curse = CurseDirector.active();
        return curse != null && curse.turnsSleepingHead();
    }

    public static float sleepingYaw(float bedYaw, float partialTicks)
    {
        var curse = CurseDirector.active();
        return curse == null ? bedYaw : curse.sleepingYaw(bedYaw, partialTicks);
    }

    public static float sleepingPitch(float bedPitch, float partialTicks)
    {
        var curse = CurseDirector.active();
        return curse == null ? bedPitch : curse.sleepingPitch(bedPitch, partialTicks);
    }

    /**
     * How loud a sound comes through, on top of its own volume.
     */
    public static float heard(@Nullable SoundInstance sound, SoundSource source)
    {
        var curse = CurseDirector.active();
        return curse == null ? 1 : curse.heard(sound, source);
    }

    public static boolean blackSky()
    {
        var curse = CurseDirector.active();
        return curse != null && curse.blackSky();
    }
}
