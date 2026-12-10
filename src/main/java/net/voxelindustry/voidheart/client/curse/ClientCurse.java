package net.voxelindustry.voidheart.client.curse;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.SignText;
import net.voxelindustry.voidheart.client.curse.sky.SkyFrame;
import net.voxelindustry.voidheart.common.curse.CursePayloads;
import org.jspecify.annotations.Nullable;

/**
 * What a curse makes the afflicted player perceive, for as long as it runs. Only their client knows about it.
 * Time stands still while the game is paused or frozen, so the state of a curse only changes in {@link #tick}.
 */
public abstract class ClientCurse
{
    protected final long         seed;
    protected final RandomSource random;
    protected final int          duration;

    protected int age;
    private boolean stopped;

    protected ClientCurse(long seed, int duration)
    {
        this.seed = seed;
        this.random = RandomSource.create(seed);
        this.duration = duration;
    }

    final void advance(Minecraft minecraft, LocalPlayer player)
    {
        tick(minecraft, player);
        age++;
    }

    final boolean isFinished()
    {
        return stopped || age >= duration;
    }

    protected final void stop()
    {
        stopped = true;
    }

    /**
     * Ends the curse early on both sides.
     */
    protected final void settle()
    {
        stop();
        ClientPlayNetworking.send(new CursePayloads.Settled(seed));
    }

    /**
     * Lets the server go on without this curse, which keeps running here until it stops itself.
     */
    protected final void release()
    {
        ClientPlayNetworking.send(new CursePayloads.Settled(seed));
    }

    /**
     * Age in ticks, for tests.
     */
    public final int age()
    {
        return age;
    }

    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
    }

    /**
     * Called when the curse is cut short or the player leaves, to let go of anything outliving a tick.
     */
    protected void onEnd()
    {
    }

    /**
     * Draws into the world, as {@code LevelRenderEvents.COLLECT_SUBMITS} would.
     */
    public void collectSubmits(LevelRenderContext context)
    {
    }

    /**
     * Draws onto the player's HUD, over the hotbar and below the chat.
     */
    public void extractHud(GuiGraphicsExtractor graphics, float partialTicks)
    {
    }

    /**
     * The name shown over the hotbar for the item just selected, or null to leave the item's own, see {@link CurseHooks}.
     */
    public @Nullable Component selectedItemName()
    {
        return null;
    }

    /**
     * The health the HUD shows for a player holding {@code real}, see {@link CurseHooks}.
     */
    public float shownHealth(float real)
    {
        return real;
    }

    public float shownAbsorption(float real)
    {
        return real;
    }

    /**
     * Whether the health bar blinks at any change it shows, as it does for a blow, though nothing struck.
     */
    public boolean blinksHealth()
    {
        return false;
    }

    /**
     * What one side of the sign at this position reads, see {@link CurseHooks}.
     */
    public SignText signText(BlockPos pos, SignText text)
    {
        return text;
    }

    /**
     * How far the lid of the chest at this position stands open, as its renderer reads it before easing, from 0 shut to 1 open.
     */
    public float chestLid(BlockPos pos, float real)
    {
        return real;
    }

    public void onContainerOpened(Minecraft minecraft, AbstractContainerScreen<?> screen)
    {
    }

    /**
     * Draws over a container screen, after everything in it.
     */
    public void extractOverContainer(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, float partialTicks)
    {
    }

    /**
     * The sleep timer the HUD's sleep overlay reads, from 0 to 100 as it darkens, then to 110 as it clears on waking.
     */
    public int shownSleepTimer(int real)
    {
        return real;
    }

    /**
     * Whether the screen shown in bed, with its button to leave it, is kept closed.
     */
    public boolean hidesBedScreen()
    {
        return false;
    }

    /**
     * Whether the player may turn their head in bed, see {@link #sleepingYaw}; the game otherwise levels a sleeper's pitch every tick.
     */
    public boolean turnsSleepingHead()
    {
        return false;
    }

    /**
     * Where the camera of a sleeping player turns, from where the bed turns it.
     */
    public float sleepingYaw(float bedYaw, float partialTicks)
    {
        return bedYaw;
    }

    public float sleepingPitch(float bedPitch, float partialTicks)
    {
        return bedPitch;
    }

    /**
     * How loud a sound of this source comes through, on top of its own volume.
     */
    public float heard(@Nullable SoundInstance sound, SoundSource source)
    {
        return 1;
    }

    /**
     * Whether the sky goes black: no sky colour, sun, moon, stars or clouds, and black fog.
     */
    public boolean blackSky()
    {
        return false;
    }

    /**
     * Whether the vanilla stars are hidden, because this curse draws them itself.
     */
    public boolean hidesStars()
    {
        return false;
    }

    /**
     * Writes this frame's uniforms and uploads meshes. No render pass is open here, unlike in {@link #drawSky}.
     */
    public void prepareSky(SkyRenderState state, SkyFrame frame)
    {
    }

    /**
     * Draws into the open sky pass, in front of the sky, sun and moon and behind everything else in the world.
     */
    public void drawSky(RenderPass renderPass, SkyFrame frame)
    {
    }
}
