package net.voxelindustry.voidheart.common.content.rune.face;

import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class FaceInscribingTest
{
    /** An element's essence is looked up through the Graving Table's block entity, which needs the registries, whatever order the tests run in. */
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Without the essences every element would pay in null, and a price paid all in one essence would pass
        if (EssenceRegistry.FIERY == null)
            EssenceRegistry.bootstrap();
    }

    @Test
    void aFacePaysEveryGlyphAgainAndInkOfItsOwn()
    {
        var rune = new Rune(SlateSize.GREATER, List.of(new Placement(OFFERING, 0, 0, 0), new Placement(BURST, 2, 2, 0), new Placement(APPROACH, 0, 2, 0),
                new Placement(STILL, 0, 4, 0)));
        var price = FaceInscribing.Price.of(rune);

        assertThat(price.ink()).isEqualTo(RuneBalance.FACE_INK + BURST.shape().size() + APPROACH.shape().size());
        assertThat(price.levels()).isEqualTo(RuneBalance.ELEMENT_EXPERIENCE);
        assertThat(price.shards()).isEqualTo(Map.of(CrystalHabit.STILL, 1));
        assertThat(price.essences()).isEmpty();
    }

    @Test
    void aComplexPaysEveryNodeItsFaceInkAndEachEdgeInk()
    {
        var fiery = new Rune(SlateSize.LESSER, List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 0, 2, 0), new Placement(TIDE, 2, 2, 0)));
        var stillness = new Rune(SlateSize.LESSER, List.of(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)));
        var other = new Rune(SlateSize.LESSER, List.of(new Placement(FIERY, 0, 0, 0), new Placement(BOLT, 0, 2, 0)));
        var design = new ComplexDesign(List.of(fiery, stillness, other), List.of(new ComplexGraph.Edge(0, 1), new ComplexGraph.Edge(0, 2)));

        var price = ComplexInscribing.price(design);

        int glyphInk = TOUCH.shape().size() + TIDE.shape().size() + TOUCH.shape().size() + BOLT.shape().size();
        assertThat(price.ink()).isEqualTo(glyphInk + 3 * RuneBalance.FACE_INK + 2 * RuneBalance.EDGE_INK);
        assertThat(price.essences()).containsExactlyInAnyOrderEntriesOf(Map.of(EssenceRegistry.FIERY, 2 * RuneBalance.ELEMENT_ESSENCE,
                EssenceRegistry.STILLNESS, RuneBalance.ELEMENT_ESSENCE));
        assertThat(ComplexInscribing.startCharge(design)).containsEntry(FIERY, 2 * RuneBalance.FACE_START_CHARGE)
                .containsEntry(STILLNESS, RuneBalance.FACE_START_CHARGE);
    }
}
