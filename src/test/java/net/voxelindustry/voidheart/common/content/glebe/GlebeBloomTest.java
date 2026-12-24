package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeTest.round;
import static org.assertj.core.api.Assertions.assertThat;

/** The one bloom a Sessile Essence clump raises, and the tap where a Rhizome's sap comes up. */
class GlebeBloomTest
{
    private static final Genome CLUMP = Genome.pure(SESSILE, ESSENCE, FIXED);
    private static final Genome ROOTS = Genome.pure(RHIZOME, SAP, FIXED);
    private static final int    GROWN = GlebeBalance.GROWN_STEPS;
    private static final int    RIPE  = GlebeBalance.RIPE_STEPS;

    private static void rounds(Glebe glebe, GlebeGround ground, int steps)
    {
        var random = new SplittableRandom(7);
        for (int step = 0; step < steps; step++)
            round(glebe, ground, random);
    }

    private static Glebe laid(Genome genome, long origin, int age, long... cells)
    {
        var saved = new ArrayList<Glebe.SavedCell>();
        for (long cell : cells)
            saved.add(new Glebe.SavedCell(cell, 0, age));
        return Glebe.restore(1, 1, List.of(new Glebe.SavedLineage(0, 64)), List.of(new Glebe.SavedPlanting(0, 0, genome, List.of(), origin)), saved);
    }

    @Test
    void aClumpRaisesOneBloomThatPoursForAllOfIt()
    {
        var glebe = new Glebe();
        var field = new GlebeField(24, 24);
        int id = glebe.plant(CLUMP, at(12, 12)).id();
        rounds(glebe, field, 400);
        assertThat(glebe.planting(id).cells()).hasSize(GlebeBalance.SESSILE_CELLS);
        assertThat(glebe.heads(id)).hasSize(1);
        assertThat(glebe.great(glebe.heads(id)[0])).isTrue();
        assertThat(glebe.bloomOf(id)).containsExactlyInAnyOrder(glebe.planting(id).cells());
        assertThat(glebe.cost(id)).as("a clump in bloom rests").isZero();
    }

    @Test
    void twoClumpsMayBloomSideBySide()
    {
        var glebe = new Glebe();
        var field = new GlebeField(6, 3);
        int left = glebe.plant(CLUMP, at(1, 1)).id();
        int right = glebe.plant(CLUMP, at(4, 1)).id();
        rounds(glebe, field, 400);
        assertThat(glebe.plantings()).extracting(Glebe.Planting::id).contains(left, right);
        assertThat(glebe.plantings()).allSatisfy(planting -> assertThat(glebe.heads(planting.id())).hasSize(1));
    }

    @Test
    void aClumpWhoseBloomIsCutRaisesAnother()
    {
        var glebe = new Glebe();
        var field = new GlebeField(24, 24);
        int id = glebe.plant(CLUMP, at(12, 12)).id();
        rounds(glebe, field, 400);
        glebe.harvest(glebe.heads(id)[0]);
        assertThat(glebe.bloomOf(id)).as("none pours while none stands").isEmpty();
        rounds(glebe, field, 4 * (RIPE - GROWN));
        assertThat(glebe.heads(id)).hasSize(1);
    }

    @Test
    void anOldClumpRipeAllOverShutsAllButOne()
    {
        var glebe = laid(CLUMP, Glebe.NOWHERE, RIPE, at(4, 4), at(5, 4), at(6, 4), at(4, 5), at(5, 5), at(6, 5));
        assertThat(glebe.shutBlooms().size()).isEqualTo(5);
        assertThat(glebe.heads(0)).hasSize(1);
        assertThat(glebe.great(glebe.heads(0)[0])).isTrue();
        assertThat(glebe.bloomOf(0)).hasSize(6);
        assertThat(glebe.shutBlooms().isEmpty()).isTrue();
    }

    @Test
    void sapComesUpWhereItWasPlantedNearestCellsFirst()
    {
        var glebe = laid(ROOTS, at(5, 5), RIPE, at(3, 5), at(4, 5), at(5, 5), at(6, 5), at(9, 5));
        assertThat(glebe.tapOf(0)).isEqualTo(at(5, 5));
        assertThat(glebe.tapped(0)).isEqualTo(at(5, 5));
        glebe.harvest(at(5, 5));
        assertThat(glebe.tapOf(0)).as("the tap stays where it was planted").isEqualTo(at(5, 5));
        assertThat(BlockPos.of(glebe.tapped(0)).distManhattan(BlockPos.of(at(5, 5)))).isEqualTo(1);
        for (int x : new int[] { 3, 4, 6 })
            glebe.harvest(at(x, 5));
        assertThat(glebe.tapped(0)).isEqualTo(at(9, 5));
        glebe.harvest(at(9, 5));
        assertThat(glebe.tapped(0)).isEqualTo(Glebe.NOWHERE);
    }

    @Test
    void theTapMovesToTheNearestCellWhileItsOwnIsGone()
    {
        var glebe = laid(ROOTS, at(5, 5), GROWN, at(7, 5), at(9, 5));
        assertThat(glebe.tapOf(0)).isEqualTo(at(7, 5));
        assertThat(glebe.tapped(0)).isEqualTo(Glebe.NOWHERE);
        assertThat(laid(Genome.pure(RUNNER, SAP), at(5, 5), RIPE, at(5, 5)).tapOf(0)).as("only a Rhizome's").isEqualTo(Glebe.NOWHERE);
    }

    @Test
    void whereItWasPlantedIsSavedAndGuessedWhereItWasnt()
    {
        var glebe = laid(ROOTS, at(5, 5), RIPE, at(7, 5), at(8, 5), at(9, 5));
        assertThat(glebe.savedPlantings().getFirst().origin()).isEqualTo(at(5, 5));
        assertThat(laid(ROOTS, Glebe.NOWHERE, RIPE, at(7, 5), at(8, 5), at(9, 5)).tapOf(0)).isEqualTo(at(8, 5));
        var json = GlebeCodecs.PLANTING.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, glebe.savedPlantings().getFirst()).getOrThrow().getAsJsonObject();
        assertThat(GlebeCodecs.PLANTING.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(glebe.savedPlantings().getFirst());
        json.remove("origin");
        assertThat(GlebeCodecs.PLANTING.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow().origin()).isEqualTo(Glebe.NOWHERE);
    }
}
