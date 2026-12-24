package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.Collection;
import java.util.function.LongPredicate;

/**
 * The ids of the machines' sites the halls have mended ({@link WreckSite#id}), for the threads that write chunks and whatever else reads the plans on the
 * server. Set whole from the halls' saved state each time it changes, so a reader sees one set or the next.
 */
public final class MendedSites
{
    private static volatile LongSet ids = new LongOpenHashSet();

    public static final LongPredicate MENDED = id -> ids.contains(id);

    /** The sites mended as of now, for whoever asks of them more than once and must be told the same each time. */
    public static LongPredicate snapshot()
    {
        var now = ids;
        return id -> now.contains(id);
    }

    private MendedSites()
    {
    }

    public static void set(Collection<Long> mended)
    {
        ids = new LongOpenHashSet(mended);
    }
}
