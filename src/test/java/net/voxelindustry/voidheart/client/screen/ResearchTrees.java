package net.voxelindustry.voidheart.client.screen;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.research.ResearchPage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The shipped research tree, the sizes the map is laid out with, and what screens of the sizes it is played at show of it.
 */
final class ResearchTrees
{
    static final int[][] SIZES = { { 320, 240 }, { 427, 240 }, { 480, 270 }, { 640, 360 }, { 960, 540 }, { 1920, 1080 } };

    /** The widest a glyph of the game's font gets, so a name here is never narrower than in game. */
    private static final int GLYPH_WIDEST = 6;

    /** Two constellations of two addons, see {@link #withAddons()}. */
    static final Constellation HUSBANDRY = Constellation.of(Identifier.fromNamespaceAndPath("example", "husbandry"));
    static final Constellation TIDES     = Constellation.of(Identifier.fromNamespaceAndPath("other", "tides"));

    private static final Map<Constellation, String> NAMES = Map.ofEntries(Map.entry(Constellation.RITES, "The Rites"),
            Map.entry(Constellation.ARTIFICES, "Artifices"), Map.entry(Constellation.ARCHIVE, "The Archive"), Map.entry(Constellation.TRAVEL, "Art of Travel"),
            Map.entry(Constellation.DEITIES, "The Deities"), Map.entry(Constellation.RUNES, "The Graven Tongue"), Map.entry(Constellation.ABOMINATIONS, "Abominations"),
            Map.entry(Constellation.CRYSTALLOGRAPHY, "Crystallography"),
            Map.entry(Constellation.GLEBE, "The Glebe"), Map.entry(ResearchTrees.HUSBANDRY, "Husbandry of the Deep"), Map.entry(ResearchTrees.TIDES, "Tides"),
            Map.entry(Constellation.of(id("wayfaring")), "Wayfaring"), Map.entry(Constellation.of(id("host")), "The Host"),
            Map.entry(Constellation.of(id("ascension")), "Ascension"), Map.entry(Constellation.of(id("husbandry")), "Astra Husbandry"));

    private ResearchTrees()
    {
    }

    /** The shipped tree as the eye's face lays it out. */
    static TreeMap<Identifier, Research> shipped()
    {
        // Only the islands round the eye are planned: what stands over the eye and what lies on the star's face are laid out apart
        return shipped(ResearchPage.EYE);
    }

