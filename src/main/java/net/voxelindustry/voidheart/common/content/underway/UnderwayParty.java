package net.voxelindustry.voidheart.common.content.underway;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Who has come into one section of a fort, and what of its reserve they brought, as a dungeon keeps its party. The first to arrive finds it as
 * it was built; each newcomer to a section not yet secured calls its next wave, until the reserve runs out. Leaving and coming back brings nothing.
 *
 * @param waves how many of its waves were called
 * @param owed  the units of called waves still to stand up, out of sight of everyone
 * @param stood the units of called waves that stood up: the section is only secured once they are wrecks too
 */
public record UnderwayParty(Set<UUID> arrivals, int waves, Set<Integer> owed, Set<Integer> stood)
{
    public static final UnderwayParty NONE = new UnderwayParty(Set.of(), 0, Set.of(), Set.of());

    public static final Codec<UnderwayParty> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.listOf().<Set<UUID>>xmap(HashSet::new, List::copyOf).optionalFieldOf("arrivals", Set.of()).forGetter(UnderwayParty::arrivals),
            Codec.INT.optionalFieldOf("waves", 0).forGetter(UnderwayParty::waves),
            Codec.INT.listOf().<Set<Integer>>xmap(TreeSet::new, List::copyOf).optionalFieldOf("owed", Set.of()).forGetter(UnderwayParty::owed),
            Codec.INT.listOf().<Set<Integer>>xmap(TreeSet::new, List::copyOf).optionalFieldOf("stood", Set.of()).forGetter(UnderwayParty::stood)
    ).apply(instance, UnderwayParty::new));

    public UnderwayParty
    {
        arrivals = Set.copyOf(arrivals);
        waves = Math.max(0, waves);
        owed = sorted(owed);
        stood = sorted(stood);
    }

    private static Set<Integer> sorted(Collection<Integer> units)
    {
        return java.util.Collections.unmodifiableSet(new TreeSet<>(units));
    }

    /**
     * @param secured whether the section is secured already
     * @param reserve how many waves the section holds
     * @return whether this arrival calls a wave: a newcomer, not the first, into a section not yet secured with a wave left in reserve
     */
    public boolean bringsWave(UUID player, boolean secured, int reserve)
    {
        return !arrivals.isEmpty() && !arrivals.contains(player) && !secured && waves < reserve;
    }

    public UnderwayParty arrive(UUID player)
    {
        var after = new HashSet<>(arrivals);
        after.add(player);
        return new UnderwayParty(after, waves, owed, stood);
    }

    /** Calls the next wave, owing those of its units that come. */
    public UnderwayParty called(Collection<Integer> units)
    {
        var after = new HashSet<>(owed);
        after.addAll(units);
        return new UnderwayParty(arrivals, waves + 1, after, stood);
    }

    /** One owed unit stood up. */
    public UnderwayParty stoodUp(int unit)
    {
        if (!owed.contains(unit))
            return this;
        var left = new HashSet<>(owed);
        left.remove(unit);
        var after = new HashSet<>(stood);
        after.add(unit);
        return new UnderwayParty(arrivals, waves, left, after);
    }

    /** One owed unit will never come: something took its post. */
    public UnderwayParty withdrawn(int unit)
    {
        var left = new HashSet<>(owed);
        left.remove(unit);
        return new UnderwayParty(arrivals, waves, left, stood);
    }

    /** Nothing still owed will come, as once all the section had is wrecked: the reserve was too late to stand with it. */
    public UnderwayParty withdrawnAll()
    {
        return new UnderwayParty(arrivals, waves, Set.of(), stood);
    }

    public boolean isBlank()
    {
        return arrivals.isEmpty() && waves == 0 && owed.isEmpty() && stood.isEmpty();
    }
}
