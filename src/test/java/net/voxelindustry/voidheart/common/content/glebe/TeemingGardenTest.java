package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

/** How far along a garden is, by how many of its lineages have ripened showing Teeming, and what that does to its lids. */
class TeemingGardenTest
{
    private static class Field extends GlebeField
    {
        final Glebe         glebe     = new Glebe();
        final List<Integer> strangers = new ArrayList<>();
        boolean             dormant;

        Field()
        {
            super(200, 12);
        }

        Glebe.Planting plant(int x, boolean teems)
        {
            var genome = teems ? Genome.pure(SESSILE, FRUIT, TEEMING) : Genome.pure(SESSILE, FRUIT);
            return glebe.plant(genome, at(x, 5));
        }

        Field grown()
        {
            var random = new SplittableRandom(3);
            for (int step = 0; step < GlebeBalance.RIPE_STEPS * 3; step++)
                GlebeTest.round(glebe, this, random);
            return this;
        }

        Lids lids(Glebe.Planting planting)
        {
            return TeemingGarden.lidsOf(glebe, this).getOrDefault(planting.id(), Lids.NONE);
        }

        @Override
        public boolean sameSide(int lineage, int other)
        {
            return strangers.contains(lineage) == strangers.contains(other);
        }

        @Override
        public boolean dormant(long position)
        {
            return dormant;
        }
    }

    @Test
    void aPlaceIsNearAGardenByWhatShowsTeemingAlone()
    {
        var field = new Field();
        field.plant(20, true);
        field.plant(40, false);
        field.grown();
        var garden = TeemingGarden.in(field.glebe, field).getFirst();
        assertThat(garden.plantings()).hasSize(2);
        assertThat(garden.near(centre(26), 10)).isTrue();
        assertThat(garden.near(centre(42), 10)).as("beside a plain strain of it").isFalse();
    }

    private static net.minecraft.world.phys.Vec3 centre(int x)
    {
        return net.minecraft.world.phys.Vec3.atCenterOf(net.minecraft.core.BlockPos.of(at(x, 5)));
    }

    @Test
    void oneLineageHasLidsThatStayShut()
    {
        var field = new Field();
        var teems = field.plant(10, true);
        var plain = field.plant(20, false);
        assertThat(field.lids(teems)).as("a sprout").isEqualTo(Lids.NONE);
        field.grown();
        assertThat(field.lids(teems)).isEqualTo(Lids.SHUT);
        assertThat(field.lids(plain)).isEqualTo(Lids.NONE);
    }

    @Test
    void aSecondNearItOpensBoth()
    {
        var field = new Field();
        var one = field.plant(10, true);
        var other = field.plant(28, true);
        field.grown();
        assertThat(field.lids(one)).isEqualTo(Lids.OPEN);
        assertThat(field.lids(other)).isEqualTo(Lids.OPEN);
    }

    @Test
    void oneFarOffIsAnotherGarden()
    {
        var field = new Field();
        var one = field.plant(10, true);
        var other = field.plant(70, true);
        field.grown();
        assertThat(field.lids(one)).isEqualTo(Lids.SHUT);
        assertThat(field.lids(other)).isEqualTo(Lids.SHUT);
    }

    @Test
    void aPlainStrainBetweenThemJoinsThem()
    {
        var field = new Field();
        var one = field.plant(10, true);
        field.plant(33, false);
        var other = field.plant(56, true);
        field.grown();
        assertThat(field.lids(one)).isEqualTo(Lids.OPEN);
        assertThat(field.lids(other)).isEqualTo(Lids.OPEN);
    }

    @Test
    void anothersGardenCountsForNothing()
    {
        var field = new Field();
        var one = field.plant(10, true);
        var theirs = field.plant(22, true);
        field.strangers.add(theirs.lineage());
        field.grown();
        assertThat(field.lids(one)).isEqualTo(Lids.SHUT);
        assertThat(field.lids(theirs)).isEqualTo(Lids.SHUT);
    }

    @Test
    void whereItLiesDormantThereAreNone()
    {
        var field = new Field();
        var one = field.plant(10, true);
        field.plant(20, true);
        field.dormant = true;
        field.grown();
        assertThat(field.lids(one)).isEqualTo(Lids.NONE);
    }
}
