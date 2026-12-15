package net.voxelindustry.voidheart.common.content.shatterforge;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.BiPredicate;

import static org.assertj.core.api.Assertions.assertThat;

class ForgeIngredientsTest
{
    /** An ingredient takes every item whose name starts with it. */
    private static final BiPredicate<String, String> PREFIX = (ingredient, item) -> item.startsWith(ingredient);

    @Test
    void assign_givenItemsInAnotherOrder_thenMatchesEach()
    {
        var assignment = ForgeIngredients.assign(List.of("shell", "shard"), List.of("shard", "shell"), PREFIX);

        assertThat(assignment).containsExactly(1, 0);
    }

    @Test
    void assign_givenGreedyPickWouldStrand_thenBacktracks()
    {
        // "echo_shard" fits both ingredients; taken by the wider one first, the other item would have none left
        var assignment = ForgeIngredients.assign(List.of("echo_shard", "echo_dust"), List.of("echo", "echo_shard"), PREFIX);

        assertThat(assignment).containsExactly(1, 0);
    }

    @Test
    void assign_givenAnItemTooMany_thenNull()
    {
        assertThat(ForgeIngredients.assign(List.of("shell", "shard", "dirt"), List.of("shell", "shard"), PREFIX)).isNull();
    }

    @Test
    void assign_givenAnItemTheRecipeDoesNotAsk_thenNull()
    {
        assertThat(ForgeIngredients.assign(List.of("shell", "dirt"), List.of("shell", "shard"), PREFIX)).isNull();
    }

    @Test
    void assign_givenTwoOfOneIngredient_thenNull()
    {
        assertThat(ForgeIngredients.assign(List.of("shell", "shell"), List.of("shell", "shard"), PREFIX)).isNull();
    }

    @Test
    void assign_givenNothingHeld_thenNull()
    {
        assertThat(ForgeIngredients.assign(List.<String>of(), List.<String>of(), PREFIX)).isNull();
    }
}
