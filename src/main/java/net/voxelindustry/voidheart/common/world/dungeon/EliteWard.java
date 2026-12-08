package net.voxelindustry.voidheart.common.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A warded elite's ward: the charges it held when last hit, and when that was. Charges regrow one at a time while it is left alone,
 * so the state only changes when it is struck.
 */
public record EliteWard(int charges, long lastHit)
{
    public static final EliteWard FULL = new EliteWard(DungeonBalance.WARD_CHARGES, 0);

    public static final Codec<EliteWard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("charges").forGetter(EliteWard::charges),
            Codec.LONG.fieldOf("last_hit").forGetter(EliteWard::lastHit)
    ).apply(instance, EliteWard::new));

    public static final StreamCodec<ByteBuf, EliteWard> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EliteWard::charges,
            ByteBufCodecs.VAR_LONG, EliteWard::lastHit,
            EliteWard::new);

    public int chargesAt(long now)
    {
        long regrown = Math.max(0, now - lastHit) / DungeonBalance.WARD_REGROWTH_TICKS;
        return (int) Math.min(DungeonBalance.WARD_CHARGES, charges + regrown);
    }

    public boolean turnsAside(long now)
    {
        return chargesAt(now) > 0;
    }

    /**
     * Struck now: a charge turns the hit aside if one is left. Either way the regrowth starts over.
     */
    public EliteWard struck(long now)
    {
        return new EliteWard(Math.max(0, chargesAt(now) - 1), now);
    }
}
