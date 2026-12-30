package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Whether a docked tentacle's tip is held by the spire or swings loose, the ribs that clamped it broken, and since when, so that the server, which hangs
 * its valves on it, and every client see it work free and be caught again alike. Pure, so it is unit tested.
 *
 * @param since when it last changed, earlier if it changed again before it was done, or {@link Long#MIN_VALUE} for one held since it docked
 */
public record TentacleGrip(boolean loose, long since)
{
    public static final TentacleGrip HELD = new TentacleGrip(false, Long.MIN_VALUE);
    // How long its tip takes to work free, or to be drawn back in
    public static final int LOOSEN_TICKS = 40;

    public static final Codec<TentacleGrip> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("loose").forGetter(TentacleGrip::loose),
            Codec.LONG.fieldOf("since").forGetter(TentacleGrip::since)
    ).apply(instance, TentacleGrip::new));

    public static final StreamCodec<ByteBuf, TentacleGrip> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TentacleGrip::loose,
            ByteBufCodecs.LONG, TentacleGrip::since,
            TentacleGrip::new);

    /**
     * It let go or caught again at a time, going on from however far it had worked free or been drawn in, so its tip never jumps.
     */
    TentacleGrip turned(boolean loose, long now)
    {
        if (loose == this.loose)
            return this;
        int gone = since == Long.MIN_VALUE ? LOOSEN_TICKS : Math.clamp(now - since, 0, LOOSEN_TICKS);
        return new TentacleGrip(loose, now - (LOOSEN_TICKS - gone));
    }

    /**
     * How freely its tip swings at a time, from 0 held fast to 1 loose.
     */
    public float looseness(double now)
    {
        float t = since == Long.MIN_VALUE ? 1 : (float) Math.clamp((now - since) / LOOSEN_TICKS, 0, 1);
        float eased = t * t * (3 - 2 * t);
        return loose ? eased : 1 - eased;
    }
}
