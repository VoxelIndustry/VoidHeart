package net.voxelindustry.voidheart.client.sound.last;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;

/** A {@link Tone} heard from nowhere, as the interface is. It counts as looping so that its subtitle stays up, though the tone itself decides when it ends. */
final class ToneSound extends AbstractTickableSoundInstance
{
    private static final AudioFormat FORMAT = new AudioFormat(Tone.RATE, 16, 1, true, false);

    private final Tone stream;

    ToneSound(SoundEvent event, Tone stream)
    {
        super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.stream = stream;
        looping = true;
        relative = true;
        attenuation = Attenuation.NONE;
    }

    void hush()
    {
        stream.hush();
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
        return CompletableFuture.completedFuture(new AudioStream()
        {
            private final float[]    chunk = new float[Tone.A_TICK];
            private volatile boolean closed;

            @Override
            public AudioFormat getFormat()
            {
                return FORMAT;
            }

            @Override
            public @Nullable ByteBuffer read(int expectedSize)
            {
                if (closed || !stream.renderTick(chunk))
                    return null;
                var buffer = BufferUtils.createByteBuffer(chunk.length * Short.BYTES);
                for (float sample : chunk)
                    buffer.putShort((short) Math.round(sample * Short.MAX_VALUE));
                return buffer.flip();
            }

            @Override
            public void close()
            {
                closed = true;
            }
        });
    }
}
