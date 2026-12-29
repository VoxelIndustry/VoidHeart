package net.voxelindustry.voidheart.common.content.glebe;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How far the plants on each of a chunk's four patches of ground bow and to where, for every client to draw them so ({@link Leaning}). A chunk where none do
 * holds nothing.
 *
 * @param patches the four, by where they lie: the one further along x one on, the one further along z two
 */
public record LeaningPatches(List<Patch> patches)
{
    static final int   COUNT = 4;
    static final Patch STILL = new Patch(0, 0);

    /**
     * @param step the steps taken, none where nothing bows
     * @param spot the block they bow to
     */
    public record Patch(int step, long spot)
    {
    }

    static final StreamCodec<ByteBuf, LeaningPatches> STREAM_CODEC = StreamCodec.of(LeaningPatches::write, LeaningPatches::read);

    /** What a chunk holds them by, apart from the rest so that the rest needs no game to run. */
    public static final class Attached
    {
        /** On a chunk, not saved: the level's glebe tells it again as the chunk loads. */
        public static final AttachmentType<LeaningPatches> SHOWN = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "glebe_leaning"),
                builder -> builder.syncWith(STREAM_CODEC, AttachmentSyncPredicate.all()));

        private Attached()
        {
        }

        static void register()
        {
        }
    }

    /** The patch a block of the chunk lies on. */
    public Patch at(int x, int z)
    {
        return patches.get(index(x, z));
    }

    private static int index(int x, int z)
    {
        return (x & 15) / Leaning.PATCH + (z & 15) / Leaning.PATCH * 2;
    }

    /** How a plant of the chunk bows, or null for one that doesn't. */
    public @Nullable Leaning leaning(int x, int y, int z)
    {
        var patch = at(x, z);
        return Leaning.of(patch.spot, patch.step, x, y, z);
    }

    private static void write(ByteBuf buffer, LeaningPatches shown)
    {
        for (var patch : shown.patches)
        {
            buffer.writeByte(patch.step);
            if (patch.step > 0)
                buffer.writeLong(patch.spot);
        }
    }

    private static LeaningPatches read(ByteBuf buffer)
    {
        var patches = new Patch[COUNT];
        for (int i = 0; i < COUNT; i++)
        {
            int step = buffer.readByte();
            patches[i] = step > 0 ? new Patch(step, buffer.readLong()) : STILL;
        }
        return new LeaningPatches(List.of(patches));
    }
}
