package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

/** What a world keeps of the wars it won: it is watchful from the start of the next, and never heals of half the steeping it had. */
public record Past(int beaten, List<Double> steeped, Optional<Account> account)
{
    public static final Past NONE = new Past(0, List.of());

    static final double KEEPS = 0.5;

    public static final Codec<Past> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("beaten").forGetter(Past::beaten),
            Codec.DOUBLE.listOf().fieldOf("steeped").forGetter(Past::steeped),
            Account.CODEC.optionalFieldOf("account").forGetter(Past::account)
    ).apply(instance, Past::new));

    public Past
    {
        steeped = List.copyOf(steeped);
    }

    public Past(int beaten, List<Double> steeped)
    {
        this(beaten, steeped, Optional.empty());
    }

    public Past told(Optional<Account> account)
    {
        return new Past(beaten, steeped, account);
    }

    double steeped(int territory)
    {
        return territory < steeped.size() ? steeped.get(territory) : 0;
    }

    Alarm alarm()
    {
        return Alarm.values()[Math.clamp(beaten, 0, Alarm.values().length - 1)];
    }
}
