package net.voxelindustry.voidheart.common.world.daedalus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonParty;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeonState.Pending;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Who has come into each district of the Daedalus, how much of it has fallen and what still waits to reinforce it, as a dungeon keeps its party.
 * Districts no one has walked into keep nothing here.
 */
public final class DaedalusPartyState extends SavedData
{
    public static final Codec<DaedalusPartyState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, DungeonParty.CODEC).optionalFieldOf("parties", Map.of()).forGetter(state -> state.parties),
            Codec.unboundedMap(Codec.STRING, Pending.CODEC.listOf()).optionalFieldOf("pending", Map.of()).forGetter(state -> state.pending)
    ).apply(instance, DaedalusPartyState::new));

    public static final SavedDataType<DaedalusPartyState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "daedalus_parties"),
            DaedalusPartyState::new,
            CODEC,
            null);

    private final Map<String, DungeonParty> parties;
    private final Map<String, List<Pending>> pending;

    public DaedalusPartyState()
    {
        this(Map.of(), Map.of());
    }

    private DaedalusPartyState(Map<String, DungeonParty> parties, Map<String, List<Pending>> pending)
    {
        this.parties = new HashMap<>(parties);
        this.pending = new HashMap<>();
        pending.forEach((key, mobs) -> this.pending.put(key, new ArrayList<>(mobs)));
    }

    public @Nullable DungeonParty party(DistrictPos pos)
    {
        return parties.get(key(pos));
    }

    public DungeonParty updateParty(DistrictPos pos, int planned, UnaryOperator<DungeonParty> change)
    {
        var after = change.apply(parties.getOrDefault(key(pos), DungeonParty.fresh(planned)));
        parties.put(key(pos), after);
        setDirty();
        return after;
    }

    public List<Pending> pending(DistrictPos pos)
    {
        return pending.getOrDefault(key(pos), List.of());
    }

    public Map<DistrictPos, List<Pending>> allPending()
    {
        var all = new HashMap<DistrictPos, List<Pending>>();
        pending.forEach((key, mobs) ->
        {
            var pos = pos(key);
            if (pos != null && !mobs.isEmpty())
                all.put(pos, mobs);
        });
        return all;
    }

    public void addPending(DistrictPos pos, List<Pending> mobs)
    {
        pending.computeIfAbsent(key(pos), key -> new ArrayList<>()).addAll(mobs);
        setDirty();
    }

    public boolean removePending(DistrictPos pos, Pending mob)
    {
        var mobs = pending.get(key(pos));
        if (mobs == null || !mobs.remove(mob))
            return false;
        if (mobs.isEmpty())
            pending.remove(key(pos));
        setDirty();
        return true;
    }

    private static String key(DistrictPos pos)
    {
        return pos.x() + "," + pos.z();
    }

    private static @Nullable DistrictPos pos(String key)
    {
        var parts = key.split(",");
        try
        {
            return parts.length == 2 ? new DistrictPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])) : null;
        } catch (NumberFormatException e)
        {
            return null;
        }
    }
}
