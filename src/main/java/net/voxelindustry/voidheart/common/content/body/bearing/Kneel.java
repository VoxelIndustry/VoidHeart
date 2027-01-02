package net.voxelindustry.voidheart.common.content.body.bearing;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/** A creature going down on its knees since a game tick, or getting up again since then, from as far down as it had got. */
public record Kneel(long since, boolean rising, float from)
{
    public static final int FALLS = 10, BOWS = 20, RISES = 12;
    private static final float BOWS_AFTER = 7, LIFTS = 7, STANDS_AFTER = 3;

    public static final StreamCodec<ByteBuf, Kneel> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Kneel::since,
            ByteBufCodecs.BOOL, Kneel::rising,
            ByteBufCodecs.FLOAT, Kneel::from,
            Kneel::new);

    public static Kneel down(long since)
    {
        return new Kneel(since, false, 0);
    }

    public Kneel up(long since)
    {
        return rising ? this : new Kneel(since, true, knees(since));
    }

    /** How far down it is, from 0 on its feet to 1 on its knees. */
    public float knees(double now)
    {
        return rising ? from * (1 - eased(now, STANDS_AFTER, RISES)) : eased(now, 0, FALLS);
    }

    public float bows(double now)
    {
        return rising ? from * (1 - eased(now, 0, LIFTS)) : eased(now, BOWS_AFTER, BOWS);
    }

    public boolean over(long now)
    {
        return rising && now - since >= RISES;
    }

    private float eased(double now, float starts, float ends)
    {
        return Mth.smoothstep(Math.clamp((float) (now - since - starts) / (ends - starts), 0, 1));
    }
}
