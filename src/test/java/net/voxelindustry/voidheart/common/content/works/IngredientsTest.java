package net.voxelindustry.voidheart.common.content.works;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class IngredientsTest
{
    // Stairs from six planks of either kind, oak listed first
    private static final WorksRecipe<String> STAIRS = new WorksRecipe<>("stairs", StationKind.TABLE, List.of(new WorksRecipe.Stack<>("stairs", 4)),
            List.of(new WorksRecipe.Ingredient<>(List.of("oak_planks", "birch_planks"), 6)), List.of(), Map.of());

    @Test
    void pick_givenTheFirstOptionHeldForABuilding_thenTakesTheOther()
    {
        var hoard = Map.of("oak_planks", 6L, "birch_planks", 6L);

        var picks = Ingredients.pick(STAIRS, item -> hoard.getOrDefault(item, 0L), Map.of("oak_planks", 4L));

        assertThat(picks).containsExactly(new WorksRecipe.Stack<>("birch_planks", 6L));
    }

    @Test
    void pick_givenStockBroughtSinceTheBuildingWasSurveyed_thenStillHoldsIt()
    {
        // The building's need is held as a count of items, not as what the hoard held when it was surveyed: planks brought later are held too
        var held = Map.of("oak_planks", 6L);
        var hoard = Map.of("oak_planks", 6L);

        assertThat(Ingredients.pick(STAIRS, item -> hoard.getOrDefault(item, 0L), held)).isNull();
    }

    @Test
    void pick_givenMoreThanTheBuildingHolds_thenUsesTheRest()
    {
        var hoard = Map.of("oak_planks", 10L);

        assertThat(Ingredients.pick(STAIRS, item -> hoard.getOrDefault(item, 0L), Map.of("oak_planks", 4L)))
                .containsExactly(new WorksRecipe.Stack<>("oak_planks", 6L));
    }

    @Test
    void spare_givenMoreHeldThanHad_thenNone()
    {
        assertThat(Ingredients.spare(3, 5)).isZero();
        assertThat(Ingredients.spare(8, 5)).isEqualTo(3);
    }
}
