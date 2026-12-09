package net.voxelindustry.voidheart.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * A machine's hum while it works: a looping sound that follows its block entity, swells with how far the work has warmed up and fades out once it
 * stops, then stops itself. Its pitch may follow the work too.
 */
public final class MachineHum extends AbstractTickableSoundInstance
{
    // Volume gained or lost each tick on the way to the strength asked for, so the hum fades out over about half a second
    private static final float FADE = 0.1F;

    private static final Map<BlockEntity, MachineHum> PLAYING = new HashMap<>();

    private final BlockEntity    tile;
    private final DoubleSupplier strength;
    private final DoubleSupplier pitchOf;

    private MachineHum(BlockEntity tile, SoundEvent event, DoubleSupplier strength, DoubleSupplier pitchOf)
    {
        super(event, SoundSource.BLOCKS, RandomSource.create());
        this.tile = tile;
        this.strength = strength;
        this.pitchOf = pitchOf;
        pitch = (float) pitchOf.getAsDouble();
        looping = true;
        delay = 0;
        volume = 0.01F;
        var pos = tile.getBlockPos();
        x = pos.getX() + 0.5;
        y = pos.getY() + 0.5;
        z = pos.getZ() + 0.5;
    }

    /**
     * Called on each of the machine's client ticks: starts its hum once the strength is above zero.
     *
     * @param strength from 0, silent, to 1, the hum at full volume
     */
    public static void follow(BlockEntity tile, SoundEvent event, DoubleSupplier strength)
    {
        follow(tile, event, strength, () -> 1);
    }

    /**
     * @param pitchOf the pitch the hum follows, multiplying the one sounds.json gives its sound
     */
    public static void follow(BlockEntity tile, SoundEvent event, DoubleSupplier strength, DoubleSupplier pitchOf)
    {
        if (strength.getAsDouble() <= 0)
            return;
        // The sound manager can stop a hum without a last tick, on a resource reload or leaving the world, so one still listed may be gone
        var manager = Minecraft.getInstance().getSoundManager();
        PLAYING.values().removeIf(hum -> !manager.isActive(hum));
        if (PLAYING.containsKey(tile))
            return;
        var hum = new MachineHum(tile, event, strength, pitchOf);
        PLAYING.put(tile, hum);
        manager.play(hum);
    }

    /**
     * Forgets every hum, so none keeps a block entity, and with it a world, alive once the client has left that world.
     */
    public static void clear()
    {
        PLAYING.clear();
    }

    @Override
    public void tick()
    {
        if (tile.isRemoved() || tile.getLevel() != Minecraft.getInstance().level)
        {
            end();
            return;
        }

        var target = (float) Math.clamp(strength.getAsDouble(), 0, 1);
        volume = target > volume ? Math.min(target, volume + FADE) : Math.max(target, volume - FADE);
        pitch = (float) pitchOf.getAsDouble();
        if (target <= 0 && volume <= 0)
            end();
    }

    private void end()
    {
        PLAYING.remove(tile, this);
        stop();
    }

    @Override
    public boolean canStartSilent()
    {
        return true;
    }
}
