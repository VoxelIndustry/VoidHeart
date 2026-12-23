package net.voxelindustry.voidheart.common.content.palatine.wreck;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What became of the machines' sites somebody touched: which pylons were shut, when the halls mend each and how far they have got. Kept with the halls' own level. */
public final class WreckState extends SavedData
{
    /** One site, found again by any pylon of it. */
    public static final class Record
    {
        static final Codec<Record> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("id").forGetter(record -> record.id),
                BlockPos.CODEC.fieldOf("at").forGetter(record -> record.at),
                BlockPos.CODEC.listOf().optionalFieldOf("shut", List.of()).forGetter(record -> List.copyOf(record.shut)),
                Codec.LONG.optionalFieldOf("mend_at", 0L).forGetter(record -> record.mendAt),
                Codec.BOOL.optionalFieldOf("mended", false).forGetter(record -> record.mended),
                Codec.LONG.listOf().optionalFieldOf("left", List.of()).forGetter(record -> List.copyOf(record.left)),
                UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("takers", List.of()).forGetter(record -> List.copyOf(record.takers))
        ).apply(instance, Record::new));

        public final long id;
        final BlockPos at;
        final Set<BlockPos> shut = new HashSet<>();
        /** When the halls come for it, once all its pylons are shut, or 0. */
        long mendAt;
        boolean mended;
        /** The chunks still as the machines left them, though it is mended. */
        final LongOpenHashSet left = new LongOpenHashSet();
        final Set<UUID> takers = new HashSet<>();

        private Record(long id, BlockPos at)
        {
            this.id = id;
            this.at = at;
        }

        private Record(long id, BlockPos at, List<BlockPos> shut, long mendAt, boolean mended, List<Long> left, List<UUID> takers)
        {
            this(id, at);
            this.shut.addAll(shut);
            this.mendAt = mendAt;
            this.mended = mended;
            this.left.addAll(left);
            this.takers.addAll(takers);
        }

        public boolean isMended()
        {
            return mended;
        }

        public int shutCount()
        {
            return shut.size();
        }

        public int chunksLeft()
        {
            return left.size();
        }
    }

    private static final Codec<WreckState> CODEC = Record.CODEC.listOf().optionalFieldOf("sites", List.of()).codec()
            .xmap(WreckState::new, state -> List.copyOf(state.sites.values()));

    public static final SavedDataType<WreckState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_wrecks"), WreckState::new, CODEC, null);

    private final Map<Long, Record> sites = new LinkedHashMap<>();

    public WreckState()
    {
    }

    private WreckState(List<Record> saved)
    {
        saved.forEach(record -> sites.put(record.id, record));
    }

    public static WreckState get(ServerLevel halls)
    {
        return halls.getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Record of(long id)
    {
        return sites.get(id);
    }

    Record make(long id, BlockPos at)
    {
        setDirty();
        return sites.computeIfAbsent(id, key -> new Record(key, at.immutable()));
    }

    Collection<Record> all()
    {
        return sites.values();
    }

    List<Long> mended()
    {
        var ids = new ArrayList<Long>();
        for (var record : sites.values())
        {
            if (record.mended)
                ids.add(record.id);
        }
        return ids;
    }
}
