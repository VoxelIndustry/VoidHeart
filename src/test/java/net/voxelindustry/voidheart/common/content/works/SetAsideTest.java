package net.voxelindustry.voidheart.common.content.works;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SetAsideTest
{
    private static final List<String> STAIRS = List.of("table_stairs", "cut_stairs", "forge_stairs");

    @Test
    void setAside_givenAWayOfTheItem_thenSetsItAside()
    {
        assertThat(SetAside.setAside(STAIRS, Set.of("other_item"), "table_stairs")).containsExactly("other_item", "table_stairs");
    }

    @Test
    void setAside_givenTheLastWayLeft_thenSetsItAsideToo()
    {
        assertThat(SetAside.setAside(STAIRS, Set.of("table_stairs", "cut_stairs"), "forge_stairs"))
                .containsExactlyInAnyOrder("table_stairs", "cut_stairs", "forge_stairs");
    }

    @Test
    void setAside_givenAnotherItemsWay_thenChangesNothing()
    {
        assertThat(SetAside.setAside(STAIRS, Set.of("cut_stairs"), "other_item")).containsExactly("cut_stairs");
    }

    @Test
    void bringBack_givenSeveralWaysAside_thenBringsBackTheLastSetAside()
    {
        var aside = new java.util.LinkedHashSet<>(List.of("cut_stairs", "other_item", "table_stairs"));

        assertThat(SetAside.bringBack(STAIRS, aside)).containsExactly("cut_stairs", "other_item");
    }

    @Test
    void bringBack_givenNoWayOfTheItemAside_thenLeavesOtherItemsAlone()
    {
        assertThat(SetAside.bringBack(STAIRS, Set.of("other_item"))).containsExactly("other_item");
    }

    @Test
    void plan_givenTheWastefulWaySetAside_thenPlansWithTheOther()
    {
        // Six blocks make four stairs at the table, one block makes one at the stonecutter
        var table = new WorksRecipe<>("table_stairs", StationKind.TABLE, List.of(new WorksRecipe.Stack<>("stairs", 4)),
                List.of(new WorksRecipe.Ingredient<>(List.of("block"), 6)), List.of(), Map.of());
        var cut = new WorksRecipe<>("cut_stairs", StationKind.STONECUTTER, List.of(new WorksRecipe.Stack<>("stairs", 1)),
                List.of(new WorksRecipe.Ingredient<>(List.of("block"), 1)), List.of(), Map.of());
        var setAside = SetAside.setAside(List.of("table_stairs", "cut_stairs"), Set.of(), "table_stairs");
        var recipes = new HashMap<String, List<WorksRecipe<String>>>();
        recipes.put("stairs", java.util.stream.Stream.of(table, cut).filter(recipe -> !setAside.contains(recipe.id())).toList());

        var plan = WorksPlan.plan(item -> recipes.getOrDefault(item, List.of()), Map.of("block", 64L), "stairs", 8);

        assertThat(plan.nodes().get("stairs").recipe()).isEqualTo(cut);
        assertThat(plan.nodes().get("block").needed()).isEqualTo(8);
    }

    @Test
    void plan_givenEveryWaySetAside_thenTheItemIsLackingRatherThanFallingBack()
    {
        var recipes = Map.<String, List<WorksRecipe<String>>>of();

        var plan = WorksPlan.plan(item -> recipes.getOrDefault(item, List.of()), Map.of("block", 64L), "stairs", 8);

        assertThat(plan.lacking()).containsEntry("stairs", 8L);
    }
}
