package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;

import java.util.List;

/** @param turned the war it was last turned to, or {@link #FIRST} or {@link #DRIFT} */
public record DominionTable(int daylight, long turned)
{
    /** Turned to no war in particular, and to the worlds adrift. Wars are numbered from 1. */
    public static final long FIRST = 0, DRIFT = -1;

    public static final DominionTable PLAIN = new DominionTable(0, FIRST);

    public static final Codec<DominionTable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("daylight", 0).forGetter(DominionTable::daylight),
            Codec.LONG.optionalFieldOf("turned", FIRST).forGetter(DominionTable::turned)
    ).apply(instance, DominionTable::new));

    public int wars()
    {
        return 1 + Betterment.LENS.reached(daylight);
    }

    public boolean hasRoom(int fought)
    {
        return fought < wars();
    }

    /** @param fought how many of them keep another from being begun */
    public long shows(List<Long> wars, int fought)
    {
        if (wars.isEmpty() || turned == DRIFT && hasRoom(fought))
            return DRIFT;
        return wars.contains(turned) ? turned : wars.getFirst();
    }

    public DominionTable with(int daylight)
    {
        return new DominionTable(Betterment.LENS.clamp(daylight), turned);
    }

    public DominionTable turnedTo(long war)
    {
        return new DominionTable(daylight, war);
    }
}