    /** The shipped researches laid out on one face of the map. */
    static TreeMap<Identifier, Research> shipped(ResearchPage page)
    {
        var tree = new TreeMap<Identifier, Research>();
        try (var files = Files.list(Path.of("src/main/resources/data/voidheart/voidheart/research")))
        {
            for (var file : files.sorted().toList())
            {
                var name = file.getFileName().toString().replace(".json", "");
                var json = JsonParser.parseString(Files.readString(file));
                tree.put(id(name), Research.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
            }
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
        return new TreeMap<>(ResearchPage.laidOut(tree, page));
    }

    /**
     * The research tree frozen as it stood once, with only what lays the map out: see {@code research_map/frozen_tree.tsv}. The trees the map is tested
     * against grow from this rather than from {@link #shipped()}, so that adding a research to the mod changes none of them, and a rule they break is a
     * fault of the layout, not of a new research landing somewhere unlucky.
     */
    static TreeMap<Identifier, Research> frozen()
    {
        var tree = new TreeMap<Identifier, Research>();
        try
        {
            for (var line : Files.readAllLines(Path.of("src/test/resources/research_map/frozen_tree.tsv")))
            {
                if (line.isBlank() || line.startsWith("#"))
                    continue;
                var cells = line.split("\t", -1);
                var requires = cells.length < 3 || cells[2].isBlank() ? List.<Identifier>of() : Arrays.stream(cells[2].split(",")).map(Identifier::parse).toList();
                tree.put(Identifier.parse(cells[0]), new Research(3, Constellation.parse(cells[1]), Identifier.withDefaultNamespace("stone"), 1,
                        1, 1, requires, 0, 0, 0, 0, List.of(), List.of()));
            }
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
        return tree;
    }

    static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }

    static Research research(Constellation constellation, int tier, String... requires)
    {
        return new Research(tier, constellation, Identifier.withDefaultNamespace("stone"), 1, 1, 1, List.of(requires).stream().map(ResearchTrees::id).toList(),
                0, 0, 0, 0, List.of(), List.of());
    }

    static Research requiring(Research research, String... requires)
    {
        return new Research(research.tier(), research.constellation(), research.icon(), research.insightCost(), research.knowledgeCost(), research.knowledgePerSecond(),
                List.of(requires).stream().map(ResearchTrees::id).toList(), research.passiveBonus(), research.columnCapacity(), research.cogitantRate(), research.strain(),
                research.unlocks(), research.recipes());
    }

    /** The frozen tree and one research more. */
    static TreeMap<Identifier, Research> grown()
    {
        var tree = frozen();
        tree.put(id("void_lens"), research(Constellation.ARTIFICES, 3, "far_sight"));
        return tree;
    }

    /** A few researches more in every constellation, as the tree will have after some updates. */
    static TreeMap<Identifier, Research> crowded()
    {
        var tree = grown();
        tree.put(id("ward_rite"), research(Constellation.RITES, 3, "void_flesh"));
        tree.put(id("echo_archive"), research(Constellation.ARCHIVE, 3, "vast_archive"));
        tree.put(id("void_compass"), research(Constellation.TRAVEL, 3, "portal_flexion"));
        tree.put(id("quiet_eye"), research(Constellation.ARTIFICES, 3, "shoulder_eye"));
        return tree;
    }

    /**
     * The crowded tree with two addons' constellations of their own beside the mod's: one growing deep from a root of the rites, with one research of it
     * hung back in the rites, and one fanning wide from travel.
     */
    static TreeMap<Identifier, Research> withAddons()
    {
        var tree = crowded();
        addon(tree, "example:a1", HUSBANDRY, "voidheart:altar_rite");
        addon(tree, "example:a2", HUSBANDRY, "example:a1");
        addon(tree, "example:a3", HUSBANDRY, "example:a1");
        addon(tree, "example:a4", HUSBANDRY, "example:a2");
        addon(tree, "example:a5", HUSBANDRY, "example:a3");
        addon(tree, "example:a6", HUSBANDRY, "example:a4");
        addon(tree, "example:a7", HUSBANDRY, "example:a4");
        addon(tree, "example:a_rite", Constellation.RITES, "example:a1");
        addon(tree, "other:b1", TIDES, "voidheart:portal_flexion");
        for (int i = 2; i <= 6; i++)
            addon(tree, "other:b" + i, TIDES, "other:b1");
        addon(tree, "other:b7", TIDES, "other:b2");
        return tree;
    }

    private static void addon(TreeMap<Identifier, Research> tree, String id, Constellation constellation, String requires)
    {
        tree.put(Identifier.parse(id), new Research(3, constellation, Identifier.withDefaultNamespace("stone"), 1, 1, 1, List.of(Identifier.parse(requires)), 0, 0,
                0, 0, List.of(), List.of()));
    }

    /**
     * The tree as other mods might leave it: many more researches hung anywhere on it, some in a constellation other than the one they hang from, and a few
     * growing from the eye. Which goes where is fixed by the seed, so the same tree comes out every time, and grown from the frozen tree, so it stays the same
     * as researches are added to the mod.
     */
    static TreeMap<Identifier, Research> sprawling(int more, long seed)
    {
        var tree = frozen();
        var constellations = Constellation.BUILT_IN.toArray(Constellation[]::new);
        long state = seed;
        for (int i = 0; i < more; i++)
        {
            state = state * 6364136223846793005L + 1442695040888963407L;
            var known = List.copyOf(tree.keySet());
            int pick = (int) Math.floorMod(state >>> 33, (long) known.size() + 1);
            state = state * 6364136223846793005L + 1442695040888963407L;
            boolean foreign = Math.floorMod(state >>> 33, 6L) == 0;
            int other = (int) Math.floorMod(state >>> 40, (long) constellations.length);
            var path = String.format("addon_%03d", i);
            if (pick == known.size())
                tree.put(Identifier.fromNamespaceAndPath("addon", path), research(constellations[other], 1));
            else
            {
                var above = known.get(pick);
                var constellation = foreign ? constellations[other] : tree.get(above).constellation();
                tree.put(Identifier.fromNamespaceAndPath("addon", path), new Research(3, constellation, Identifier.withDefaultNamespace("stone"), 1, 1, 1, List.of(above),
                        0, 0, 0, 0, List.of(), List.of()));
            }
        }
        return tree;
    }

    static String nameOf(Constellation constellation)
    {
        return NAMES.get(constellation);
    }

    /** The sizes the map is laid out with, the same on every screen. */
    static ResearchMapPlan.Frame frame()
    {
        int scale = ResearchMapView.EYE_SCALE;
        var widths = new HashMap<Constellation, Integer>();
        NAMES.forEach((constellation, name) -> widths.put(constellation, ResearchMapView.SIGIL_SIZE + ResearchMapView.SIGIL_GAP + name.length() * GLYPH_WIDEST));
        return new ResearchMapPlan.Frame(ResearchMapView.eyeHalfWidth(scale), ResearchMapView.eyeHalfHeight(scale), ResearchMapView.NODE_SIZE, widths, ResearchMapView.NAME_HEIGHT);
    }

    /** The sizes the star's face is laid out with, where an astra stands over each name. */
    static ResearchMapPlan.Frame starFrame()
    {
        var frame = frame();
        var widths = new HashMap<Constellation, Integer>();
        NAMES.forEach((constellation, name) -> widths.put(constellation, Math.max(AstraView.SIZE, name.length() * GLYPH_WIDEST)));
        return new ResearchMapPlan.Frame(frame.eyeHalfWidth(), frame.eyeHalfHeight(), frame.nodeSize(), widths, AstraView.SIZE + ResearchMapView.NAME_HEIGHT);
    }

    /** What a screen of this size shows of the star's face, which starts under the search plate. */
    static int[] starView(int width, int height)
    {
        int[] view = view(width, height);
        view[1] = ResearchSearchPlate.BOTTOM;
        return view;
    }

    /** What a screen of this size shows of the map: left, top, right and bottom. */
    static int[] view(int width, int height)
    {
        int rim = Math.clamp((int) (width * 0.045F), 20, 40);
        return new int[] { rim + ResearchMapView.VIEW_INSET, ResearchMapView.VIEW_INSET, width - rim - ResearchMapView.VIEW_INSET, height - ResearchMapView.INSIGHT_TOP };
    }
}
