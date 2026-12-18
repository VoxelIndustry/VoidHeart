package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CinchTest
{
    @Test
    void anchor_isTheMiddleOfThemAll()
    {
        var anchor = Cinch.anchor(List.of(new Cinch.Member(new Vec3(0, 64, 0), 0.3, false), new Cinch.Member(new Vec3(6, 64, 0), 0.3, false),
                new Cinch.Member(new Vec3(0, 64, 6), 0.3, false)));

        assertThat(anchor.at().x).isCloseTo(2, within(1e-9));
        assertThat(anchor.at().z).isCloseTo(2, within(1e-9));
        assertThat(anchor.radius()).isZero();
    }

    @Test
    void anchor_isTheOneThatWontBeDragged()
    {
        var boss = new Vec3(10, 64, 10);
        var anchor = Cinch.anchor(List.of(new Cinch.Member(Vec3.ZERO, 0.3, false), new Cinch.Member(boss, 1.5, true)));

        assertThat(anchor.at()).isEqualTo(boss);
        assertThat(anchor.radius()).isEqualTo(1.5);
    }

    @Test
    void stop_closesRoundTheAnchorOnTheMobsOwnSide()
    {
        var anchor = new Cinch.Anchor(new Vec3(0, 64, 0), 1.5);
        var stop = Cinch.stop(anchor, new Vec3(8, 70, 0), 0.5);

        assertThat(stop.x).isCloseTo(1.5 + 0.5 * 0.8, within(1e-9));
        assertThat(stop.y).isEqualTo(70);
        assertThat(stop.z).isCloseTo(0, within(1e-9));
        // Already that near, it stays where it stands
        assertThat(Cinch.stop(anchor, new Vec3(1, 64, 0), 0.5)).isEqualTo(new Vec3(1, 64, 0));
    }

    @Test
    void step_sharesTheRestOverTheTicksLeft()
    {
        var feet = new Vec3(8, 64, 0);
        var stop = new Vec3(0, 64, 0);
        var walked = feet;
        for (int left = BlightBalance.CINCH_PULL_TICKS; left > 0; left--)
            walked = walked.add(Cinch.step(walked, stop, left));

        assertThat(Cinch.step(feet, stop, 4).x).isCloseTo(-2, within(1e-9));
        assertThat(walked.x).isCloseTo(0, within(1e-9));
        assertThat(Cinch.step(feet, new Vec3(0, 80, 0), 1).y).isZero();
    }

    @Test
    void meet_whenTwoBoxesComeNear()
    {
        var a = new AABB(0, 0, 0, 0.6, 2, 0.6);

        assertThat(Cinch.meet(a, a.move(0.8, 0, 0))).isTrue();
        assertThat(Cinch.meet(a, a.move(1.2, 0, 0))).isFalse();
    }
}
