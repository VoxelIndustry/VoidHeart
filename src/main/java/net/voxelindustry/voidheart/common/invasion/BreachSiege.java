package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * What players have done toward closing one breach, kept with it: the harm on each rib, which ribs are broken, the Contravoid paid into the suture, when
 * it was last stirred, and how far a broken rib has regrown. Also the most ribs it may grow, fewer for a scarred node broken again.
 */
public final class BreachSiege
{
    public static final Codec<BreachSiege> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.listOf().optionalFieldOf("harm", List.of()).forGetter(BreachSiege::harmList),
            Codec.INT.optionalFieldOf("broken", 0).forGetter(BreachSiege::brokenMask),
            Codec.INT.optionalFieldOf("paid", 0).forGetter(BreachSiege::paid),
            Codec.LONG.optionalFieldOf("stirred_at", Long.MIN_VALUE).forGetter(BreachSiege::stirredAt),
            Codec.INT.optionalFieldOf("regrow_blocks", 0).forGetter(BreachSiege::regrowBlocks),
            Codec.LONG.optionalFieldOf("closing_since", -1L).forGetter(BreachSiege::closingSince),
            Codec.INT.optionalFieldOf("max_ribs", InvasionBalance.RIBS).forGetter(BreachSiege::maxRibs)
    ).apply(instance, BreachSiege::new));

    private final float[] harm = new float[InvasionBalance.RIBS];
    private int  brokenMask;
    private int  paid;
    private long stirredAt;
    private int  regrowBlocks;
    private long closingSince;
    private int  maxRibs;

    public BreachSiege()
    {
        this(List.of(), 0, 0, Long.MIN_VALUE, 0, -1, InvasionBalance.RIBS);
    }

    private BreachSiege(List<Float> harm, int brokenMask, int paid, long stirredAt, int regrowBlocks, long closingSince, int maxRibs)
    {
        // Saved values may be stale or hand-edited
        for (int rib = 0; rib < Math.min(harm.size(), this.harm.length); rib++)
        {
            float value = harm.get(rib);
            this.harm[rib] = Float.isFinite(value) ? Math.clamp(value, 0, InvasionBalance.RIB_HEALTH) : 0;
        }
        this.brokenMask = brokenMask & ((1 << InvasionBalance.RIBS) - 1);
        this.paid = Math.max(0, paid);
        this.stirredAt = stirredAt;
        this.regrowBlocks = Math.max(0, regrowBlocks);
        this.closingSince = Math.max(-1, closingSince);
        this.maxRibs = Math.clamp(maxRibs, 1, InvasionBalance.RIBS);
    }

    public float harm(int rib)
    {
        return rib >= 0 && rib < harm.length ? harm[rib] : 0;
    }

    /**
     * Harms a rib, whole or only partly standing.
     *
     * @param health how much harm it bears before it falls
     * @return whether it bore its last, for the caller to bring it down
     */
    boolean harm(int rib, float amount, float health)
    {
        if (rib < 0 || rib >= harm.length || !(amount > 0))
            return false;
        harm[rib] = Math.min(InvasionBalance.RIB_HEALTH, harm[rib] + amount);
        return harm[rib] >= health;
    }

    void breakRib(int rib)
    {
        if (rib < 0 || rib >= harm.length)
            return;
        brokenMask |= 1 << rib;
        harm[rib] = 0;
    }

    void clearHarm(int rib)
    {
        if (rib >= 0 && rib < harm.length)
            harm[rib] = 0;
    }

    /**
     * @return whether any rib bore harm to mend
     */
    boolean mend()
    {
        boolean harmed = false;
        for (int rib = 0; rib < harm.length; rib++)
        {
            harmed |= harm[rib] > 0;
            harm[rib] = 0;
        }
        return harmed;
    }

    public boolean isBroken(int rib)
    {
        return rib >= 0 && rib < InvasionBalance.RIBS && (brokenMask & 1 << rib) != 0;
    }

    public int brokenMask()
    {
        return brokenMask;
    }

    void regrown(int rib)
    {
        brokenMask &= ~(1 << rib);
        regrowBlocks = 0;
    }

    public int paid()
    {
        return paid;
    }

    void pay(int amount)
    {
        paid = Math.max(0, paid + amount);
    }

    public long stirredAt()
    {
        return stirredAt;
    }

    void stir(long now)
    {
        stirredAt = now;
    }

    public int regrowBlocks()
    {
        return regrowBlocks;
    }

    void setRegrowBlocks(int blocks)
    {
        regrowBlocks = Math.max(0, blocks);
    }

    public long closingSince()
    {
        return closingSince;
    }

    public boolean isClosing()
    {
        return closingSince >= 0;
    }

    void startClosing(long now)
    {
        closingSince = now;
    }

    public int maxRibs()
    {
        return maxRibs;
    }

    void setMaxRibs(int maxRibs)
    {
        this.maxRibs = Math.clamp(maxRibs, 1, InvasionBalance.RIBS);
    }

    private List<Float> harmList()
    {
        var list = new ArrayList<Float>(harm.length);
        for (float value : harm)
            list.add(value);
        return list;
    }
}
