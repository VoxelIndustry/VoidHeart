package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

/** When the patches of a garden bow: over ten minutes, behind everybody's back or after a minute in sight, and up again once it is no longer so far along. */
class LeaningsTest
{
    private static final int              EVERY = 10;
    private static final Leanings.Watch   NOBODY = (patch, low, high) -> false, ALWAYS = (patch, low, high) -> true;

    private final GlebeField field    = new GlebeField(200, 12);
    private final Glebe      glebe    = new Glebe();
    private final Leanings   leanings = new Leanings();
    private       long       now      = 1000;

    private Glebe.Planting plant(int x, Allele... genes)
    {
        return glebe.plant(Genome.pure(genes), at(x, 5));
    }

    private void garden(int lineages)
    {
        for (int i = 0; i < lineages; i++)
            plant(20 + i * 9, SESSILE, FRUIT, TEEMING);
        plant(20 + lineages * 9, SESSILE, FRUIT);
        grow();
    }

    private void grow()
    {
        var random = new SplittableRandom(3);
        for (int step = 0; step < GlebeBalance.RIPE_STEPS * 3; step++)
            GlebeTest.round(glebe, field, random);
    }

    private void look()
    {
        leanings.look(TeemingGarden.in(glebe, sides()), cell -> cell, now);
    }

    private GlebeGround sides()
    {
        return new GlebeField(200, 12)
        {
            @Override
            public boolean sameSide(int lineage, int other)
            {
                return true;
            }
        };
    }

    private int pass(int ticks, Leanings.Watch watch)
    {
        int stepped = 0;
        for (int passed = 0; passed < ticks; passed += EVERY)
            stepped += leanings.advance(now += EVERY, EVERY, watch).size();
        return stepped;
    }

    private List<Integer> steps()
    {
        return leanings.save().isEmpty() ? List.of() : leanings.save().getFirst().steps();
    }

    @Test
    void aGardenOfTwoLineagesStaysUpright()
    {
        garden(2);
        look();
        assertThat(leanings.nearest(at(20, 5))).isNull();
    }

    @Test
    void oneOfThreeBowsInFourStepsOverTenMinutes()
    {
        garden(3);
        look();
        var spot = leanings.nearest(at(20, 5));
        assertThat(spot).isNotNull();
        assertThat(glebe.cell(spot)).as("a cell of its own under the spot").isNotNull();
        assertThat(BlockPos.getX(spot)).as("the middle of what shows Teeming").isBetween(26, 32);
        assertThat(steps()).hasSizeGreaterThan(3).containsOnly(0);
        pass(5000, NOBODY);
        assertThat(steps()).contains(1).contains(2).doesNotContain(4);
        pass(7000, NOBODY);
        assertThat(steps()).containsOnly(4);
        look();
        assertThat(leanings.nearest(at(20, 5))).isEqualTo(spot);
        assertThat(pass(6000, NOBODY)).isZero();
    }

    @Test
    void aPatchLookedAtWaitsAMinute()
    {
        garden(3);
        look();
        long looked = Leaning.patch(at(30, 5));
        pass(4000, (patch, low, high) -> patch == looked && now / 1000 % 2 == 0);
        assertThat(shown(looked)).as("bows as soon as they look away").isPositive();

        int stepped = 0;
        for (int passed = 0; passed < 12000; passed += EVERY)
            for (var step : leanings.advance(now += EVERY, EVERY, ALWAYS))
            {
                assertThat(step.unseen()).isFalse();
                stepped++;
            }
        assertThat(stepped).as("those always in sight bow as well").isPositive();
        assertThat(steps()).containsOnly(4);
    }

    private int shown(long patch)
    {
        var saved = leanings.save().getFirst();
        return saved.steps().get(saved.patches().indexOf(patch));
    }

    @Test
    void theyStandUpAgainOnceALineageIsGone()
    {
        garden(3);
        look();
        pass(12000, NOBODY);
        var last = glebe.plantings().stream().filter(planting -> glebe.teems(planting, field)).findFirst().orElseThrow();
        for (long cell : last.cells())
            glebe.remove(cell);
        look();
        pass(6000, NOBODY);
        assertThat(steps()).contains(2).doesNotContain(0);
        pass(6000, NOBODY);
        assertThat(leanings.save()).isEmpty();
    }

    @Test
    void aSavedOneGoesOnFromWhereItWas()
    {
        garden(3);
        look();
        pass(6000, NOBODY);
        var again = new Leanings();
        again.restore(leanings.save());
        assertThat(again.save()).isEqualTo(leanings.save());
        again.look(TeemingGarden.in(glebe, sides()), cell -> Leanings.NOWHERE, now);
        assertThat(again.nearest(at(20, 5))).isEqualTo(leanings.nearest(at(20, 5)));
        assertThat(again.advance(now + 12000, EVERY, NOBODY)).isNotEmpty();
        assertThat(again.save().getFirst().steps()).containsOnly(4);
    }

    @Test
    void itMayBudOnlyOnceAllOfItHasComeRound()
    {
        garden(3);
        look();
        pass(12000, NOBODY);
        assertThat(leanings.bowed(now)).as("its last step only just begun").isEmpty();
        pass(3000, NOBODY);
        assertThat(leanings.bowed(now)).hasSize(1);
        long spot = leanings.bowed(now).getFirst().spot();
        assertThat(leanings.bowingTo(spot)).isNotNull();
        assertThat(leanings.bowingTo(spot + 1)).isNull();

        var last = glebe.plantings().stream().filter(planting -> glebe.teems(planting, field)).findFirst().orElseThrow();
        for (long cell : last.cells())
            glebe.remove(cell);
        look();
        assertThat(leanings.bowed(now)).as("nor with a lineage gone").isEmpty();
    }
}
