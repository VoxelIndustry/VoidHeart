package net.voxelindustry.voidheart.client.abomination.organ;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.concurrent.CompletableFuture;

/**
 * An organ's pipes sounding from its console, read from {@link OrganStream} rather than a file. It counts as looping so that its subtitle stays up while
 * it plays, though the stream itself decides when it ends.
 */
final class OrganSound extends AbstractTickableSoundInstance
{
    private final OrganStream stream;

    OrganSound(BlockPos console, OrganStream stream)
    {
        super(VoidHeartSounds.ORGAN_PIPES, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.stream = stream;
        x = console.getX() + 0.5;
        y = console.getY() + 0.5;
        z = console.getZ() + 0.5;
        looping = true;
        attenuation = Attenuation.LINEAR;
    }

    OrganStream stream()
    {
        return stream;
    }

    void end()
    {
        stream.drop();
        stop();
    }

    @Override
    public void tick()
    {
    }

    @Override
    public boolean canStartSilent()
    {
        return true;
    }

    @Override
    public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, Identifier id, boolean repeatInstantly)
    {
        return CompletableFuture.completedFuture(stream);
    }
}
