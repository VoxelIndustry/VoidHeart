package net.voxelindustry.voidheart.client.abomination.organ;

import net.minecraft.client.sounds.AudioStream;
import org.jspecify.annotations.Nullable;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;

/**
 * Hands an organ's mixer to the sound engine a tick's worth of samples at a time, until the mixer falls silent or another stream takes it over. The
 * engine keeps reading a stream it has stopped once more before letting it go, so a replaced stream reads nothing.
 */
final class OrganStream implements AudioStream
{
    private static final AudioFormat FORMAT = new AudioFormat(OrganMixer.RATE, 16, 1, true, false);

    private final OrganMixer mixer;
    private final float[]    chunk = new float[OrganMixer.SAMPLES_A_TICK];

    private volatile boolean dropped;

    OrganStream(OrganMixer mixer)
    {
        this.mixer = mixer;
    }

    void drop()
    {
        dropped = true;
    }

    @Override
    public AudioFormat getFormat()
    {
        return FORMAT;
    }

    @Override
    public @Nullable ByteBuffer read(int expectedSize)
    {
        if (dropped || !mixer.render(chunk))
            return null;
        var buffer = BufferUtils.createByteBuffer(chunk.length * Short.BYTES);
        for (float sample : chunk)
            buffer.putShort((short) Math.round(sample * Short.MAX_VALUE));
        return buffer.flip();
    }

    @Override
    public void close()
    {
        dropped = true;
    }
}
