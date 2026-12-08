package net.voxelindustry.voidheart.client.render.saltpits;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.saltpits.CartRun;
import net.voxelindustry.voidheart.common.content.saltpits.RunawayCart;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * The rumble that follows a runaway cart down its line, loud enough to carry round the bends before it comes into view, rising in pitch as it gathers
 * speed.
 */
public final class RunawayCartSound extends AbstractTickableSoundInstance
{
    private static final float MAX_VOLUME = 2.5F;
    private static final float MIN_PITCH = 0.6F;
    private static final float MAX_PITCH = 1.2F;

    private final RunawayCart cart;

    private RunawayCartSound(RunawayCart cart)
    {
        super(VoidHeartSounds.CART_RUMBLE, SoundSource.BLOCKS, RandomSource.create());
        this.cart = cart;
        looping = true;
        delay = 0;
        volume = 0.1F;
        x = cart.getX();
        y = cart.getY();
        z = cart.getZ();
    }

    public static void start(RunawayCart cart)
    {
        Minecraft.getInstance().getSoundManager().play(new RunawayCartSound(cart));
    }

    @Override
    public void tick()
    {
        if (cart.isRemoved())
        {
            stop();
            return;
        }
        float speed = Math.min(1, cart.speed() / (float) CartRun.MAX_SPEED);
        x = cart.getX();
        y = cart.getY();
        z = cart.getZ();
        volume = 0.4F + speed * (MAX_VOLUME - 0.4F);
        pitch = MIN_PITCH + speed * (MAX_PITCH - MIN_PITCH);
    }

    @Override
    public boolean canStartSilent()
    {
        return true;
    }
}
