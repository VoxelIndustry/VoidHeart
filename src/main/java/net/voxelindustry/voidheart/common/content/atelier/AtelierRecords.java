package net.voxelindustry.voidheart.common.content.atelier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.fight.RewardClaims;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What each atelier remembers of its fight: whether its Mess has fallen, who saw it fall and so may take a share from the vault, who has taken
 * their Portolan, whose contraptions are gone, and who has read the diary in the study. Kept with the Daedalus, by the district the atelier lies under.
 */
public class AtelierRecords extends SavedData
{
    /** One atelier's record. */
    public static final class Record
    {
        private boolean fallen;
        private final Set<UUID> witnesses = new HashSet<>();
        private final Set<UUID> claimed = new HashSet<>();
        private final Set<UUID> readers = new HashSet<>();
        /** Whose contraption has left the vault, by their own hand or a mate's. */
        private final Set<UUID> contraptions = new HashSet<>();

        public boolean fallen()
        {
            return fallen;
        }

        public boolean witnessed(UUID player)
        {
            return witnesses.contains(player);
        }

        public boolean claimed(UUID player)
        {
            return claimed.contains(player);
        }

        /** @return the contraptions' claims: one for each witness */
        public RewardClaims shares()
        {
            return new RewardClaims(witnesses, contraptions);
        }
    }

    private record Entry(int x, int z, boolean fallen, List<UUID> witnesses, List<UUID> claimed, List<UUID> readers, List<UUID> contraptions)
    {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Entry::x),
                Codec.INT.fieldOf("z").forGetter(Entry::z),
                Codec.BOOL.optionalFieldOf("fallen", false).forGetter(Entry::fallen),
                UUIDUtil.CODEC.listOf().optionalFieldOf("witnesses", List.of()).forGetter(Entry::witnesses),
                UUIDUtil.CODEC.listOf().optionalFieldOf("claimed", List.of()).forGetter(Entry::claimed),
                UUIDUtil.CODEC.listOf().optionalFieldOf("readers", List.of()).forGetter(Entry::readers),
                UUIDUtil.CODEC.listOf().optionalFieldOf("contraptions", List.of()).forGetter(Entry::contraptions)
        ).apply(instance, Entry::new));
    }

    public static final Codec<AtelierRecords> CODEC = Entry.CODEC.listOf().fieldOf("ateliers").codec().xmap(AtelierRecords::new, AtelierRecords::entries);
    public static final SavedDataType<AtelierRecords> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "atelier_records"), AtelierRecords::new, CODEC, null);

    private final Map<Long, Record> records = new HashMap<>();

    public AtelierRecords()
    {
    }

    private AtelierRecords(List<Entry> entries)
    {
        for (var entry : entries)
        {
            var record = new Record();
            record.fallen = entry.fallen();
            record.witnesses.addAll(entry.witnesses());
            record.claimed.addAll(entry.claimed());
            record.readers.addAll(entry.readers());
            // Whoever took from the vault before contraptions bore names had theirs with it
            record.contraptions.addAll(entry.claimed());
            record.contraptions.addAll(entry.contraptions());
            records.put(key(entry.x(), entry.z()), record);
        }
    }

    private List<Entry> entries()
    {
        var entries = new ArrayList<Entry>();
        records.forEach((key, record) -> entries.add(new Entry((int) (key >> 32), (int) (long) key, record.fallen, List.copyOf(record.witnesses),
                List.copyOf(record.claimed), List.copyOf(record.readers), List.copyOf(record.contraptions))));
        return entries;
    }

    public static @Nullable AtelierRecords get(ServerLevel level)
    {
        return level.dimension() == VoidDaedalus.WORLD_KEY ? level.getDataStorage().computeIfAbsent(TYPE) : null;
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    public Record of(AtelierSite site)
    {
        return records.computeIfAbsent(key(site.district().x(), site.district().z()), missing -> new Record());
    }

    /** The Mess of an atelier has fallen, seen by these players. */
    public void fall(AtelierSite site, Set<UUID> witnesses)
    {
        var record = of(site);
        record.fallen = true;
        record.witnesses.addAll(witnesses);
        setDirty();
    }

    /** @return whose contraption a player takes from the vault now, their own first, if one is left for them */
    public Optional<UUID> takeContraption(AtelierSite site, UUID player)
    {
        var record = of(site);
        var owner = record.fallen ? record.shares().ownerOfNext(player) : Optional.<UUID>empty();
        if (owner.isPresent())
        {
            record.contraptions.add(owner.get());
            setDirty();
        }
        return owner;
    }

    /** @return whether a player took their Portolan now, which each witness does once */
    public boolean claim(AtelierSite site, UUID player)
    {
        var record = of(site);
        if (!record.fallen || !record.witnesses.contains(player) || !record.claimed.add(player))
            return false;
        setDirty();
        return true;
    }

    /** @return whether a player reads the diary for the first time */
    public boolean read(AtelierSite site, UUID player)
    {
        if (!of(site).readers.add(player))
            return false;
        setDirty();
        return true;
    }

    /** Forgets an atelier's fight, its shares and its readers, for review. */
    public void forget(AtelierSite site)
    {
        records.remove(key(site.district().x(), site.district().z()));
        setDirty();
    }
}
