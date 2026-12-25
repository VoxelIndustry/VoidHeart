package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The patterns players learn with their research, the same complexes the research scenes build. A pattern is named by its place in {@link #all} between the
 * client and the server, so new ones go last. Those of {@link #found} no research lists: they still run in ruins, for players to take a rubbing of.
 */
public final class ComplexPatterns
{
    private static final List<Glyph> STORE = List.of(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);

    private static final List<ComplexPattern> ALL = List.of(
            pattern("smelter", List.of("graven_faces"), List.of(lesser(Glyph.FIERY, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL))),
            pattern("item_line", List.of("woven_runes"), List.of(lesser(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.TIDE), rune(SlateSize.LESSER, STORE)), 0, 1),
            // Planter, harvester and store: the harvester carries seeds to the planter first, then the rest to the store
            pattern("crop_farm", List.of("woven_runes"), List.of(lesser(Glyph.OFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE),
                    lesser(Glyph.SUFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE), rune(SlateSize.LESSER, STORE)), 1, 0, 1, 2),
            // Planter, feller, gleaner and store: the feller carries to the store, the gleaner to the planter first, then the store
            pattern("tree_farm", List.of("supreme_glyphs", "woven_runes"), List.of(lesser(Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE),
                    greater(Glyph.SUFFERING, Glyph.CHAIN, Glyph.BLOCK, Glyph.TIDE), greater(Glyph.SUFFERING, Glyph.BURST, Glyph.ITEM, Glyph.TIDE),
                    rune(SlateSize.LESSER, STORE)), 1, 3, 2, 0, 2, 3),
            // Two breakers, each carrying to the first store, then the second
            pattern("quarry", List.of("supreme_glyphs", "woven_runes"), List.of(greater(Glyph.SUFFERING, Glyph.BURST, Glyph.BLOCK, Glyph.TIDE),
                    greater(Glyph.SUFFERING, Glyph.BURST, Glyph.BLOCK, Glyph.TIDE), rune(SlateSize.LESSER, STORE), rune(SlateSize.LESSER, STORE)),
                    0, 2, 0, 3, 1, 2, 1, 3));

    private static final List<ComplexPattern> FOUND = List.of(
            // Ore, smelter and store: what the first takes out, the second smelts on its way to the third
            pattern("kiln_line", List.of("woven_runes"), List.of(lesser(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.TIDE),
                    lesser(Glyph.FIERY, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER), rune(SlateSize.LESSER, STORE)), 0, 1, 1, 2));

    private ComplexPatterns()
    {
    }

    public static List<ComplexPattern> all()
    {
        return ALL;
    }

    public static List<ComplexPattern> found()
    {
        return FOUND;
    }

    /** The pattern, taught or found, that a design is, or null for one of a player's own making. */
    public static @Nullable ComplexPattern matching(ComplexDesign design)
    {
        return Stream.concat(ALL.stream(), FOUND.stream()).filter(pattern -> pattern.matches(design)).findFirst().orElse(null);
    }

    public static @Nullable ComplexPattern at(int index)
    {
        return index >= 0 && index < ALL.size() ? ALL.get(index) : null;
    }

    public static Optional<ComplexPattern> byId(Identifier id)
    {
        return ALL.stream().filter(pattern -> pattern.id().equals(id)).findFirst();
    }

    /** One of the mod's own patterns by its bare name, taught or found. */
    public static ComplexPattern named(String path)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, path);
        return Stream.concat(ALL.stream(), FOUND.stream()).filter(pattern -> pattern.id().equals(id)).findFirst().orElseThrow();
    }

    public static List<ComplexPattern> taughtBy(Identifier research)
    {
        return ALL.stream().filter(pattern -> pattern.teacher().equals(research)).toList();
    }

    /** @param edges the node each edge leaves and the one it points to, pair after pair */
    private static ComplexPattern pattern(String path, List<String> research, List<Rune> nodes, int... edges)
    {
        var joined = new ComplexGraph.Edge[edges.length / 2];
        Arrays.setAll(joined, edge -> new ComplexGraph.Edge(edges[2 * edge], edges[2 * edge + 1]));
        return new ComplexPattern(Identifier.fromNamespaceAndPath(MODID, path), research.stream().map(needed -> Identifier.fromNamespaceAndPath(MODID, needed)).toList(),
                new ComplexDesign(nodes, List.of(joined)));
    }

    private static Rune lesser(Glyph... glyphs)
    {
        return rune(SlateSize.LESSER, List.of(glyphs));
    }

    private static Rune greater(Glyph... glyphs)
    {
        return rune(SlateSize.GREATER, List.of(glyphs));
    }

    private static Rune rune(SlateSize slate, List<Glyph> glyphs)
    {
        var rune = RunePacking.pack(glyphs, RuneCarrier.COMPLEX_NODE, slate, slate);
        if (rune == null)
            throw new IllegalStateException(glyphs + " should read as a rune of a complex on a " + slate + " slate");
        return rune;
    }
}
