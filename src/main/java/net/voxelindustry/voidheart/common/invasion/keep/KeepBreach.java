package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One node broken as a keep: where it stands, when it broke, the seed its fortress is laid from, its clock and the outposts it holds.
 */
public final class KeepBreach
{
    public static final Codec<KeepBreach> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("node").forGetter(KeepBreach::node),
            Codec.INT.fieldOf("x").forGetter(KeepBreach::x),
            Codec.INT.fieldOf("z").forGetter(KeepBreach::z),
            Codec.LONG.fieldOf("broke_at").forGetter(KeepBreach::brokeAt),
            Codec.LONG.fieldOf("seed").forGetter(KeepBreach::seed),
            Codec.DOUBLE.optionalFieldOf("progress", 0D).forGetter(KeepBreach::progress),
            Codec.INT.optionalFieldOf("outposts", 0).forGetter(KeepBreach::outposts)
    ).apply(instance, KeepBreach::new));

    private final long node;
    private final int  x;
    private final int  z;
    private final long brokeAt;
    private final long seed;
    private double progress;
    private int    outposts;

    public KeepBreach(long node, int x, int z, long brokeAt, long seed, double progress, int outposts)
    {
        this.node = node;
        this.x = x;
        this.z = z;
        this.brokeAt = brokeAt;
        this.seed = seed;
        this.progress = Double.isFinite(progress) ? Math.max(0, progress) : 0;
        this.outposts = Math.max(0, outposts);
    }

    public long node()
    {
        return node;
    }

    public int x()
    {
        return x;
    }

    public int z()
    {
        return z;
    }

    public long brokeAt()
    {
        return brokeAt;
    }

    public long seed()
    {
        return seed;
    }

    /**
     * Minutes on its clock.
     */
    public double progress()
    {
        return progress;
    }

    public void setProgress(double progress)
    {
        this.progress = Double.isFinite(progress) ? Math.max(0, progress) : 0;
    }

    public int outposts()
    {
        return outposts;
    }

    public KeepStage stage()
    {
        return KeepClock.stage(progress);
    }
}
