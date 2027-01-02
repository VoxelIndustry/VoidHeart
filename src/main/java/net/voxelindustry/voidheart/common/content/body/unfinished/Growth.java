package net.voxelindustry.voidheart.common.content.body.unfinished;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/** An organ on its way out of a body, and the one that withers and comes off to make room for it. Neither does anything meanwhile. */
public record Growth(long since, Optional<Organ> old)
{
    public static final int TICKS = 60;
    public static final int WITHERED = 20, FALLEN = 32;

    public static final StreamCodec<ByteBuf, Growth> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Growth::since,
            ByteBufCodecs.optional(Organ.STREAM_CODEC), Growth::old,
            Growth::new);

    public boolean over(long now)
    {
        return now - since >= TICKS;
    }

    /** How far the old one has withered at an age, from 0 to 1. */
    public static float withered(float age)
    {
        return Math.clamp(age / WITHERED, 0, 1);
    }

    /** How far the new one is out at an age, from 0 to 1. With nothing to wait for, it starts at once. */
    public float out(float age)
    {
        int starts = old.isPresent() ? WITHERED : 0;
        return Math.clamp((age - starts) / (TICKS - starts), 0, 1);
    }
}
