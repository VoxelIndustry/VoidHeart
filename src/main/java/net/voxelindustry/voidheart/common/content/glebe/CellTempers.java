package net.voxelindustry.voidheart.common.content.glebe;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The tempers of a chunk's glebe cells, which no block state tells, so every client draws the marks of each cell's own. Inert cells, which bear none, are
 * left out, and a chunk with no others holds nothing. Never changed once made: a chunk whose cells change is given another.
 *
 * @param at each marked cell's temper, by its place in the chunk ({@link #key}), as the id both sides know it by
 */
public record CellTempers(Int2IntMap at)
{
    /** Added to a height to pack it, so that no place in a level packs to a negative number. */
    private static final int LOWEST = 2048;

    private static final StreamCodec<ByteBuf, CellTempers> STREAM_CODEC = StreamCodec.of(CellTempers::write, CellTempers::read);

    /** What a chunk holds them by, apart from the rest so that the rest needs no game to run. */
    public static final class Attached
    {
        /** On a chunk, not saved: the level's glebe tells it again as the chunk loads. */
        public static final AttachmentType<CellTempers> SHOWN = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "glebe_tempers"),
                builder -> builder.syncWith(STREAM_CODEC, AttachmentSyncPredicate.all()));

        private Attached()
        {
        }

        static void register()
        {
        }
    }

    /** Where a position lies in its chunk. */
    public static int key(int x, int y, int z)
    {
        return (y + LOWEST) << 8 | (z & 15) << 4 | x & 15;
    }

    static int key(long position)
    {
        return key(BlockPos.getX(position), BlockPos.getY(position), BlockPos.getZ(position));
    }

    /** The height of what a key names. */
    public static int height(int key)
    {
        return (key >> 8) - LOWEST;
    }

    /** The temper of the cell at a position of the chunk, or null for one that shows none. */
    public @Nullable Allele temper(int x, int y, int z)
    {
        int id = at.getOrDefault(key(x, y, z), -1);
        return id < 0 ? null : Alleles.byRawId(id);
    }

    // Each place is written as how far it lies past the one before, which is a byte for cells growing side by side
    static void write(ByteBuf buffer, CellTempers tempers)
    {
        int[] keys = tempers.at.keySet().toIntArray();
        java.util.Arrays.sort(keys);
        VarInt.write(buffer, keys.length);
        int last = 0;
        for (int key : keys)
        {
            VarInt.write(buffer, key - last);
            VarInt.write(buffer, tempers.at.get(key));
            last = key;
        }
    }

    static CellTempers read(ByteBuf buffer)
    {
        int count = VarInt.read(buffer);
        var at = new Int2IntOpenHashMap();
        int key = 0;
        for (int i = 0; i < count; i++)
        {
            key += VarInt.read(buffer);
            at.put(key, VarInt.read(buffer));
        }
        return new CellTempers(Int2IntMaps.unmodifiable(at));
    }

    /** What a level's chunks show, kept as its cells change hands, and which of them have still to be told. */
    static final class Ledger
    {
        private final Long2ObjectOpenHashMap<Int2IntOpenHashMap> chunks = new Long2ObjectOpenHashMap<>();
        private final LongOpenHashSet                            stale  = new LongOpenHashSet();

        private static long chunkOf(long position)
        {
            return ChunkPos.pack(BlockPos.getX(position) >> 4, BlockPos.getZ(position) >> 4);
        }

        /** Notes whose temper the cell at a position is of now, or that none stands there. */
        void note(long position, @Nullable Allele temper)
        {
            long chunk = chunkOf(position);
            var cells = chunks.get(chunk);
            int key = key(position);
            if (temper == null || temper == Allele.INERT)
            {
                if (cells == null || !cells.containsKey(key))
                    return;
                cells.remove(key);
                if (cells.isEmpty())
                    chunks.remove(chunk);
            }
            else
            {
                if (cells == null)
                    chunks.put(chunk, cells = new Int2IntOpenHashMap());
                int id = Alleles.rawId(temper);
                if (cells.containsKey(key) && cells.get(key) == id)
                    return;
                cells.put(key, id);
            }
            stale.add(chunk);
        }

        /** A chunk that loads knows nothing yet. */
        void loaded(long chunk)
        {
            if (chunks.containsKey(chunk))
                stale.add(chunk);
        }

        /** What a chunk shows, or null when no cell of it bears a mark. */
        @Nullable CellTempers shown(long chunk)
        {
            var cells = chunks.get(chunk);
            return cells == null ? null : new CellTempers(Int2IntMaps.unmodifiable(new Int2IntOpenHashMap(cells)));
        }

        /** Tells the loaded chunks whose cells changed since it last did. One still unloaded is told as it loads. */
        void tell(ServerLevel level)
        {
            if (stale.isEmpty())
                return;
            for (long at : stale)
            {
                var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(at), ChunkPos.getZ(at));
                if (chunk != null)
                    chunk.setAttached(Attached.SHOWN, shown(at));
            }
            stale.clear();
        }

        boolean waiting()
        {
            return !stale.isEmpty();
        }
    }
}
