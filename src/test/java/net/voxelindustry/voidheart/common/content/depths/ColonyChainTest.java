package net.voxelindustry.voidheart.common.content.depths;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ColonyChainTest
{
    @Test
    void length_growsWithDifficulty_withinItsBounds()
    {
        for (int difficulty = DungeonAddress.MIN_DIFFICULTY; difficulty <= DungeonAddress.MAX_DIFFICULTY; difficulty++)
        {
            for (long hash = -5; hash <= 5; hash++)
                assertThat(ColonyChain.length(difficulty, hash)).isBetween(ColonyChain.FEWEST_BELLS, ColonyChain.MOST_BELLS);
        }
        assertThat(ColonyChain.length(DungeonAddress.MAX_DIFFICULTY, 1)).isGreaterThan(ColonyChain.length(DungeonAddress.MIN_DIFFICULTY, 1));
        assertThat(ColonyChain.length(DungeonAddress.MAX_DIFFICULTY, 2)).isEqualTo(ColonyChain.MOST_BELLS);
    }

    @Test
    void cuttingTheMiddle_partsItInTwo()
    {
        var parts = ColonyChain.sever(List.of(0, 1, 2, 3, 4, 5, 6, 7), 3);
        assertThat(parts).containsExactly(List.of(0, 1, 2), List.of(4, 5, 6, 7));
        assertThat(parts).noneMatch(part -> ColonyChain.lone(part.size()));
    }

    @Test
    void cuttingAnEnd_shortensIt()
    {
        assertThat(ColonyChain.sever(List.of(0, 1, 2, 3), 0)).containsExactly(List.of(1, 2, 3));
        assertThat(ColonyChain.sever(List.of(0, 1, 2, 3), 3)).containsExactly(List.of(0, 1, 2));
    }

    @Test
    void cuttingNextToAnEnd_leavesALoneBell_thatDies()
    {
        var parts = ColonyChain.sever(List.of(0, 1, 2, 3), 1);
        assertThat(parts).containsExactly(List.of(0), List.of(2, 3));
        assertThat(ColonyChain.lone(parts.get(0).size())).isTrue();
        assertThat(ColonyChain.lone(parts.get(1).size())).isFalse();
        assertThat(ColonyChain.sever(List.of(0, 1), 0)).allMatch(part -> ColonyChain.lone(part.size()));
    }

    @Test
    void threads_stopShortOfTheFloor_andNeverPassTheirLength()
    {
        assertThat(ColonyChain.threadLength(2)).isEqualTo(2 - ColonyChain.THREAD_FLOOR_GAP, within(1e-9));
        assertThat(ColonyChain.threadLength(20)).isEqualTo(ColonyChain.THREAD_LENGTH);
        assertThat(ColonyChain.threadLength(0.1)).isZero();
        // Hanging at its height, its threads reach low enough to catch a player walking under it
        assertThat(ColonyChain.HOVER - ColonyChain.threadLength(ColonyChain.HOVER)).isLessThan(1.8);
    }

    @Test
    void threads_hangUnderItsFoot()
    {
        var curtain = ColonyChain.threads(new Vec3(10, 64, 10), 3);
        assertThat(curtain.maxY).isEqualTo(64);
        assertThat(curtain.minY).isEqualTo(61);
        assertThat(curtain.contains(10.2, 62, 9.8)).isTrue();
        assertThat(curtain.contains(11, 62, 10)).isFalse();
    }

    @Test
    void follower_hangsOneSpacingBehind_onItsOwnSide()
    {
        var leader = new Vec3(0, 5, 0);
        var spot = ColonyChain.follow(new Vec3(3, 5, 4), leader, ColonyChain.SPACING);
        assertThat(spot.distanceTo(leader)).isEqualTo(ColonyChain.SPACING, within(1e-9));
        assertThat(spot.x).isPositive();
        assertThat(spot.z).isPositive();
        assertThat(ColonyChain.follow(leader, leader, ColonyChain.SPACING).distanceTo(leader)).isEqualTo(ColonyChain.SPACING, within(1e-9));
    }

    @Test
    void noise_drawsItOverLight_whileRemembered()
    {
        var noise = new Vec3(1, 0, 0);
        var light = new Vec3(0, 0, 1);
        assertThat(ColonyChain.lure(noise, 10, light, 10)).isEqualTo(noise);
        assertThat(ColonyChain.lure(noise, ColonyChain.NOISE_MEMORY, light, 10)).isEqualTo(light);
        assertThat(ColonyChain.lure(null, 0, light, ColonyChain.LIGHT_MEMORY)).isNull();
        assertThat(ColonyChain.lure(null, 0, null, 0)).isNull();
    }

    @Test
    void drift_acrossTheFloorOnly_andStillOverItsLure()
    {
        var drift = ColonyChain.drift(new Vec3(0, 10, 0), new Vec3(8, 1, 0));
        assertThat(drift.y).isZero();
        assertThat(drift.length()).isEqualTo(ColonyChain.DRIFT_SPEED, within(1e-9));
        assertThat(drift.x).isPositive();
        assertThat(ColonyChain.drift(new Vec3(0, 10, 0), new Vec3(0.5, 1, 0.5))).isEqualTo(Vec3.ZERO);
    }

    @Test
    void itNeverOutrunsAWalkingPlayer()
    {
        // A player walks about 0.22 blocks a tick
        assertThat(ColonyChain.DRIFT_SPEED).isLessThan(0.1);
        assertThat(ColonyChain.PART_SPEED).isLessThan(0.1);
    }
}
