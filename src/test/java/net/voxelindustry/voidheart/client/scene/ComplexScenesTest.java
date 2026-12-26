package net.voxelindustry.voidheart.client.scene;

import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ComplexScenesTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // The scenes fly items about, whose stacks need their components
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    private static List<Scene.Complex> complexes(Scene scene)
    {
        return scene.cues().stream().filter(Scene.Complex.class::isInstance).map(Scene.Complex.class::cast).toList();
    }

    /** The complex as it lies once every rune is keyed: the last one the scene shows laid. */
    private static LaidComplex laid(Scene scene)
    {
        return complexes(scene).stream().filter(complex -> !complex.ghost()).toList().getLast().complex();
    }

    @Test
    void treeFarm_laysEveryRuneWhereItIsPinned()
    {
        var laid = laid(ComplexScenes.treeFarm());

        assertThat(laid.nodes()).hasSize(4);
        assertThat(laid.lines()).hasSize(3);
        assertThat(laid.nodes().get(0).faces()).containsExactly(ComplexScenes.FARM_START);
        assertThat(laid.nodes().get(1).faces()).hasSize(4).contains(ComplexScenes.FARM_PINS.get(0));
        assertThat(laid.nodes().get(2).faces()).hasSize(4).contains(ComplexScenes.FARM_PINS.get(1));
        assertThat(laid.nodes().get(3).faces()).containsExactly(ComplexScenes.FARM_PINS.get(2));
    }

    @Test
    void treeFarm_fellerFacesTheTrunkAndGleanerLiesBesideTheSpot()
    {
        var laid = laid(ComplexScenes.treeFarm());

        var fronts = new HashSet<BlockPos>();
        for (var face : laid.nodes().get(1).faces())
            fronts.add(face.block().relative(face.facing()));
        assertThat(fronts).contains(ComplexScenes.SPOT, ComplexScenes.SPOT.above());

        // On the ground right beside the spot, so its reach of 2.5 blocks round its middle takes in the spot
        var ground = laid.nodes().get(2).faces().stream().map(RuneFace::block).toList();
        assertThat(ground).contains(ComplexScenes.SPOT.below().north());
        assertThat(laid.nodes().get(2).faces()).allMatch(face -> face.facing() == Direction.UP);
    }

    @Test
    void treeFarm_keysThePlanterAndTheFeller()
    {
        var laid = laid(ComplexScenes.treeFarm());

        assertThat(laid.nodes().get(0).key()).isEqualTo(RuneKeys.of(Items.SPRUCE_SAPLING));
        assertThat(laid.nodes().get(1).key()).isEqualTo(RuneKeys.of(Items.SPRUCE_LOG));
        assertThat(laid.nodes().get(2).key()).isNull();
        assertThat(laid.nodes().get(3).key()).isNull();
    }

    @Test
    void treeFarm_showsTheGhostOfEachPinBeforeLaying()
    {
        var ghosts = complexes(ComplexScenes.treeFarm()).stream().filter(Scene.Complex::ghost).toList();

        assertThat(ghosts).isNotEmpty();
        assertThat(ghosts.getLast().complex().nodes()).hasSize(4);
        assertThat(ghosts.getLast().complex().nodes().stream().map(LaidComplex.Node::faces).toList())
                .isEqualTo(laid(ComplexScenes.treeFarm()).nodes().stream().map(LaidComplex.Node::faces).toList());
    }

    @Test
    void treeFarm_endsWithASaplingOnTheSpotAgain()
    {
        var finished = ComplexScenes.treeFarm().finished().stream().filter(place -> place.pos().equals(ComplexScenes.SPOT)).toList();

        assertThat(finished).hasSize(1);
        assertThat(finished.getFirst().state().is(net.minecraft.world.level.block.Blocks.SPRUCE_SAPLING)).isTrue();
    }

    @Test
    void quarry_laysBothBreakersAndAStoreOnEachBarrel()
    {
        var laid = laid(ComplexScenes.quarry());

        assertThat(laid.nodes()).hasSize(4);
        assertThat(laid.lines()).hasSize(4);
        assertThat(laid.nodes().get(0).faces()).hasSize(4).contains(ComplexScenes.QUARRY_START);
        assertThat(laid.nodes().get(1).faces()).hasSize(4).contains(ComplexScenes.QUARRY_PINS.get(0));
        assertThat(laid.nodes().get(2).faces()).containsExactly(ComplexScenes.QUARRY_PINS.get(1));
        assertThat(laid.nodes().get(3).faces()).containsExactly(ComplexScenes.QUARRY_PINS.get(2));
    }

    @Test
    void quarry_digsOutEveryLayerTheBreakersReach()
    {
        var scene = ComplexScenes.quarry();
        var laid = laid(scene);
        var standing = new HashSet<BlockPos>();
        scene.finished().forEach(place -> standing.add(place.pos()));

        for (int breaker = 0; breaker < 2; breaker++)
            for (int y = 0; y < ComplexScenes.LAYERS; y++)
                assertThat(ComplexScenes.dug(laid.nodes().get(breaker), y)).noneMatch(standing::contains);
        assertThat(standing).contains(ComplexScenes.STORE_A, ComplexScenes.STORE_B);
    }

    @Test
    void smelter_gravesARuneForItemsAndOneForBlocks()
    {
        var laid = complexes(ComplexScenes.smelter()).stream().map(Scene.Complex::complex).toList();

        assertThat(laid).hasSize(2).allMatch(complex -> complex.nodes().size() == 1 && complex.lines().isEmpty());
        assertThat(laid.get(0).nodes().getFirst().faces()).containsExactly(ComplexScenes.SMELTER_FACE);
        assertThat(laid.get(1).nodes().getFirst().faces()).containsExactly(ComplexScenes.FIRER_FACE);
        assertThat(ComplexScenes.smelter().finished()).anyMatch(place -> place.state().is(net.minecraft.world.level.block.Blocks.GLASS))
                .noneMatch(place -> place.state().is(net.minecraft.world.level.block.Blocks.SAND));
    }

    @Test
    void cropFarm_laysEveryRuneWhereItIsPinnedAndKeysTheTwoThatTend()
    {
        var laid = laid(ComplexScenes.cropFarm());

        assertThat(laid.nodes()).hasSize(3);
        assertThat(laid.lines()).hasSize(2);
        assertThat(laid.nodes().get(0).faces()).containsExactly(ComplexScenes.CROP_START);
        assertThat(laid.nodes().get(1).faces()).containsExactly(ComplexScenes.CROP_PINS.get(0));
        assertThat(laid.nodes().get(2).faces()).containsExactly(ComplexScenes.CROP_PINS.get(1));
        assertThat(laid.nodes().stream().map(LaidComplex.Node::key).toList())
                .containsExactly(RuneKeys.of(Items.WHEAT_SEEDS), RuneKeys.of(Items.WHEAT_SEEDS), null);
    }

    @Test
    void cropFarm_endsWithTheWholeRowSown()
    {
        var wheat = ComplexScenes.cropFarm().finished().stream().filter(place -> place.state().is(net.minecraft.world.level.block.Blocks.WHEAT))
                .map(Scene.Place::pos).toList();

        assertThat(wheat).hasSize(ComplexScenes.ROW).allMatch(pos -> pos.getY() == 0 && pos.getZ() == 0);
    }

    /** A scene shown with a research must be buildable by whoever has just finished it: a player copying it with a glyph missing is stuck. */
    @Test
    void everyScene_usesOnlyGlyphsItsResearchAndThoseBeforeItTeach() throws IOException
    {
        var woven = taught("woven_runes");
        var supreme = new HashSet<>(woven);
        supreme.addAll(taught("supreme_glyphs"));

        assertThat(taught("graven_faces")).containsAll(glyphs(ComplexScenes.smelter()));
        assertThat(woven).containsAll(glyphs(ComplexScenes.cropFarm()));
        assertThat(supreme).containsAll(glyphs(ComplexScenes.treeFarm())).containsAll(glyphs(ComplexScenes.quarry()));
    }

    private static Set<String> glyphs(Scene scene)
    {
        return complexes(scene).stream().flatMap(complex -> complex.complex().nodes().stream()).flatMap(node -> node.rune().placements().stream())
                .map(placement -> placement.glyph().getSerializedName()).collect(Collectors.toSet());
    }

    /** What a research and every research before it, those it stays hidden until included, teach. */
    private static Set<String> taught(String research) throws IOException
    {
        var json = JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/voidheart/voidheart/research", research + ".json"))).getAsJsonObject();
        var taught = new HashSet<String>();
        if (json.has("glyphs"))
            json.getAsJsonArray("glyphs").forEach(glyph -> taught.add(glyph.getAsString()));
        for (var before : List.of("requires", "hidden_until"))
            if (json.has(before))
                for (var parent : json.getAsJsonArray(before))
                    taught.addAll(taught(parent.getAsString().replace("voidheart:", "")));
        return taught;
    }

    @Test
    void everyScene_playsFromStartToEnd()
    {
        for (var scene : List.of(ComplexScenes.smelter(), ComplexScenes.cropFarm(), ComplexScenes.treeFarm(), ComplexScenes.quarry()))
        {
            var timeline = scene.timeline(text -> 0);
            for (int ticks = 0; ticks <= timeline.total(); ticks++)
                SceneFrame.of(scene, timeline, ticks);
        }
    }
}
