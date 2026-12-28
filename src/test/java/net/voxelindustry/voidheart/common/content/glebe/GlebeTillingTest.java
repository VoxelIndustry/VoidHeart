package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

class GlebeTillingTest
{
    private static final Genome SESSILE_STRAIN = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED);

    @Test
    void aCellRipeningIsToldOnceForItsLineage()
    {
        var field = new GlebeField(1, 1);
        var glebe = new Glebe();
        var planting = glebe.plant(SESSILE_STRAIN, at(0, 0));
        var random = new SplittableRandom(3);
        for (int step = 0; step < GlebeBalance.RIPE_STEPS + 5; step++)
            GlebeTest.round(glebe, field, random);
        assertThat(glebe.tilledPending()).isEqualTo(1);
        var tilled = glebe.tilled();
        assertThat(tilled).containsExactly(new Glebe.Tilled(planting.lineage(), planting.id(), planting.genome(), at(0, 0), Glebe.Tilling.RIPENED));
        assertThat(glebe.tilled()).isEmpty();
    }

    @Test
    void reapingAndRemovingAreTold()
    {
        var glebe = new Glebe();
        var planting = glebe.plant(SESSILE_STRAIN, at(0, 0));
        glebe.quicken(at(0, 0), new GlebeField(16, 16));
        glebe.quicken(at(0, 0), new GlebeField(16, 16));
        glebe.harvest(at(0, 0));
        glebe.remove(at(0, 0));
        assertThat(glebe.tilled()).extracting(Glebe.Tilled::tilling)
                .containsExactly(Glebe.Tilling.RIPENED, Glebe.Tilling.REAPED, Glebe.Tilling.LOST);
        assertThat(glebe.lineageAt(at(0, 0))).isEqualTo(Glebe.NONE);
        assertThat(planting.lineage()).isNotEqualTo(Glebe.NONE);
    }

    @Test
    void aCellTakenByARivalIsLostToItsOwnLineage()
    {
        var field = new GlebeField(16, 1);
        var glebe = new Glebe();
        var weak = glebe.plant(GlebeTest.YIELDING, at(0, 0));
        glebe.plant(GlebeTest.OVERGROWER, at(15, 0));
        var random = new SplittableRandom(5);
        boolean lost = false;
        for (int step = 0; step < 1200 && !lost; step++)
        {
            GlebeTest.round(glebe, field, random);
            lost = glebe.tilled().stream().anyMatch(tilled -> tilled.lineage() == weak.lineage() && tilled.tilling() == Glebe.Tilling.LOST);
        }
        assertThat(lost).isTrue();
    }

    @Test
    void aParasiteBesideAGrownHostOfAnotherLineageHasAHost()
    {
        var glebe = new Glebe();
        var field = new GlebeField(16, 16);
        var parasite = Genome.pure(CARPET, SESSILE, LIGHT, NOTHING, INERT, PARASITIC, FIXED);
        glebe.plant(parasite, at(0, 0));
        glebe.plant(SESSILE_STRAIN, at(1, 0));
        assertThat(glebe.hasHost(at(0, 0), field)).as("a sprouting host").isFalse();
        for (int i = 0; i < GlebeBalance.GROWN_STEPS; i++)
            glebe.quicken(at(1, 0), field);
        assertThat(glebe.hasHost(at(0, 0), field)).as("a grown host").isTrue();
        assertThat(glebe.hasHost(at(1, 0), field)).as("the host isn't parasitic").isFalse();
    }
}
