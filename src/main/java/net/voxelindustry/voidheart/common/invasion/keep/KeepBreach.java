package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleRecord;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.LongStream;

/**
 * One node broken as a keep: where it stands, when it broke, the seed its fortress is laid from, its clock and the outposts it holds.
 */
public final class KeepBreach
{
    /** A base not yet found, before the keep's ground was first loaded. */
    public static final int NO_BASE = Integer.MIN_VALUE;
    /** Ley node ids take the low 60 bits; an outpost's id carries its slot past them, beside its keep's node. */
    private static final int  SLOT_SHIFT = 60;
    private static final long NODE_MASK  = (1L << SLOT_SHIFT) - 1;
    /** How many outposts one keep can hold at once, by slot. */
    public static final int   SLOTS      = 7;

    /** When its last sortie set out and how many of it are still out, loaded or not, saved flat beside its other fields. */
    private static final MapCodec<long[]> SORTIE = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.LONG.optionalFieldOf("last_sortie", 0L).forGetter(sortie -> sortie[0]),
            Codec.LONG.optionalFieldOf("sortie_out", 0L).forGetter(sortie -> sortie[1])
    ).apply(instance, (last, out) -> new long[] { last, out }));

    public static final Codec<KeepBreach> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("node").forGetter(KeepBreach::node),
            Codec.INT.fieldOf("x").forGetter(KeepBreach::x),
            Codec.INT.fieldOf("z").forGetter(KeepBreach::z),
            Codec.LONG.fieldOf("broke_at").forGetter(KeepBreach::brokeAt),
            Codec.LONG.fieldOf("seed").forGetter(KeepBreach::seed),
            Codec.DOUBLE.optionalFieldOf("progress", 0D).forGetter(KeepBreach::progress),
            Codec.INT.optionalFieldOf("outposts", 0).forGetter(KeepBreach::outposts),
            Codec.INT.optionalFieldOf("base", NO_BASE).forGetter(KeepBreach::base),
            Codec.INT.optionalFieldOf("raised", 0).forGetter(KeepBreach::raised),
            // A stream is read once, so the field is optional with no shared default
            Codec.LONG_STREAM.optionalFieldOf("garrison").forGetter(keep -> Optional.of(LongStream.of(keep.garrison))),
            Codec.LONG.optionalFieldOf("last_reman", 0L).forGetter(KeepBreach::lastReman),
            SORTIE.forGetter(keep -> new long[] { keep.lastSortie, keep.sortieOut }),
            KeepHold.CODEC.optionalFieldOf("hold").forGetter(keep -> Optional.of(keep.hold)),
            Codec.DOUBLE.optionalFieldOf("next_outpost", 0D).forGetter(KeepBreach::nextOutpost),
            ApostleRecord.CODEC.optionalFieldOf("apostle").forGetter(keep -> Optional.of(keep.apostle)),
            Codec.LONG_STREAM.optionalFieldOf("wyverns").forGetter(keep -> Optional.of(LongStream.of(keep.wyverns)))
    ).apply(instance, (node, x, z, brokeAt, seed, progress, outposts, base, raised, garrison, lastReman, sortie, hold, nextOutpost, apostle, wyverns) ->
    {
        var keep = new KeepBreach(node, x, z, brokeAt, seed, progress, outposts, base, raised);
        keep.hold = hold.orElseGet(KeepHold::new);
        keep.setNextOutpost(nextOutpost);
        keep.apostle = apostle.orElseGet(ApostleRecord::new);
        keep.garrison = garrison.map(LongStream::toArray).orElseGet(() -> new long[0]);
        keep.wyverns = wyverns.map(LongStream::toArray).orElseGet(() -> new long[0]);
        keep.lastReman = lastReman;
        keep.lastSortie = sortie[0];
        keep.sortieOut = (int) Math.max(0, sortie[1]);
        return keep;
    }));


    private final long node;
    private final int  x;
    private final int  z;
    private final long brokeAt;
    private final long seed;
    private double progress;
    private int    outposts;
    private int    base;
    private int    raised;
    private long[] garrison = new long[0];
    private long[] wyverns  = new long[0];
    private long   lastReman;
    private long   lastSortie;
    private int    sortieOut;
    private KeepHold hold = new KeepHold();
    private double nextOutpost;
    private ApostleRecord apostle = new ApostleRecord();
    /** Its plan, held while it stands so that many sites never push each other's out of the shared caches; unsaved. */
    private KeepPlan plan;
    /** Since when someone has stood within its sorties' reach, unsaved: -1 while nobody does. */
    private long   noticedFrom = -1;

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

    /** The id an outpost of a keep holds in a slot, from 0 to {@link #SLOTS} less one. */
    public static long outpostId(long keepNode, int slot)
    {
        return keepNode & NODE_MASK | (long) (slot + 1) << SLOT_SHIFT;
    }

    /** Whether this is one of a keep's outposts rather than a keep. */
    public boolean isOutpost()
    {
        return node >>> SLOT_SHIFT != 0;
    }

    /** The node of the keep it serves: its own for a keep. */
    public long keepNode()
    {
        return node & NODE_MASK;
    }

    /** Which of its keep's slots an outpost holds, or -1 for a keep. */
    public int slot()
    {
        return (int) (node >>> SLOT_SHIFT) - 1;
    }

    /** The fortress it raises: a keep's, or an outpost's smaller one. */
    public KeepPlan plan()
    {
        if (plan == null)
            plan = isOutpost() ? KeepPlan.outpost(seed) : KeepPlan.of(seed);
        return plan;
    }

    /** Minutes on its clock from which a keep plants its next outpost. */
    public double nextOutpost()
    {
        return nextOutpost;
    }

    public void setNextOutpost(double nextOutpost)
    {
        this.nextOutpost = Double.isFinite(nextOutpost) ? Math.max(0, nextOutpost) : 0;
    }

    public void setOutposts(int outposts)
    {
        this.outposts = Math.max(0, outposts);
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

    /**
     * What it remembers of each post of its plan, as {@code KeepGarrison} reads it.
     */
    public long[] garrison()
    {
        return garrison;
    }

    public void setPost(int index, long state)
    {
        if (index < 0)
            return;
        if (index >= garrison.length)
            garrison = Arrays.copyOf(garrison, index + 1);
        garrison[index] = state;
    }

    public void clearGarrison()
    {
        garrison = new long[0];
        wyverns = new long[0];
        lastReman = 0;
    }

    /** What it remembers of a bay of its hangar, as {@code WyvernBays} reads it. */
    public long wyvern(int bay)
    {
        return bay >= 0 && bay < wyverns.length ? wyverns[bay] : 0;
    }

    public void setWyvern(int bay, long state)
    {
        if (bay < 0)
            return;
        if (bay >= wyverns.length)
            wyverns = Arrays.copyOf(wyverns, bay + 1);
        wyverns[bay] = state;
    }

    /**
     * The game time it last manned a post whose troop had fallen.
     */
    public long lastReman()
    {
        return lastReman;
    }

    public void setLastReman(long lastReman)
    {
        this.lastReman = lastReman;
    }

    /** When its last sortie set out. */
    public long lastSortie()
    {
        return lastSortie;
    }

    public void setLastSortie(long lastSortie)
    {
        this.lastSortie = lastSortie;
    }

    /** How many of its last sortie are still out, loaded or not: counted as it sets out, and down as each is killed or falls back into the keep. */
    public int sortieOut()
    {
        return sortieOut;
    }

    public void setSortieOut(int sortieOut)
    {
        this.sortieOut = Math.max(0, sortieOut);
    }

    /** What it remembers of its Apostle. */
    public ApostleRecord apostle()
    {
        return apostle;
    }

    /** The fight for its top chamber. */
    public KeepHold hold()
    {
        return hold;
    }

    public long noticedFrom()
    {
        return noticedFrom;
    }

    public void setNoticedFrom(long noticedFrom)
    {
        this.noticedFrom = noticedFrom;
    }

    public KeepStage stage()
    {
        return KeepClock.stage(progress);
    }
}
