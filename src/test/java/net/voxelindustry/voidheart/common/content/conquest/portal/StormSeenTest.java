package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class StormSeenTest
{
    /** What light the portal throws round it dips while its landing may fall, and holds otherwise. */
    @Test
    void itsLightDipsOnlyWhileDire()
    {
        var light = new Storming(false, true, List.of());
        var dire = new Storming(true, true, List.of());
        assertThat(LongStream.range(0, 2000).mapToDouble(light::light)).allSatisfy(share -> assertThat(share).isEqualTo(1));
        var dips = LongStream.range(0, 2000).mapToDouble(dire::light).summaryStatistics();
        assertThat(dips.getMin()).isBetween(0.3, 0.5);
        assertThat(dips.getMax()).isGreaterThan(0.95);
    }

    private final StormSeen seen = new StormSeen();

    private static WarSight.Bodies bodies(String kind, int width, int count)
    {
        return new WarSight.Bodies(kind, width, count);
    }

    private static int count(Storming storming, String kind)
    {
        return storming.foes().stream().filter(foe -> foe.kind().equals(kind)).mapToInt(Storming.Foe::count).sum();
    }

    @Test
    void showsNothingInPeace()
    {
        assertThat(seen.show(Storm.NONE, false, List.of(bodies("levy", 1, 9)))).isEqualTo(Storming.NONE);
        assertThat(seen.show(Storm.COMES, false, List.of())).isEqualTo(Storming.NONE);
    }

    @Test
    void aFewStandForMany()
    {
        var shown = seen.show(Storm.COMES, false, List.of(bodies("king", 4, 1), bodies("levy", 1, 60), bodies("knight", 2, 20)));
        assertThat(shown.dire()).isTrue();
        assertThat(shown.here()).isFalse();
        assertThat(count(shown, "king")).isEqualTo(1);
        assertThat(shown.foes().stream().mapToInt(Storming.Foe::count).sum()).isBetween(6, StormSeen.PLACES + 3);
    }

    @Test
    void theyFallAsTheirNumbersDo()
    {
        int before = count(seen.show(Storm.BREAKS, true, List.of(bodies("levy", 1, 40))), "levy");
        for (int left = 40; left > 0; left--)
        {
            int shown = count(seen.show(Storm.BREAKS, true, List.of(bodies("levy", 1, left))), "levy");
            assertThat(shown).isBetween(1, before);
            before = shown;
        }
        assertThat(before).isEqualTo(1);
    }

    /** More who come than were first told of are never fewer to see. */
    @Test
    void moreComingNeverTakesAnyAway()
    {
        int before = 0;
        for (int count = 1; count < 80; count++)
        {
            int shown = count(seen.show(Storm.COMES, false, List.of(bodies("levy", 1, count))), "levy");
            assertThat(shown).isGreaterThanOrEqualTo(before);
            before = shown;
        }
        assertThat(before).isLessThanOrEqualTo(StormSeen.PLACES);
    }

    @Test
    void oursGoAsThoseWhoStandThereDo()
    {
        assertThat(seen.left(6, 30, false, true)).isEqualTo(6);
        assertThat(seen.left(6, 30, true, true)).isEqualTo(6);
        assertThat(IntStream.of(20, 15, 10, 5, 1, 0).map(standing -> seen.left(6, standing, true, true)).toArray()).containsExactly(4, 3, 2, 1, 1, 0);
    }

    /** One gone through just now isn't counted at the landing yet, nor taken for lost. */
    @Test
    void nobodyJustThroughIsTakenForLost()
    {
        assertThat(seen.left(1, 0, true, false)).isEqualTo(1);
        assertThat(seen.left(1, 1, true, true)).isEqualTo(1);
        assertThat(seen.left(1, 0, true, true)).isZero();
    }
}
