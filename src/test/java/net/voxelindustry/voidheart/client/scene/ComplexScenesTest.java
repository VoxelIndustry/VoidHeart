package net.voxelindustry.voidheart.client.scene;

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

import java.util.HashSet;
import java.util.List;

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
    void bothScenes_playFromStartToEnd()
    {
        for (var scene : List.of(ComplexScenes.treeFarm(), ComplexScenes.quarry()))
        {
            var timeline = scene.timeline(text -> 0);
            for (int ticks = 0; ticks <= timeline.total(); ticks++)
                SceneFrame.of(scene, timeline, ticks);
        }
    }
}
