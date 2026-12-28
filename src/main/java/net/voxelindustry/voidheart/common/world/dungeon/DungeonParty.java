package net.voxelindustry.voidheart.common.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Who has come into one dungeon and how much of it has fallen. The first to arrive finds it as it generated; everyone after brings a wave of
 * reinforcements, until most of what it held is dead. Leaving and coming back brings nothing more. A creature a player made, or a pet of theirs that
 * fights, brings its own share of a wave the first time it comes in, even beside the first player.
 *
 * @param held      how many tracked mobs the dungeon has held: the plan's, then every wave's
 * @param killed    how many of those have died
 * @param creatures the made creatures and pets that have come in, which never count as players arriving
 */
public record DungeonParty(Set<UUID> arrivals, int held, int killed, int waves, Set<UUID> creatures)
{
    private static final Codec<Set<UUID>> UUID_SET = UUIDUtil.CODEC.listOf().xmap(HashSet::new, List::copyOf);

    public static final Codec<DungeonParty> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUID_SET.fieldOf("arrivals").forGetter(DungeonParty::arrivals),
            Codec.INT.fieldOf("held").forGetter(DungeonParty::held),
            Codec.INT.fieldOf("killed").forGetter(DungeonParty::killed),
            Codec.INT.fieldOf("waves").forGetter(DungeonParty::waves),
            UUID_SET.optionalFieldOf("creatures", Set.of()).forGetter(DungeonParty::creatures)
    ).apply(instance, DungeonParty::new));

    public DungeonParty
    {
        arrivals = Set.copyOf(arrivals);
        creatures = Set.copyOf(creatures);
    }

    public DungeonParty(Set<UUID> arrivals, int held, int killed, int waves)
    {
        this(arrivals, held, killed, waves, Set.of());
    }

    public static DungeonParty fresh(int planned)
    {
        return new DungeonParty(Set.of(), planned, 0, 0);
    }

    public boolean isCleared()
    {
        return held > 0 && killed >= held * DungeonBalance.CLEARED_SHARE;
    }

    /**
     * @return whether this arrival brings a wave: a newcomer, not the first, into a dungeon not yet cleared
     */
    public boolean bringsWave(UUID player)
    {
        return !arrivals.isEmpty() && !arrivals.contains(player) && !isCleared();
    }

    /**
     * @return whether this creature brings its share of a wave: its first time in, into a dungeon not yet cleared
     */
    public boolean bringsShare(UUID creature)
    {
        return !creatures.contains(creature) && !isCleared();
    }

    public DungeonParty arrive(UUID player)
    {
        var after = new HashSet<>(arrivals);
        after.add(player);
        return new DungeonParty(after, held, killed, waves, creatures);
    }

    public DungeonParty creatureArrives(UUID creature)
    {
        var after = new HashSet<>(creatures);
        after.add(creature);
        return new DungeonParty(arrivals, held, killed, waves, after);
    }

    /**
     * A wave whose mobs all took shape. Those that could not find room are left out of what the dungeon held.
     */
    public DungeonParty reinforced(int mobs)
    {
        return new DungeonParty(arrivals, held + mobs, killed, waves + 1, creatures);
    }

    public DungeonParty withdrawn(int mobs)
    {
        return new DungeonParty(arrivals, Math.max(killed, held - mobs), killed, waves, creatures);
    }

    public DungeonParty kill()
    {
        return new DungeonParty(arrivals, held, Math.min(held, killed + 1), waves, creatures);
    }
}
