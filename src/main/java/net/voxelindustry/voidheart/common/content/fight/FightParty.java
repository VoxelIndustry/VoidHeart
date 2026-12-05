package net.voxelindustry.voidheart.common.content.fight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who is fighting a boss, so it can stand up to a party as it does to one player. A player is engaged while they hurt it or it hurts them, for
 * {@link #ENGAGE_WINDOW} ticks after. The party's size is the most players engaged at once since the fight began: it never shrinks while the fight
 * lasts, so a boss doesn't weaken when one player steps back or falls, and only {@link #reset()} brings it down. Pure, so it can be tested without a
 * world.
 */
public final class FightParty
{
    /** How long a player stays engaged after their last blow given or taken. */
    public static final long ENGAGE_WINDOW = 20 * 30;

    private record Saved(Map<UUID, Long> engaged, int peak, int fight)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("engaged", Map.of()).forGetter(Saved::engaged),
                Codec.INT.optionalFieldOf("peak", 0).forGetter(Saved::peak),
                Codec.INT.optionalFieldOf("fight", 0).forGetter(Saved::fight)
        ).apply(instance, Saved::new));
    }

    public static final Codec<FightParty> CODEC = Saved.CODEC.xmap(saved ->
    {
        var party = new FightParty();
        party.engaged.putAll(saved.engaged());
        party.peak = saved.peak();
        party.fight = saved.fight();
        return party;
    }, party -> new Saved(Map.copyOf(party.engaged), party.peak, party.fight));

    private final Map<UUID, Long> engaged = new HashMap<>();
    private int peak;
    /** Counts the fights it has seen end, so what a boss keeps for one fight can tell when the next began. */
    private int fight;
    /** Whom the boss goes after; short lived, so it isn't saved. */
    private final FightThreat threat = new FightThreat();

    public FightThreat threat()
    {
        return threat;
    }

    /**
     * Counts a blow between the boss and a player.
     *
     * @return whether the party grew, so the boss should be scaled up
     */
    public boolean engage(UUID player, long tick)
    {
        engaged.put(player, tick);
        int now = activeAt(tick);
        if (now <= peak)
            return false;
        peak = now;
        return true;
    }

    /** How many players are engaged at that tick. */
    public int activeAt(long tick)
    {
        return (int) engaged.values().stream().filter(last -> tick - last <= ENGAGE_WINDOW).count();
    }

    /** The players engaged at that tick. */
    public Set<UUID> engagedAt(long tick)
    {
        var now = new java.util.HashSet<UUID>();
        engaged.forEach((player, last) ->
        {
            if (tick - last <= ENGAGE_WINDOW)
                now.add(player);
        });
        return now;
    }

    /** Whether no one has fought the boss for a while, though someone did. */
    public boolean quietAt(long tick)
    {
        return peak > 0 && activeAt(tick) == 0;
    }

    /** The party the boss stands up to: never less than one. */
    public int size()
    {
        return Math.max(1, peak);
    }

    /** Everyone who fought it since the fight began, whether or not they still are. */
    public Set<UUID> participants()
    {
        return Set.copyOf(engaged.keySet());
    }

    /** The fight is over: the next one starts from no one. */
    public void reset()
    {
        engaged.clear();
        peak = 0;
        fight++;
        threat.reset();
    }

    /** Which fight this is: it changes each time a fight ends, however the reset came. */
    public int fight()
    {
        return fight;
    }

    public void copyFrom(FightParty other)
    {
        engaged.clear();
        engaged.putAll(other.engaged);
        peak = other.peak;
        fight = other.fight;
    }

    /** What a boss's health is multiplied by for a party: a share more for each player past the first. Less than linear by design. */
    public static double healthMultiplier(int size, double perMate)
    {
        return 1 + perMate * (Math.max(1, size) - 1);
    }
}
