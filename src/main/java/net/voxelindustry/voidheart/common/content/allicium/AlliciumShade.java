package net.voxelindustry.voidheart.common.content.allicium;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;

import java.util.Arrays;

/**
 * The dark an allicium bundle draws around itself. Block light reads lower near one, by as much as {@link #dim} says for the nearest, so a torch beside
 * it barely shows and its own glow is the only thing lit. The light engine never sees it: the dark is taken off where light is read, in
 * {@code MixinLightEngineAllicium}, so nothing relights when a bundle comes or goes, and only the meshes in reach are redrawn.
 * <p>
 * Each level keeps its bundles in a {@link Sources} index by section, read on the light and meshing threads and written only on the level's own thread.
 * The falloff and the index are pure, and unit tested.
 */
public final class AlliciumShade
{
    /** How far the dark reaches from a bundle of each size, in blocks. */
    private static final int[] REACH = { 4, 6, 8 };
    /** How far from a bundle of each size it is wholly dark, in blocks. */
    private static final int[] CORE  = { 1, 2, 3 };
    private static final int   FULL  = 15;

    /**
     * The dark at each squared distance, for each reach and core: worked out once, since it is read for every lit vertex near a source. Bundles use three
     * of them, a failed reactor's scar one per step of its spread.
     */
    private static final java.util.concurrent.ConcurrentHashMap<Integer, byte[]> TABLES = new java.util.concurrent.ConcurrentHashMap<>();

    private AlliciumShade()
    {
    }

    /** How far the dark of a bundle of this size reaches, in blocks. */
    public static int reach(BundleSize size)
    {
        return REACH[size.ordinal()];
    }

    /** How far from a bundle of this size it is wholly dark, in blocks. */
    public static int core(BundleSize size)
    {
        return CORE[size.ordinal()];
    }

    private static byte[] table(int reach, int core)
    {
        return TABLES.computeIfAbsent(reach << 8 | core, key ->
        {
            var table = new byte[reach * reach];
            for (int distSq = 0; distSq < table.length; distSq++)
                table[distSq] = (byte) compute(reach, core, Math.sqrt(distSq));
            return table;
        });
    }

    private static int compute(int reach, int core, double distance)
    {
        if (distance <= core)
            return FULL;
        if (distance >= reach)
            return 0;
        return (int) Math.round(FULL * (reach - distance) / (reach - core));
    }

    /**
     * Light taken off at that squared distance from a bundle of that size, from {@value #FULL} at its heart to 0 at its reach.
     */
    public static int dim(BundleSize size, int distSq)
    {
        return dim(reach(size), core(size), distSq);
    }

    /**
     * Light taken off at that squared distance from a source of that reach and core.
     */
    public static int dim(int reach, int core, int distSq)
    {
        var table = table(reach, core);
        return distSq < 0 || distSq >= table.length ? 0 : table[distSq];
    }

    /** What block light reads once the dark of the sources around it is taken off. */
    public static int shaded(Sources sources, int x, int y, int z, int light)
    {
        return shaded(sources, x, y, z, light, false);
    }

    /** What block light, or sky light, reads once the dark of the sources around it is taken off; only some sources darken the sky. */
    public static int shaded(Sources sources, int x, int y, int z, int light, boolean sky)
    {
        if (light <= 0)
            return light;
        var dark = sources.darkAt(x, y, z, sky);
        return dark == 0 ? light : Math.max(0, light - dark);
    }

    /**
     * Something drawing the dark around it: a bundle, which only darkens block light, or a failed reactor's scar, which darkens the sky too so that
     * monsters spawn in it at noon.
     */
    public record Source(int x, int y, int z, int reach, int core, boolean sky)
    {
        public Source(int x, int y, int z, BundleSize size)
        {
            this(x, y, z, AlliciumShade.reach(size), AlliciumShade.core(size), false);
        }
    }

    /** Implemented on every level, so the light engine finds its bundles without a lookup. */
    public interface Holder
    {
        Sources voidheart$alliciumSources();
    }

    /**
     * A level's bundles, filed under every section their dark reaches. Adding and removing copy the index and swap it whole, so readers on other threads
     * always see one whole index and never lock: bundles come and go seldom, and light is read all the time.
     */
    public static final class Sources
    {
        private volatile Long2ObjectOpenHashMap<Source[]> bySection = new Long2ObjectOpenHashMap<>();
        /** Whether any source filed darkens the sky, so sky light reads cost one check where none does. */
        private volatile boolean          darkensSky;

        public boolean isEmpty()
        {
            return bySection.isEmpty();
        }

