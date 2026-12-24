package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade.GOLD_HUNGER;
import static net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade.LEAN_APPETITE;
import static net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade.SEALING_MAW;
import static net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade.TEMPERED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AppetiteTest
{
    private static final Predicate<Identifier> KNOWS_ALL  = research -> true;
    private static final Predicate<Identifier> KNOWS_NONE = research -> false;

    private static Appetite fedFor(int upgrades)
    {
        return Appetite.EMPTY.fed(AppetiteBalance.UPGRADE_HARDNESS[upgrades - 1]);
    }

    @Test
    void earned_countsEachThresholdReached()
    {
        assertThat(Appetite.EMPTY.earned()).isZero();
        assertThat(Appetite.EMPTY.fed(AppetiteBalance.UPGRADE_HARDNESS[0] - 1).earned()).isZero();
        assertThat(fedFor(1).earned()).isEqualTo(1);
        assertThat(fedFor(3).earned()).isEqualTo(3);
        assertThat(Appetite.EMPTY.fed(1_000_000).earned()).isEqualTo(AppetiteBalance.UPGRADE_HARDNESS.length);
    }

    @Test
    void canTake_needsAnEarnedUpgradeAndItsResearch()
    {
        assertThat(Appetite.EMPTY.canTake(LEAN_APPETITE, KNOWS_ALL)).isFalse();
        assertThat(fedFor(1).canTake(LEAN_APPETITE, KNOWS_ALL)).isTrue();
        assertThat(fedFor(1).canTake(LEAN_APPETITE, KNOWS_NONE)).isFalse();

        var once = fedFor(1).with(LEAN_APPETITE);
        assertThat(once.canTake(TEMPERED, KNOWS_ALL)).as("one earned, one taken").isFalse();
        assertThat(once.fed(AppetiteBalance.UPGRADE_HARDNESS[1]).canTake(LEAN_APPETITE, KNOWS_ALL)).as("never twice").isFalse();
    }

    @Test
    void ringOpen_needsTwoOfTheRingInside()
    {
        var one = fedFor(3).with(LEAN_APPETITE);
        assertThat(one.ringOpen(1)).isTrue();
        assertThat(one.ringOpen(2)).isFalse();
        assertThat(one.with(TEMPERED).ringOpen(2)).isTrue();
        assertThat(one.with(TEMPERED).ringOpen(3)).isFalse();
    }

    @Test
    void canTake_refusesAnUpgradeStillBeingBuilt()
    {
        var open = fedFor(3).with(LEAN_APPETITE).with(TEMPERED);
        assertThat(open.ringOpen(SEALING_MAW.ring())).isTrue();
        assertThat(open.canTake(SEALING_MAW, KNOWS_ALL)).isEqualTo(SEALING_MAW.built());
    }

    @Test
    void upgradeable_onlyWithSomethingToTake()
    {
        assertThat(fedFor(1).upgradeable(KNOWS_ALL)).isTrue();
        assertThat(fedFor(1).upgradeable(KNOWS_NONE)).isFalse();
        assertThat(fedFor(1).with(GOLD_HUNGER).upgradeable(KNOWS_ALL)).isFalse();
    }

    @Test
    void prices_comeWithTheFirstUpgradeOfEachRing()
    {
        assertThat(Appetite.EMPTY.prices()).isEmpty();
        assertThat(Appetite.EMPTY.priceOf(TEMPERED)).contains(AppetitePrice.CHEWING_CARRIES);

        var once = fedFor(2).with(TEMPERED);
        assertThat(once.prices()).containsExactly(AppetitePrice.CHEWING_CARRIES);
        assertThat(once.priceOf(GOLD_HUNGER)).isEmpty();
        assertThat(once.priceOf(SEALING_MAW)).contains(AppetitePrice.PICKY_EATER);
        assertThat(once.pays(AppetitePrice.PICKY_EATER)).isFalse();
    }

    @Test
    void codec_keepsWhatWasEatenAndTaken()
    {
        var appetite = new Appetite(4_200, List.of(GOLD_HUNGER, LEAN_APPETITE));
        var encoded = Appetite.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, appetite).getOrThrow();
        assertThat(Appetite.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow()).isEqualTo(appetite);
    }

    @Test
    void rubbedSapPaysWhatItCanThenLeavesTheRest()
    {
        var sap = RubbedSap.fresh();
        assertThat(sap.isThin()).isFalse();
        float block = 1.5F * net.voxelindustry.voidheart.common.content.sin.SinBalance.DIGGING_EXHAUSTION_PER_HARDNESS;
        int blocks = 0;
        while (sap.unpaid(block) == 0)
        {
            sap = sap.paying(block);
            blocks++;
        }
        assertThat(blocks).isBetween(850, 900);
        assertThat(sap.isThin()).isTrue();
        assertThat(sap.unpaid(block)).isPositive().isLessThan(block);
        assertThat(sap.paying(block)).isEqualTo(RubbedSap.NONE);
        assertThat(RubbedSap.NONE.isGone()).isTrue();
        assertThat(RubbedSap.NONE.unpaid(block)).isEqualTo(block);
    }

    @Test
    void sparedChance_makesUnbreakingCountOneLevelMore()
    {
        for (int level = 0; level <= 3; level++)
        {
            float letThrough = 1F / (level + 1);
            float afterTempered = letThrough * (1 - Appetites.sparedChance(level, 1));
            assertThat(afterTempered).isCloseTo(1F / (level + 2), within(1e-6F));
        }
    }

    @Test
    void fasterToolsEatTheirWayToUpgradesInAboutAsLong()
    {
        assertThat(AppetiteBalance.speedShare(2, 1.5F)).as("a slow tool gets no more than full").isEqualTo(1);
        assertThat(AppetiteBalance.speedShare(AppetiteBalance.FULL_SPEED, 1.5F)).isEqualTo(1);
        // Stone takes an iron pickaxe 8 ticks and the wait of 5, a netherite one with Efficiency V (9 + 26) 2 and the wait
        assertThat(AppetiteBalance.speedShare(35, 1.5F)).isCloseTo(7 / 13F, within(1e-4F));
        // Deepslate, twice as hard, leaves the wait a smaller part of the time
        assertThat(AppetiteBalance.speedShare(35, 3)).isCloseTo(8 / 20F, within(1e-4F));
        assertThat(AppetiteBalance.speedShare(12, 1.5F)).isLessThan(AppetiteBalance.speedShare(9, 1.5F));
    }
}
