package net.voxelindustry.voidheart.common.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How many dungeons of each kind have been handed out, who has come into each and what still waits to reinforce them.
 * World generation never reads this: what a dungeon holds as it generates comes from where it lies.
 */
public final class VoidDungeonState extends SavedData
{
    /**
     * A reinforcement planned but not yet in the world, as one of a wave's placements: it takes shape once no one is near enough to see it.
     */
    public record Pending(int wave, int index)
    {
        public static final Codec<Pending> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("wave").forGetter(Pending::wave),
                Codec.INT.fieldOf("index").forGetter(Pending::index)
        ).apply(instance, Pending::new));
    }

    public static final Codec<VoidDungeonState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("next_index").forGetter(state -> state.nextIndexByRow),
            Codec.unboundedMap(Codec.STRING, DungeonParty.CODEC).optionalFieldOf("parties", Map.of()).forGetter(state -> state.parties),
            Codec.unboundedMap(Codec.STRING, Pending.CODEC.listOf()).optionalFieldOf("pending", Map.of()).forGetter(state -> state.pending)
    ).apply(instance, VoidDungeonState::new));

    public static final SavedDataType<VoidDungeonState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "dungeon_storage"),
            VoidDungeonState::new,
            CODEC,
            null);

    private final Map<String, Integer> nextIndexByRow;
    private final Map<String, DungeonParty> parties;
    private final Map<String, List<Pending>> pending;

    public VoidDungeonState()
    {
        this(Map.of(), Map.of(), Map.of());
    }

    private VoidDungeonState(Map<String, Integer> nextIndexByRow, Map<String, DungeonParty> parties, Map<String, List<Pending>> pending)
    {
        this.nextIndexByRow = new HashMap<>(nextIndexByRow);
        this.parties = new HashMap<>(parties);
        this.pending = new HashMap<>();
        pending.forEach((key, mobs) -> this.pending.put(key, new ArrayList<>(mobs)));
    }

    public DungeonAddress allocate(DungeonSize size, DungeonTheme theme, int difficulty)
    {
        var first = new DungeonAddress(size, theme, difficulty, 0);
        var row = String.valueOf(first.row());
        int index = nextIndexByRow.getOrDefault(row, 0);
        nextIndexByRow.put(row, index + 1);
        setDirty();
        return new DungeonAddress(size, theme, difficulty, index);
    }

    public @Nullable DungeonParty party(DungeonAddress address)
    {
        return parties.get(key(address));
    }

    public DungeonParty updateParty(DungeonAddress address, int planned, UnaryOperator<DungeonParty> change)
    {
        var after = change.apply(parties.getOrDefault(key(address), DungeonParty.fresh(planned)));
        parties.put(key(address), after);
        setDirty();
        return after;
    }

    public List<Pending> pending(DungeonAddress address)
    {
        return pending.getOrDefault(key(address), List.of());
    }

    public Map<DungeonAddress, List<Pending>> allPending()
    {
        var all = new HashMap<DungeonAddress, List<Pending>>();
        pending.forEach((key, mobs) ->
        {
            var address = address(key);
            if (address != null && !mobs.isEmpty())
                all.put(address, mobs);
        });
        return all;
    }

    public void addPending(DungeonAddress address, List<Pending> mobs)
    {
        pending.computeIfAbsent(key(address), key -> new ArrayList<>()).addAll(mobs);
        setDirty();
    }

    public void removePending(DungeonAddress address, Pending mob)
    {
        var mobs = pending.get(key(address));
        if (mobs != null && mobs.remove(mob))
        {
            if (mobs.isEmpty())
                pending.remove(key(address));
            setDirty();
        }
    }

    public void forget(DungeonAddress address)
    {
        if (parties.remove(key(address)) != null | pending.remove(key(address)) != null)
            setDirty();
    }

    private static String key(DungeonAddress address)
    {
        return address.origin().getX() + "," + address.origin().getZ();
    }

    private static @Nullable DungeonAddress address(String key)
    {
        var parts = key.split(",");
        try
        {
            return parts.length == 2 ? DungeonAddress.at(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])) : null;
        } catch (IllegalArgumentException e)
        {
            return null;
        }
    }
}
