package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** How a garden's bud stands through its twenty minutes, and how its head comes down once cut. */
class BudPostureTest
{
    private static final int STEP = 60, LAST_MINUTE = BudPosture.GROWS - BudPosture.FACES;

    @Test
    void itComesUpAndSwellsThenKeepsItsSize()
    {
        var before = BudPosture.at(0, 0);
        assertThat(before.up(1)).as("nothing of it shows at first").isNegative();
        for (int grown = STEP; grown <= BudPosture.GROWS; grown += STEP)
        {
            var now = BudPosture.at(grown, 0);
            assertThat(now.length()).isGreaterThanOrEqualTo(before.length());
            assertThat(now.radius()).isGreaterThanOrEqualTo(before.radius()).isLessThanOrEqualTo(16);
            assertThat(now.sunk()).isLessThanOrEqualTo(before.sunk()).isNotNegative();
            before = now;
        }
        assertThat(BudPosture.at(BudPosture.GROWS / 2F, 0).radius()).isEqualTo(16);
        assertThat(BudPosture.at(BudPosture.GROWS, 0)).extracting(BudPosture::length, BudPosture::radius, BudPosture::sunk).containsExactly(4.7F, 16F, 0F);
        assertThat(BudPosture.at(BudPosture.GROWS, 0).headUp() + 1).as("about five blocks tall").isBetween(4F, 5.5F);
    }

    @Test
    void itsHeadHangsClearOfTheGroundAndLifts()
    {
        float over = 180;
        for (int grown = BudPosture.GROWS / 10; grown <= LAST_MINUTE; grown += STEP)
        {
            var now = BudPosture.at(grown, 0);
            assertThat(now.headUp() - now.headTall() / 2).as("at " + grown).isGreaterThan(-0.05F);
            assertThat(now.bend()).isLessThanOrEqualTo(over);
            over = now.bend();
        }
        assertThat(BudPosture.at(BudPosture.GROWS / 2F, 0).bend()).as("its face still to the soil at half its time").isEqualTo(178);
        assertThat(BudPosture.at(LAST_MINUTE, 0).bend()).isCloseTo(75, within(0.01F));
    }

    @Test
    void itFacesSomebodyAndPartsOnlyInItsLastMinute()
    {
        assertThat(BudPosture.at(LAST_MINUTE, -40)).isEqualTo(BudPosture.at(LAST_MINUTE, 20));
        assertThat(BudPosture.at(LAST_MINUTE, 0).parted()).isZero();
        assertThat(BudPosture.at(BudPosture.GROWS, -30).bend()).as("down at somebody under it").isEqualTo(120);
        assertThat(BudPosture.at(BudPosture.GROWS, -90).bend()).as("never past what its stem allows").isEqualTo(140);
        assertThat(BudPosture.at(BudPosture.GROWS, 0).parted()).isEqualTo(1);
    }

    @Test
    void itsStemRunsUnbroken()
    {
        for (int grown = 0; grown <= BudPosture.GROWS; grown += 400)
        {
            var now = BudPosture.at(grown, 10);
            for (int i = 0; i < 100; i++)
            {
                float a = i / 100F, b = (i + 1) / 100F;
                double far = Math.hypot(now.up(b) - now.up(a), now.out(b) - now.out(a));
                assertThat(far).isCloseTo(now.length() / 100, within(0.002));
            }
        }
    }

    @Test
    void itSwellsOftenerNearTheEnd()
    {
        assertThat(BudPosture.pace(0)).isGreaterThan(BudPosture.pace(BudPosture.GROWS / 2F));
        assertThat(BudPosture.pace(BudPosture.GROWS / 2F)).isGreaterThan(BudPosture.pace(BudPosture.GROWS));
        boolean rolled = false;
        for (int beat = 0; beat < 2000; beat++)
        {
            assertThat(BudPosture.swell(12000, beat)).isBetween(0F, 1F);
            float rolling = BudPosture.rolling(12000, beat);
            assertThat(rolling).isLessThan(1);
            rolled |= rolling >= 0;
        }
        assertThat(rolled).isTrue();
    }

    @Test
    void aCutHeadFallsToTheGroundOnItsSideAndBrowns()
    {
        for (int grown : new int[] { 3000, 12000, 19200, 24000 })
        {
            var from = BudPosture.at(grown, 0);
            var before = BudFall.at(0, from);
            assertThat(before.up()).isCloseTo(Math.max(from.headUp(), from.radius() / 16), within(0.001F));
            assertThat(before.dead()).isZero();
            for (int cut = 1; cut <= GardenBuds.LIES; cut++)
            {
                var now = BudFall.at(cut, from);
                assertThat(now.up()).isLessThanOrEqualTo(before.up()).isGreaterThanOrEqualTo(from.radius() / 16);
                assertThat(now.dead()).isGreaterThanOrEqualTo(before.dead());
                before = now;
            }
            assertThat(before.up()).isEqualTo(from.radius() / 16);
            assertThat(before.tipped()).isEqualTo(90);
            assertThat(before.dead()).isEqualTo(1);
            assertThat(before.aside()).isCloseTo(BudFall.rolls(from.radius()), within(0.001F));
        }
    }
}
