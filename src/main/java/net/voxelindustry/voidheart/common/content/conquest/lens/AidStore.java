package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.Codec;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The essence a player's tables keep for the rites of a war, enough to cast each of them twice. */
public final class AidStore
{
    public static final int CASTS = 2;

    static final Codec<AidStore> CODEC = Codec.unboundedMap(Doctrine.byName(Aid.values()), Codec.INT).xmap(AidStore::new, store -> store.kept);

    private final Map<Aid, Integer> kept = new EnumMap<>(Aid.class);

    public AidStore()
    {
    }

    private AidStore(Map<Aid, Integer> kept)
    {
        this.kept.putAll(kept);
    }

    public int amount(Aid aid)
    {
        return kept.getOrDefault(aid, 0);
    }

    /** By rite, in the order they are listed. */
    public List<Integer> amounts()
    {
        return Arrays.stream(Aid.values()).map(this::amount).toList();
    }

    public int room(EssenceType essence)
    {
        var aid = Aid.of(essence);
        return aid == null ? 0 : aid.price * CASTS - amount(aid);
    }

    public int pour(EssenceType essence, int amount)
    {
        int taken = Math.clamp(amount, 0, room(essence));
        if (taken > 0)
            kept.merge(Aid.of(essence), taken, Integer::sum);
        return taken;
    }

    public boolean ready(Aid aid)
    {
        return amount(aid) >= aid.price;
    }

    /** @return false when there isn't enough for one */
    public boolean spend(Aid aid)
    {
        if (!ready(aid))
            return false;
        kept.merge(aid, -aid.price, Integer::sum);
        return true;
    }

    /** Fills it whole, for review. */
    public void fill()
    {
        for (var aid : Aid.values())
            kept.put(aid, aid.price * CASTS);
    }
}
