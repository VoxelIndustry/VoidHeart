package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a research is about, by id: making and gathering, useful devices, the repository itself, going elsewhere, what waits in the void, the ley script runes
 * are graved in, the creatures made at the organ, how crystals grow, the strains bred and set on the ground, or whatever an addon adds. How each
 * looks is data, see {@link Constellations}.
 * <p>
 * There is one instance per id, so constellations compare with {@code ==}. The mod's own sort first, in their order below, and any other after them by id,
 * which is the order the research map lays their islands out in.
 */
public final class Constellation implements Comparable<Constellation>
{
    private static final Map<Identifier, Constellation> INTERNED = new ConcurrentHashMap<>();

    public static final Constellation RITES        = builtIn("rites");
    public static final Constellation ARTIFICES    = builtIn("artifices");
    public static final Constellation ARCHIVE      = builtIn("archive");
    public static final Constellation TRAVEL       = builtIn("travel");
    public static final Constellation DEITIES      = builtIn("deities");
    public static final Constellation RUNES        = builtIn("runes");
    public static final Constellation ABOMINATIONS = builtIn("abominations");
    public static final Constellation CRYSTALLOGRAPHY = builtIn("crystallography");
    public static final Constellation GLEBE           = builtIn("glebe");

    /** What a research standing over the eye belongs to, which is no constellation: never laid out as an island nor named on the map. */
    public static final Constellation NONE            = builtIn("none");

    /** The mod's own, in the order the map lays them out. */
    public static final List<Constellation> BUILT_IN = List.of(RITES, ARTIFICES, ARCHIVE, TRAVEL, DEITIES, RUNES, ABOMINATIONS, CRYSTALLOGRAPHY, GLEBE);

    /** An id, where one without a namespace is the mod's own, as research files name them. */
    public static final Codec<Constellation> CODEC = Codec.STRING.comapFlatMap(Constellation::read, constellation ->
            constellation.id.getNamespace().equals(MODID) ? constellation.id.getPath() : constellation.id.toString());

    private final Identifier id;

    private Constellation(Identifier id)
    {
        this.id = id;
    }

    private static Constellation builtIn(String path)
    {
        return of(Identifier.fromNamespaceAndPath(MODID, path));
    }

    public static Constellation of(Identifier id)
    {
        return INTERNED.computeIfAbsent(id, Constellation::new);
    }

    /** As research files name it: a bare name is the mod's own. */
    public static Constellation parse(String name)
    {
        return read(name).getOrThrow();
    }

    private static DataResult<Constellation> read(String name)
    {
        var id = name.indexOf(':') < 0 ? Identifier.tryBuild(MODID, name) : Identifier.tryParse(name);
        return id == null ? DataResult.error(() -> "Not a constellation id: " + name) : DataResult.success(of(id));
    }

    public Identifier id()
    {
        return id;
    }

    /** Whether this is a constellation at all, rather than {@link #NONE}. */
    public boolean isNamed()
    {
        return this != NONE;
    }

    public boolean isBuiltIn()
    {
        return BUILT_IN.contains(this);
    }

    public String nameKey()
    {
        return id.getNamespace() + ".research.constellation." + id.getPath();
    }

    @Override
    public int compareTo(Constellation other)
    {
        int mine = BUILT_IN.indexOf(this);
        int theirs = BUILT_IN.indexOf(other);
        if (mine >= 0 || theirs >= 0)
            return mine < 0 ? 1 : theirs < 0 ? -1 : Integer.compare(mine, theirs);
        return id.compareTo(other.id);
    }

    @Override
    public String toString()
    {
        return id.toString();
    }
}
