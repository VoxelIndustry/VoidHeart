package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One node broken as a keep: where it stands, when it broke, the seed its fortress is laid from, its clock and the outposts it holds.
 */
public final class KeepBreach
{
    /** A base not yet found, before the keep's ground was first loaded. */
    public static final int NO_BASE = Integer.MIN_VALUE;

    public static final Codec<KeepBreach> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("node").forGetter(KeepBreach::node),
            Codec.INT.fieldOf("x").forGetter(KeepBreach::x),
            Codec.INT.fieldOf("z").forGetter(KeepBreach::z),
            Codec.LONG.fieldOf("broke_at").forGetter(KeepBreach::brokeAt),
            Codec.LONG.fieldOf("seed").forGetter(KeepBreach::seed),
            Codec.DOUBLE.optionalFieldOf("progress", 0D).forGetter(KeepBreach::progress),
            Codec.INT.optionalFieldOf("outposts", 0).forGetter(KeepBreach::outposts),
            Codec.INT.optionalFieldOf("base", NO_BASE).forGetter(KeepBreach::base),
            Codec.INT.optionalFieldOf("raised", 0).forGetter(KeepBreach::raised)
    ).apply(instance, KeepBreach::new));


    private final long node;
    private final int  x;
    private final int  z;
    private final long brokeAt;
    private final long seed;
    private double progress;
    private int    outposts;
    private int    base;
    private int    raised;

    public KeepBreach(long node, int x, int z, long brokeAt, long seed, double progress, int outposts)
    {
        this(node, x, z, brokeAt, seed, progress, outposts, NO_BASE, 0);
    }

    public KeepBreach(long node, int x, int z, long brokeAt, long seed, double progress, int outposts, int base, int raised)
    {
        this.node = node;
        this.x = x;
        this.z = z;
        this.brokeAt = brokeAt;
        this.seed = seed;
        this.progress = Double.isFinite(progress) ? Math.max(0, progress) : 0;
        this.outposts = Math.max(0, outposts);
        this.base = base;
        this.raised = Math.max(0, raised);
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

    /**
     * The height feet stand at on its courtyard, found from the land round the tear the first time it was loaded, or {@link #NO_BASE}.
     */
    public int base()
    {
        return base;
    }

    public void setBase(int base)
    {
        this.base = base;
    }

    /**
     * How many of its fortress's pieces have risen, in the order its plan lists them.
     */
    public int raised()
    {
        return raised;
    }

    public void setRaised(int raised)
    {
        this.raised = Math.max(0, raised);
    }

    public KeepStage stage()
    {
        return KeepClock.stage(progress);
    }
}
