package net.voxelindustry.voidheart.common.invasion.keep.apostle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What a keep remembers of its Apostle: when the next may manifest, and which parts of its hall stood turned when last saved, so they are put back if the
 * world closed while it was folded.
 */
public final class ApostleRecord
{
    public static final Codec<ApostleRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("next_at", 0L).forGetter(ApostleRecord::nextAt),
            Codec.INT.optionalFieldOf("unmade", 0).forGetter(ApostleRecord::unmade)
    ).apply(instance, ApostleRecord::new));

    private long nextAt;
    private int  unmade;

    public ApostleRecord()
    {
        this(0, 0);
    }

    public ApostleRecord(long nextAt, int unmade)
    {
        this.nextAt = nextAt;
        this.unmade = unmade;
    }

    /** The game time from which the next may manifest. */
    public long nextAt()
    {
        return nextAt;
    }

    public void setNextAt(long nextAt)
    {
        this.nextAt = nextAt;
    }

    /** A bit for each unit of {@link HallUnmaking} not standing as the plan has it. */
    public int unmade()
    {
        return unmade;
    }

    public void setUnmade(int unmade)
    {
        this.unmade = unmade;
    }
}