        public boolean darkensSky()
        {
            return darkensSky;
        }

        public int darkAt(int x, int y, int z)
        {
            return darkAt(x, y, z, false);
        }

        public int darkAt(int x, int y, int z, boolean sky)
        {
            var index = bySection;
            if (index.isEmpty())
                return 0;
            var here = index.get(sectionKey(x >> 4, y >> 4, z >> 4));
            if (here == null)
                return 0;
            int dark = 0;
            for (var source : here)
            {
                if (sky && !source.sky())
                    continue;
                int dx = x - source.x();
                int dy = y - source.y();
                int dz = z - source.z();
                dark = Math.max(dark, dim(source.reach(), source.core(), dx * dx + dy * dy + dz * dz));
            }
            return dark;
        }

        /**
         * Files a bundle, and gives the sections its dark reaches as {minX, minY, minZ, maxX, maxY, maxZ}, to redraw. A bundle already filed there is
         * filed again with its new size.
         */
        public synchronized int[] add(Source source)
        {
            var copy = new Long2ObjectOpenHashMap<>(bySection);
            removeFrom(copy, source.x(), source.y(), source.z(), null);
            var reach = sectionsReached(source);
            forEachSection(reach, key -> copy.merge(key, new Source[] { source }, Sources::join));
            swap(copy);
            return reach;
        }

        /** Takes a bundle out, and gives the sections its dark reached, to redraw, or null when none was filed there. */
        public synchronized int[] remove(int x, int y, int z)
        {
            return remove(x, y, z, null);
        }

        /**
         * Takes out that very source, filed by the caller, and gives the sections its dark reached, or null when another bundle has since been filed in
         * its place or none is.
         */
        public synchronized int[] remove(Source filed)
        {
            return remove(filed.x(), filed.y(), filed.z(), filed);
        }

        private int[] remove(int x, int y, int z, Source expected)
        {
            var copy = new Long2ObjectOpenHashMap<>(bySection);
            var removed = removeFrom(copy, x, y, z, expected);
            if (removed == null)
                return null;
            swap(copy);
            return sectionsReached(removed);
        }

        public synchronized void clear()
        {
            swap(new Long2ObjectOpenHashMap<>());
        }

        private void swap(Long2ObjectOpenHashMap<Source[]> index)
        {
            var sky = false;
            for (var sources : index.values())
                for (var source : sources)
                    sky |= source.sky();
            bySection = index;
            darkensSky = sky;
        }

        /** Takes out the source filed at that block, only when it is the expected one if one is given. */
        private static Source removeFrom(Long2ObjectOpenHashMap<Source[]> index, int x, int y, int z, Source expected)
        {
            Source found = null;
            var key = sectionKey(x >> 4, y >> 4, z >> 4);
            var here = index.get(key);
            if (here != null)
            {
                for (var source : here)
                {
                    if (source.x() == x && source.y() == y && source.z() == z)
                        found = source;
                }
            }
            if (found == null || expected != null && found != expected)
                return null;
            var gone = found;
            forEachSection(sectionsReached(gone), section ->
            {
                var list = index.get(section);
                if (list == null)
                    return;
                var kept = Arrays.stream(list).filter(source -> source != gone).toArray(Source[]::new);
                if (kept.length == 0)
                    index.remove(section);
                else
                    index.put(section, kept);
            });
            return gone;
        }

        private static Source[] join(Source[] held, Source[] added)
        {
            var joined = Arrays.copyOf(held, held.length + added.length);
            System.arraycopy(added, 0, joined, held.length, added.length);
            return joined;
        }

        private static int[] sectionsReached(Source source)
        {
            var reach = source.reach() - 1;
            return new int[] { (source.x() - reach) >> 4, (source.y() - reach) >> 4, (source.z() - reach) >> 4,
                    (source.x() + reach) >> 4, (source.y() + reach) >> 4, (source.z() + reach) >> 4 };
        }

        private static void forEachSection(int[] box, java.util.function.LongConsumer action)
        {
            for (int sx = box[0]; sx <= box[3]; sx++)
                for (int sy = box[1]; sy <= box[4]; sy++)
                    for (int sz = box[2]; sz <= box[5]; sz++)
                        action.accept(sectionKey(sx, sy, sz));
        }

        /** Packed as SectionPos packs it, so the light engine's keys could be used as they are. */
        static long sectionKey(int x, int y, int z)
        {
            return ((long) x & 0x3FFFFFL) << 42 | ((long) y & 0xFFFFFL) | ((long) z & 0x3FFFFFL) << 20;
        }
    }
}
