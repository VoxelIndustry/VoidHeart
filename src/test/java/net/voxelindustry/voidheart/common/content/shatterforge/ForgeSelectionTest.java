package net.voxelindustry.voidheart.common.content.shatterforge;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.beam.BeamComposition;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ForgeSelectionTest
{
    private static final EssenceType FIERY = new EssenceType(Identifier.fromNamespaceAndPath("voidheart", "fiery"), "fiery", null, null);
    private static final EssenceType STILLNESS = new EssenceType(Identifier.fromNamespaceAndPath("voidheart", "stillness"), "stillness", null, null);

    private static ShatterForgeRecipe arrogantIron;
    private static ShatterForgeRecipe seethingSteel;
    private static ShatterForgeRecipe listlessLead;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);

        arrogantIron = recipe("arrogant_iron", Items.NETHERITE_SCRAP, 3, Map.of());
        seethingSteel = recipe("seething_steel", Items.BLAZE_ROD, 3, Map.of(FIERY, 2));
        listlessLead = recipe("listless_lead", Items.PRISMARINE_SHARD, 3, Map.of(STILLNESS, 2));
    }

    private static ShatterForgeRecipe recipe(String name, net.minecraft.world.item.Item output, int monolithCount, Map<EssenceType, Integer> aspects)
    {
        return new ShatterForgeRecipe(Identifier.fromNamespaceAndPath("voidheart", name), output, Items.IRON_INGOT, 60, monolithCount, aspects, aspects.isEmpty() ? 0 : 1000);
    }

    private static List<ShatterForgeRecipe> iron()
    {
        return List.of(arrogantIron, seethingSteel, listlessLead);
    }

    @Test
    void runnable_givenAFieryBeam_thenTheFieryRecipeFirst()
    {
        var runnable = ForgeSelection.runnable(iron(), BeamComposition.of(FIERY, 3), 2);

        assertThat(runnable).containsExactly(seethingSteel, arrogantIron);
    }

    @Test
    void runnable_givenTooFewPairs_thenNothing()
    {
        assertThat(ForgeSelection.runnable(iron(), BeamComposition.of(FIERY, 3), 1)).isEmpty();
    }

    @Test
    void choose_givenEssenceForAll_thenTheMostDemanding()
    {
        var choice = ForgeSelection.choose(iron(), BeamComposition.of(FIERY, 3), 2, null, recipe -> true);

        assertThat(choice.recipe()).isSameAs(seethingSteel);
        assertThat(choice.error()).isNull();
    }

    @Test
    void choose_givenUnpinnedAndShortOfFiery_thenFallsBackToTheNextRecipe()
    {
        var choice = ForgeSelection.choose(iron(), BeamComposition.of(FIERY, 3), 2, null, recipe -> recipe != seethingSteel);

        assertThat(choice.recipe()).isSameAs(arrogantIron);
    }

    @Test
    void choose_givenPinnedAndShortOfFiery_thenWaitsForEssence()
    {
        var choice = ForgeSelection.choose(iron(), BeamComposition.of(FIERY, 3), 2, seethingSteel.getId(), recipe -> recipe != seethingSteel);

        assertThat(choice.recipe()).isNull();
        assertThat(choice.error()).isEqualTo(FormationError.NOT_ENOUGH_ESSENCE);
    }

    @Test
    void choose_givenPinnedToAnAspectTheBeamLacks_thenMissingAspects()
    {
        var choice = ForgeSelection.choose(iron(), BeamComposition.of(FIERY, 3), 2, listlessLead.getId(), recipe -> true);

        assertThat(choice.recipe()).isNull();
        assertThat(choice.error()).isEqualTo(FormationError.MISSING_ASPECTS);
    }

    @Test
    void choose_givenPinnedWithTooFewPairs_thenTooShortForThePairsItAsks()
    {
        var choice = ForgeSelection.choose(iron(), BeamComposition.of(FIERY, 3), 1, seethingSteel.getId(), recipe -> true);

        assertThat(choice.error()).isEqualTo(FormationError.TOO_SHORT);
        assertThat(choice.pairs()).isEqualTo(3);
    }

    @Test
    void choose_givenPinnedToARecipeForAnotherInput_thenNothingAndNoError()
    {
        var other = Identifier.fromNamespaceAndPath("voidheart", "ravenous_gold");

        var choice = ForgeSelection.choose(iron(), BeamComposition.of(FIERY, 3), 2, other, recipe -> true);

        assertThat(choice.recipe()).isNull();
        assertThat(choice.error()).isNull();
    }

    @Test
    void attuneFromReserve_givenAnUntunedTrackLongEnough_thenTheRecipesAspectsAreAttuned()
    {
        var beam = ForgeSelection.attuneFromReserve(BeamComposition.unattuned(3), seethingSteel);

        assertThat(beam.amount(FIERY)).isEqualTo(2);
        assertThat(beam.unattuned()).isEqualTo(1);
        assertThat(ForgeSelection.fits(seethingSteel, beam, 2)).isTrue();
    }

    @Test
    void attuneFromReserve_givenATrackTooShort_thenTheBeamIsLeftAlone()
    {
        var beam = BeamComposition.unattuned(1);

        assertThat(ForgeSelection.attuneFromReserve(beam, seethingSteel)).isEqualTo(beam);
        assertThat(ForgeSelection.reserveShare(beam, seethingSteel)).isNull();
    }

    @Test
    void reserveShare_givenAnAspectAlreadyTuned_thenOnlyTheRestIsAsked()
    {
        var beam = new BeamComposition(Map.of(FIERY, 1), 2);

        assertThat(ForgeSelection.reserveShare(beam, seethingSteel)).containsExactly(Map.entry(FIERY, 1));
    }

    @Test
    void lacks_givenABuildTheRecipeFits_thenNothing()
    {
        assertThat(ForgeSelection.lacks(seethingSteel, BeamComposition.of(FIERY, 2), 2, 1, true)).isEmpty();
        // Untuned energy is attuned from the reserve
        assertThat(ForgeSelection.lacks(seethingSteel, BeamComposition.unattuned(2), 2, 1, true)).isEmpty();
    }

    @Test
    void lacks_givenTooFewPairs_thenOnlyThePairs()
    {
        // The pair it lacks would bring the untuned energy it lacks too
        assertThat(ForgeSelection.lacks(seethingSteel, BeamComposition.unattuned(1), 1, 1, true))
                .containsExactly(new ForgeLack(ForgeLack.Kind.PAIRS, 3, 2, List.of()));
    }

    @Test
    void lacks_givenABeamTunedToAnotherEssence_thenTheEssenceByName()
    {
        assertThat(ForgeSelection.lacks(listlessLead, BeamComposition.of(FIERY, 2), 2, 1, true))
                .containsExactly(new ForgeLack(ForgeLack.Kind.ASPECTS, 0, 0, List.of(STILLNESS)));
        assertThat(ForgeSelection.lacks(listlessLead, BeamComposition.of(FIERY, 1), 1, 1, true)).extracting(ForgeLack::kind)
                .containsExactly(ForgeLack.Kind.PAIRS, ForgeLack.Kind.ASPECTS);
    }

    @Test
    void lacks_givenNoSourcePillar_thenThePillars()
    {
        assertThat(ForgeSelection.lacks(arrogantIron, BeamComposition.unattuned(2), 2, 0, true))
                .containsExactly(new ForgeLack(ForgeLack.Kind.PILLARS, 1, 0, List.of()));
    }

    @Test
    void lacks_givenAnyBuild_thenEmptyExactlyWhenTheRecipeFits()
    {
        for (var recipe : iron())
            for (int pairs = 0; pairs < 5; pairs++)
                for (int fiery = 0; fiery <= pairs; fiery++)
                {
                    var beam = new BeamComposition(Map.of(FIERY, fiery), pairs - fiery);
                    assertThat(ForgeSelection.lacks(recipe, beam, pairs, 1, true).isEmpty())
                            .isEqualTo(ForgeSelection.fits(recipe, ForgeSelection.attuneFromReserve(beam, recipe), pairs));
                }
    }

    @Test
    void nearestFirst_givenTwoBuilds_thenTheOneNearerToRunningIt()
    {
        var onePairShort = ForgeSelection.lacks(seethingSteel, BeamComposition.unattuned(1), 1, 1, true);
        var twoPairsShort = ForgeSelection.lacks(seethingSteel, BeamComposition.EMPTY, 0, 1, true);
        var broken = List.of(ForgeLack.of(ForgeLack.Kind.BROKEN));

        assertThat(java.util.stream.Stream.of(broken, twoPairsShort, onePairShort).sorted(ForgeLack.NEAREST_FIRST)).containsExactly(onePairShort, twoPairsShort, broken);
        assertThat(ForgeLack.NEAREST_FIRST.compare(List.of(), onePairShort)).isNegative();
    }

    @Test
    void reserveDraw_givenAWholeRequirement_thenTheRecipesWholeDraw()
    {
        assertThat(ForgeSelection.reserveDraw(seethingSteel, 2)).isEqualTo(1000);
        assertThat(ForgeSelection.reserveDraw(seethingSteel, 1)).isEqualTo(500);
    }
}
