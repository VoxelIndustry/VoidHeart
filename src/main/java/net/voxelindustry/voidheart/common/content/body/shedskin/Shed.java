package net.voxelindustry.voidheart.common.content.body.shedskin;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Where a player is with their skin: out of it since a game tick, {@code skin} the entity it is, or in another that settles since then. */
public record Shed(int skin, long since)
{
    public static final int NONE = -1;

    public static final int LASTS = 400, WARNS = 100, SETTLES = 1200;

    public static final StreamCodec<ByteBuf, Shed> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Shed::skin,
            ByteBufCodecs.VAR_LONG, Shed::since,
            Shed::new);

    public static Shed settling(long now)
    {
        return new Shed(NONE, now);
    }

    public boolean out()
    {
        return skin != NONE;
    }

    /** Whether another skin is on, but not yet one that comes off. */
    public boolean settles(long now)
    {
        return !out() && now - since < SETTLES;
    }

    public boolean warns(long now)
    {
        return out() && now - since == LASTS - WARNS;
    }

    public boolean spent(long now)
    {
        return out() && now - since >= LASTS;
    }
}
