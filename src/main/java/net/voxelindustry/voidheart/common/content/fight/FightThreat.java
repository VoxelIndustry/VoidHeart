package net.voxelindustry.voidheart.common.content.fight;

import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Whom a boss goes after in a party. A player's threat is the damage they dealt it over the last {@link #WINDOW} ticks. The boss keeps each target for
 * at least {@link #MIN_HOLD} ticks, and only turns to another player once their threat beats its target's by {@link #SWITCH_MARGIN}. So one player
 * can't hug it while the rest hit freely, nor can the last blow swing an attack already winding up. While nobody's blows count, it goes after the
 * player it would have before, such as the nearest. Pure, so it can be tested without a world.
 */
public final class FightThreat
{
    /** How long a blow keeps counting towards its player's threat. */
    public static final long   WINDOW        = 20 * 6;
    /** The least time the boss keeps a target before it may turn to another. */
    public static final long   MIN_HOLD      = 20 * 3;
    /** How far another player's threat must beat the target's to draw the boss to them. */
    public static final double SWITCH_MARGIN = 1.3;

    private record Blow(long tick, double damage)
    {
    }

    private final Map<UUID, ArrayDeque<Blow>> blows = new HashMap<>();
    private @Nullable UUID current;
    private long          since;

    /** Counts a blow a player dealt the boss. */
    public void add(UUID player, double damage, long tick)
    {
        if (damage > 0)
            blows.computeIfAbsent(player, key -> new ArrayDeque<>()).addLast(new Blow(tick, damage));
    }

    /** The damage the player dealt over the last {@link #WINDOW} ticks. */
    public double threatOf(UUID player, long tick)
    {
        var dealt = blows.get(player);
        if (dealt == null)
            return 0;
        while (!dealt.isEmpty() && tick - dealt.peekFirst().tick() > WINDOW)
            dealt.removeFirst();
        if (dealt.isEmpty())
        {
            blows.remove(player);
            return 0;
        }
        return dealt.stream().mapToDouble(Blow::damage).sum();
    }

    /**
     * Picks the boss's target among the players it may go after.
     *
     * @param candidates the players it may go after, the one it would pick without threat first, such as the nearest
     * @return the player it goes after, or null when there's none
     */
    public @Nullable UUID choose(List<UUID> candidates, long tick)
    {
        if (candidates.isEmpty())
        {
            current = null;
            return null;
        }
        UUID best = candidates.getFirst();
        double bestThreat = threatOf(best, tick);
        for (var candidate : candidates)
        {
            double threat = threatOf(candidate, tick);
            if (threat > bestThreat)
            {
                best = candidate;
                bestThreat = threat;
            }
        }

        // Nobody's blows count: it goes after whom it would without threat, at once, as it did before threat
        if (current == null || !candidates.contains(current) || bestThreat == 0)
            return turnTo(best, tick);
        if (tick - since < MIN_HOLD || best.equals(current))
            return current;
        if (bestThreat > threatOf(current, tick) * SWITCH_MARGIN)
            return turnTo(best, tick);
        return current;
    }

    /**
     * The boss turned to this player of its own accord, as a boss that won't chase one player for long does: they are its target from now, held for
     * {@link #MIN_HOLD} ticks as any other turn.
     */
    public void follow(UUID player, long tick)
    {
        turnTo(player, tick);
    }

    private UUID turnTo(UUID player, long tick)
    {
        if (!player.equals(current))
        {
            current = player;
            since = tick;
        }
        return player;
    }

    /** The player it goes after, as last chosen. */
    public @Nullable UUID current()
    {
        return current;
    }

    /** The fight is over: nobody's blows count any more. */
    public void reset()
    {
        blows.clear();
        current = null;
    }
}
