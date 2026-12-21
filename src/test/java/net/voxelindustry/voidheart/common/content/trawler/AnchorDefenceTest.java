package net.voxelindustry.voidheart.common.content.trawler;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AnchorDefenceTest
{
    @Test
    void aBlow_cracksTheRibFacingIt()
    {
        var defence = new AnchorDefence();
        assertThat(defence.ribFor(3, 0)).isZero();
        assertThat(defence.ribFor(0, 3)).as("south, a quarter turn on").isEqualTo(1);
        assertThat(defence.ribFor(-3, 0)).isEqualTo(2);
        assertThat(defence.ribFor(1, -1.8)).as("nearer north than east").isEqualTo(3);

        assertThat(defence.hit(-3, 0)).isEqualTo(AnchorDefence.Outcome.ABSORBED);
        assertThat(defence.ribs() & 1 << 2).isZero();
        assertThat(defence.ribFor(-3, 0)).as("the next standing rib takes it").isIn(1, 3);
    }

    @Test
    void everyRib_thenSixHits_breakTheAnchor()
    {
        var defence = new AnchorDefence();
        for (int hit = 0; hit < AnchorDefence.RIBS - 1; hit++)
            assertThat(defence.hit(1, 0)).isEqualTo(AnchorDefence.Outcome.ABSORBED);
        assertThat(defence.hit(1, 0)).isEqualTo(AnchorDefence.Outcome.RIBS_DOWN);
        assertThat(defence.isShielded()).isFalse();
        assertThat(defence.ribFor(1, 0)).isEqualTo(-1);

        for (int hit = 0; hit < TrawlBalance.ANCHOR_HITS - 1; hit++)
            assertThat(defence.hit(1, 0)).isEqualTo(AnchorDefence.Outcome.ANCHOR_HIT);
        assertThat(defence.hit(1, 0)).isEqualTo(AnchorDefence.Outcome.ANCHOR_BROKEN);
    }

    @Test
    void brokenRibs_standAgainAfterALullWithoutHits()
    {
        var defence = new AnchorDefence();
        defence.hit(1, 0);
        defence.hit(-1, 0);
        for (int tick = 1; tick < TrawlBalance.RIB_LULL_TICKS; tick++)
            assertThat(defence.tick()).isFalse();
        assertThat(AnchorDefence.regrowth(defence.lull())).isGreaterThan(0.99F).isLessThan(1);
        assertThat(defence.tick()).isTrue();
        assertThat(defence.ribs()).isEqualTo(AnchorDefence.ALL_RIBS);
        assertThat(defence.lull()).isZero();
    }

    @Test
    void aHit_startsTheLullOver_andTheAnchorsOwnHitsNeverComeBack()
    {
        var defence = new AnchorDefence(0, TrawlBalance.ANCHOR_HITS, 0);
        defence.hit(0, 1);
        for (int tick = 0; tick < TrawlBalance.RIB_LULL_TICKS / 2; tick++)
            defence.tick();
        defence.hit(0, 1);
        assertThat(defence.lull()).isZero();
        for (int tick = 0; tick < TrawlBalance.RIB_LULL_TICKS; tick++)
            defence.tick();
        assertThat(defence.ribs()).isEqualTo(AnchorDefence.ALL_RIBS);
        assertThat(defence.anchorHits()).isEqualTo(TrawlBalance.ANCHOR_HITS - 2);
    }

    @Test
    void savedState_isKeptInBounds()
    {
        var defence = new AnchorDefence(0xFFFF, 99, -5);
        assertThat(defence.ribs()).isEqualTo(AnchorDefence.ALL_RIBS);
        assertThat(defence.anchorHits()).isEqualTo(TrawlBalance.ANCHOR_HITS);
        assertThat(defence.lull()).isZero();
    }

    @Test
    void aSwallowedRib_staysDownThroughTheLull_untilItIsRetchedUp()
    {
        var defence = new AnchorDefence();
        int rib = defence.ribFor(3, 0);
        defence.hit(3, 0);
        defence.eat(rib);
        defence.hit(-3, 0);
        assertThat(defence.eaten()).isEqualTo(1 << rib);

        for (int tick = 0; tick < TrawlBalance.RIB_LULL_TICKS; tick++)
            defence.tick();
        assertThat(defence.ribs()).as("the other broken rib grows back").isEqualTo(AnchorDefence.ALL_RIBS & ~(1 << rib));
        for (int tick = 0; tick < TrawlBalance.RIB_LULL_TICKS * 2; tick++)
            assertThat(defence.tick()).as("nothing left to grow").isFalse();

        assertThat(defence.retch()).isTrue();
        assertThat(defence.ribs()).isEqualTo(AnchorDefence.ALL_RIBS);
        assertThat(defence.eaten()).isZero();
        assertThat(defence.retch()).as("nothing left to retch").isFalse();
    }

    @Test
    void onlyABrokenRib_canBeSwallowed_andSavedSwallowedRibsStayDown()
    {
        var defence = new AnchorDefence();
        defence.eat(0);
        assertThat(defence.eaten()).as("a standing rib isn't torn off").isZero();

        var saved = new AnchorDefence(AnchorDefence.ALL_RIBS, TrawlBalance.ANCHOR_HITS, 0, 0b0101);
        assertThat(saved.ribs()).isEqualTo(0b1010);
        assertThat(saved.eaten()).isEqualTo(0b0101);
    }
}
