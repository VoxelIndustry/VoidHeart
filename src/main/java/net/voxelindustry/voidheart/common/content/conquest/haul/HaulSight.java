package net.voxelindustry.voidheart.common.content.conquest.haul;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The haul of a world that is taken, or all but, as players are told of it. */
public record HaulSight(int held, int asks, Stage stage, int pulled)
{
    public enum Stage
    {
        ASKS,
        READY,
        /** Called, with land that still owes to be paid for first. */
        PAYS,
        /** Called, with no room in the hold for what the land owes. */
        FULL,
        PULLS,
        SNAGGED,
        GONE;

            public boolean chained()
        {
            return this == PULLS || this == SNAGGED || this == GONE;
        }
    }

    public static final Codec<HaulSight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("held").forGetter(HaulSight::held),
            Codec.INT.fieldOf("asks").forGetter(HaulSight::asks),
            Codec.STRING.xmap(Stage::valueOf, Stage::name).fieldOf("stage").forGetter(HaulSight::stage),
            Codec.INT.fieldOf("pulled").forGetter(HaulSight::pulled)
    ).apply(instance, HaulSight::new));

    public static final StreamCodec<ByteBuf, HaulSight> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HaulSight::held,
            ByteBufCodecs.VAR_INT, HaulSight::asks,
            ByteBufCodecs.VAR_INT.map(index -> Stage.values()[index], Stage::ordinal), HaulSight::stage,
            ByteBufCodecs.VAR_INT, HaulSight::pulled,
            HaulSight::new);
}
