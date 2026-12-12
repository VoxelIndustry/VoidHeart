package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FontBloodTest
{
    private static final int BOTTLE = AbominationBalance.BOTTLE_DRAUGHTS;
    private static final int FULL   = AbominationBalance.FONT_DRAUGHTS;

    @Test
    void canPour_givenEmptyFont_thenTakesEitherBlood()
    {
        assertThat(FontBlood.canPour(FontBlood.EMPTY, 0, BloodTier.QUICKENED)).isTrue();
        assertThat(FontBlood.canPour(FontBlood.EMPTY, 0, BloodTier.ICHOR)).isTrue();
    }

    @Test
    void canPour_givenTheSameBloodWithRoom_thenTakesIt()
    {
        assertThat(FontBlood.canPour(FontBlood.QUICKENED, FULL - BOTTLE, BloodTier.QUICKENED)).isTrue();
        assertThat(FontBlood.canPour(FontBlood.QUICKENED, FULL - BOTTLE + 1, BloodTier.QUICKENED)).isFalse();
    }

    @Test
    void canPour_givenAnotherBloodStanding_thenNeverMixes()
    {
        assertThat(FontBlood.canPour(FontBlood.QUICKENED, BOTTLE, BloodTier.ICHOR)).isFalse();
        assertThat(FontBlood.canPour(FontBlood.ICHOR, BOTTLE, BloodTier.QUICKENED)).isFalse();
    }

    @Test
    void canPour_givenTheMakersOwnBlood_thenNever()
    {
        assertThat(FontBlood.canPour(FontBlood.EMPTY, 0, BloodTier.MAKER)).isFalse();
    }

    @Test
    void canFill_givenAWholeBottleStanding_thenFills()
    {
        assertThat(FontBlood.canFill(FontBlood.ICHOR, BOTTLE)).isTrue();
        assertThat(FontBlood.canFill(FontBlood.ICHOR, BOTTLE - 1)).isFalse();
        assertThat(FontBlood.canFill(FontBlood.EMPTY, 0)).isFalse();
    }

    @Test
    void dregs_givenLessThanABottleStanding_thenPoursThemAway()
    {
        assertThat(FontBlood.dregs(FontBlood.QUICKENED, BOTTLE - 1)).isTrue();
        assertThat(FontBlood.dregs(FontBlood.QUICKENED, BOTTLE)).isFalse();
        assertThat(FontBlood.dregs(FontBlood.EMPTY, 0)).isFalse();
    }

    @Test
    void heldFor_givenTheMakersBlood_thenWithoutLimit()
    {
        assertThat(FontBlood.heldFor(BloodTier.MAKER, FontBlood.EMPTY, 0)).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void heldFor_givenABottledBlood_thenOnlyWhatStandsOfIt()
    {
        assertThat(FontBlood.heldFor(BloodTier.QUICKENED, FontBlood.QUICKENED, 9)).isEqualTo(9);
        assertThat(FontBlood.heldFor(BloodTier.QUICKENED, FontBlood.ICHOR, 9)).isZero();
        assertThat(FontBlood.heldFor(BloodTier.ICHOR, FontBlood.EMPTY, 0)).isZero();
    }

    @Test
    void fontDraughts_divideIntoWholeBottlesAndSurfaceLevels()
    {
        assertThat(FULL % BOTTLE).isZero();
        assertThat(FULL % OrganFontBlock.SURFACE_LEVELS).isZero();
    }
}
