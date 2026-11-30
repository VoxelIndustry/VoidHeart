package net.voxelindustry.voidheart.common.content.works;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a rebuild holds back lives in the owner's saved works, so after a reload it holds before any Officiant has ticked: a crafting Officiant working
 * first reads it from there and never needs the rebuilding one loaded.
 */
class WorksHoldsTest
{
    @Test
    void holds_givenAReload_thenHeldBeforeAnyOfficiantWorks()
    {
        var holds = new BuildingHolds<String>();
        holds.hold("minecraft:overworld@1", Map.of("oak_planks", 4L));
        holds.hold("minecraft:overworld@2", Map.of("oak_planks", 2L, "glass", 1L));

        var codec = BuildingHolds.codec(Codec.STRING);
        var saved = codec.encodeStart(JsonOps.INSTANCE, holds).getOrThrow();
        var loaded = codec.parse(JsonOps.INSTANCE, saved).getOrThrow();

        // Nothing has worked since the load: the hold is there from the save alone
        assertThat(loaded.held()).containsEntry("oak_planks", 6L).containsEntry("glass", 1L);
        var hoard = Map.of("oak_planks", 6L, "birch_planks", 6L);
        var stairs = new WorksRecipe<>("stairs", StationKind.TABLE, java.util.List.of(new WorksRecipe.Stack<>("stairs", 4L)),
                java.util.List.of(new WorksRecipe.Ingredient<>(java.util.List.of("oak_planks", "birch_planks"), 6)), java.util.List.of(), Map.of());
        assertThat(Ingredients.pick(stairs, item -> hoard.getOrDefault(item, 0L), loaded.held()))
                .containsExactly(new WorksRecipe.Stack<>("birch_planks", 6L));
    }

    @Test
    void hold_givenNothingNeeded_thenReleased()
    {
        var holds = new BuildingHolds<String>();
        assertThat(holds.hold("minecraft:overworld@1", Map.of("oak_planks", 4L))).isTrue();
        assertThat(holds.hold("minecraft:overworld@1", Map.of("oak_planks", 4L))).isFalse();

        assertThat(holds.hold("minecraft:overworld@1", Map.of())).isTrue();
        assertThat(holds.held()).isEmpty();
    }
}
