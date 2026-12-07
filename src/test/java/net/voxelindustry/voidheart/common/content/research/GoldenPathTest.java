package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GoldenPathTest
{
    private static final Map<Identifier, Research> TREE = new HashMap<>();

    @BeforeAll
    static void loadTree() throws IOException
    {
        try (var files = Files.list(Path.of("src/main/resources/data/voidheart/voidheart/research")))
        {
            for (var file : files.toList())
                TREE.put(id(file.getFileName().toString().replace(".json", "")),
                        Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow());
        }
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }

    private static List<Identifier> ids(String... paths)
    {
        return java.util.Arrays.stream(paths).map(GoldenPathTest::id).toList();
    }

    @Test
    void steps_runFromTheRootDownToTheUnderwayKey()
    {
        assertThat(GoldenPath.steps(TREE)).containsExactlyElementsOf(ids("altar_rite", "void_flesh", "shatter_forge", "void_energy", "armillary", "void_vein",
                "void_marrow", "daedalus", "underway_key"));
    }

    /** Every step after the first hangs from or waits for the one before it, so the seam is one line. */
    @Test
    void steps_eachHangFromAGoldenOne()
    {
        var steps = GoldenPath.steps(TREE);
        for (var step : steps.subList(1, steps.size()))
        {
            var research = TREE.get(step);
            assertThat(research.requires().stream().anyMatch(steps::contains) || research.hiddenUntil().stream().anyMatch(steps::contains))
                    .as("%s hangs from the path", step).isTrue();
        }
    }

    @Test
    void nextStep_isTheFirstNotDone()
    {
        assertThat(GoldenPath.nextStep(TREE, Set.of())).contains(id("altar_rite"));
        assertThat(GoldenPath.nextStep(TREE, Set.copyOf(ids("altar_rite", "void_flesh", "void_vein")))).contains(id("shatter_forge"));
        assertThat(GoldenPath.nextStep(TREE, Set.copyOf(GoldenPath.steps(TREE)))).isEmpty();
    }

    @Test
    void nextPlace_sendsThePlayerDownOnceTheArmillaryIsDone()
    {
        var armillary = Set.copyOf(ids("altar_rite", "void_flesh", "shatter_forge", "void_energy", "armillary"));
        assertThat(GoldenPath.nextPlace(TREE, armillary, Set.of())).contains(GoldenPath.Place.DUNGEON);
        assertThat(GoldenPath.nextPlace(TREE, armillary, Set.of(id("dungeon_size_small")))).isEmpty();

        var all = Set.copyOf(GoldenPath.steps(TREE));
        var visited = Set.of(id("dungeon_size_large"));
        assertThat(GoldenPath.nextPlace(TREE, all, visited)).contains(GoldenPath.Place.UNDERWAY);
        assertThat(GoldenPath.nextPlace(TREE, all, Set.of(id("dungeon_size_large"), id("underway")))).contains(GoldenPath.Place.ATELIER);
        assertThat(GoldenPath.nextPlace(TREE, all, Set.of(id("dungeon_size_large"), id("underway"), id("kernacian_atelier")))).isEmpty();
    }

    @Test
    void beacons_showOneLandmarkAhead()
    {
        assertThat(GoldenPath.beaconShown(id("armillary"), TREE, Set.of())).isTrue();
        assertThat(GoldenPath.beaconShown(id("daedalus"), TREE, Set.of())).isFalse();
        assertThat(GoldenPath.beaconShown(id("daedalus"), TREE, Set.of(id("armillary")))).isTrue();
        assertThat(GoldenPath.beaconShown(id("armillary"), TREE, Set.of(id("armillary")))).as("done, it shows as itself").isFalse();
        assertThat(GoldenPath.beaconShown(id("void_vein"), TREE, Set.of())).as("only beacons").isFalse();
    }

    @Test
    void onPath_joinsOnlyGoldenEnds()
    {
        assertThat(GoldenPath.onPath(null, id("altar_rite"), TREE)).isTrue();
        assertThat(GoldenPath.onPath(id("void_energy"), id("armillary"), TREE)).isTrue();
        assertThat(GoldenPath.onPath(id("void_energy"), id("tria_prima"), TREE)).isFalse();
        assertThat(GoldenPath.onPath(null, id("archive_expansion"), TREE)).isFalse();
    }
}
