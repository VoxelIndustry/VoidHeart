package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RoadsTest
{
    private static final BlockPos PERCH = at(0);

    private static BlockPos at(int x)
    {
        return new BlockPos(x, 64, 0);
    }

    private static Roads road(int... marks)
    {
        var roads = new Roads();
        roads.addPerch(PERCH);
        for (int mark : marks)
            roads.add(at(mark), null);
        return roads;
    }

    @Test
    void eachMarkFollowsTheLast()
    {
        var roads = road(10, 25, 45);
        assertThat(roads.links()).isEqualTo(Map.of(PERCH, at(10), at(10), at(25), at(25), at(45)));
        assertThat(roads.walked(at(45))).isTrue();
        assertThat(roads.before(at(25))).isEqualTo(at(10));
    }

    @Test
    void oneTooFarFromAllStandsAlone()
    {
        var roads = road(10);
        assertThat(roads.add(at(60), at(10))).isEqualTo(Roads.Laid.ALONE);
        assertThat(roads.walked(at(60))).isFalse();
        assertThat(roads.add(at(33), null)).isEqualTo(Roads.Laid.FOLLOWS);
    }

    @Test
    void oneSetAfterAnotherThatLeadsOnJoinsTheTwo()
    {
        var roads = road(10, 30);
        assertThat(roads.add(at(20), at(10))).isEqualTo(Roads.Laid.BETWEEN);
        assertThat(roads.next(at(10))).isEqualTo(at(20));
        assertThat(roads.next(at(20))).isEqualTo(at(30));
    }

    @Test
    void oneSetTooFarFromTheNextTurnsTheRoadAside()
    {
        var roads = road(10, 30);
        assertThat(roads.add(new BlockPos(10, 64, 20), at(10))).isEqualTo(Roads.Laid.FOLLOWS);
        assertThat(roads.walked(at(30))).isFalse();
        assertThat(roads.marks()).contains(at(30));
    }

    @Test
    void aMarkTakenAwayLeavesTheRoadWholeWhereItCan()
    {
        var roads = road(10, 20, 30, 50);
        roads.remove(at(20));
        assertThat(roads.next(at(10))).isEqualTo(at(30));
        roads.remove(at(30));
        assertThat(roads.next(at(10))).isNull();
        assertThat(roads.marks()).containsExactlyInAnyOrder(at(10), at(50));
        roads.remove(PERCH);
        assertThat(roads.walked(at(10))).isFalse();
    }

    @Test
    void roadsMeetButNeverRunInARing()
    {
        var roads = road(10, 20, 30);
        var other = new BlockPos(20, 64, 15);
        roads.addPerch(other);
        assertThat(roads.join(other, at(20))).isTrue();
        assertThat(roads.walked(at(30))).isTrue();
        assertThat(roads.join(at(30), at(10))).isFalse();
        assertThat(roads.join(at(10), at(10))).isFalse();
        assertThat(roads.join(at(10), at(30))).isTrue();
        assertThat(roads.join(at(10), PERCH)).as("no road leads to a perch").isFalse();
    }

    @Test
    void whatWasSavedOfMarksNoLongerThereIsDropped()
    {
        var roads = new Roads(Set.of(PERCH), Set.of(at(10)), Map.of(PERCH, at(10), at(10), at(20), at(30), at(10)));
        assertThat(roads.links()).isEqualTo(Map.of(PERCH, at(10)));
    }
}
