package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BeamCompositionTest
{
    private static final EssenceType FIERY = new EssenceType(Identifier.fromNamespaceAndPath("voidheart", "fiery"), "x", null, null);
    private static final EssenceType STILLNESS = new EssenceType(Identifier.fromNamespaceAndPath("voidheart", "stillness"), "x", null, null);

    @Test
    void untunedExcept_givenAspectTheCraftDoesNotDraw_thenItFlowsUntuned()
    {
        var beam = new BeamComposition(Map.of(FIERY, 3, STILLNESS, 2), 1);

        var tinted = beam.untunedExcept(Set.of(STILLNESS));

        assertThat(tinted).isEqualTo(new BeamComposition(Map.of(STILLNESS, 2), 4));
        assertThat(tinted.total()).isEqualTo(beam.total());
    }

    @Test
    void untunedExcept_givenCraftDrawingNoAspect_thenWholeBeamUntuned()
    {
        assertThat(BeamComposition.of(FIERY, 3).untunedExcept(Set.of())).isEqualTo(BeamComposition.unattuned(3));
    }
}
