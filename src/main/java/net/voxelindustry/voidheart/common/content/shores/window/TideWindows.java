package net.voxelindustry.voidheart.common.content.shores.window;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Every tide-glass pane of a level and who set it, which an Oculus Table with a Tide Lens looks through for its owners. */
public class TideWindows extends SavedData
{
    /** Panes within one cell of this many blocks square look out as one window. */
    public static final int CELL = 8;
    /** How far round a window an Oculus Table looking through it makes out the land and what moves there. */
    public static final int SIGHT = 16;

    private record Entry(BlockPos pos, Optional<UUID> owner)
    {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Entry::owner)
        ).apply(instance, Entry::new));
    }

    public static final SavedDataType<TideWindows> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "tide_windows"),
            TideWindows::new,
            Entry.CODEC.listOf().fieldOf("panes").codec().xmap(TideWindows::new, TideWindows::entries),
            null);

    private final Map<BlockPos, Optional<UUID>> owners = new HashMap<>();

    public TideWindows()
    {
    }

    private TideWindows(List<Entry> entries)
    {
        entries.forEach(entry -> owners.put(entry.pos(), entry.owner()));
    }

    public static TideWindows get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private List<Entry> entries()
    {
        return owners.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList();
    }

    public void put(BlockPos pos, Optional<UUID> owner)
    {
        if (!owner.equals(owners.put(pos.immutable(), owner)))
            setDirty();
    }

    public void remove(BlockPos pos)
    {
        if (owners.remove(pos) != null)
            setDirty();
    }

    /** One pane of these owners for each cell holding any, standing for the window there. */
    public List<BlockPos> windowsOf(Set<Optional<UUID>> wanted)
    {
        var cells = new LinkedHashMap<Long, BlockPos>();
        owners.forEach((pos, owner) ->
        {
            if (wanted.contains(owner))
                cells.putIfAbsent(BlockPos.asLong(Math.floorDiv(pos.getX(), CELL), 0, Math.floorDiv(pos.getZ(), CELL)), pos);
        });
        return new ArrayList<>(cells.values());
    }
}
