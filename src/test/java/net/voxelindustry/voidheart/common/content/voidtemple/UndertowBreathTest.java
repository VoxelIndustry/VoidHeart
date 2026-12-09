package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class UndertowBreathTest
{
    @Test
    void breath_restsThenDrawsInThenBreathesOut()
    {
        assertThat(UndertowBreath.phaseAt(0)).isEqualTo(UndertowBreath.Phase.REST);
        assertThat(UndertowBreath.phaseAt(UndertowBreath.inhaleAt() - 1)).isEqualTo(UndertowBreath.Phase.REST);
        assertThat(UndertowBreath.phaseAt(UndertowBreath.inhaleAt())).isEqualTo(UndertowBreath.Phase.IN);
        assertThat(UndertowBreath.phaseAt(UndertowBreath.exhaleAt())).isEqualTo(UndertowBreath.Phase.OUT);
        assertThat(UndertowBreath.phaseAt(UndertowBreath.PERIOD - 1)).isEqualTo(UndertowBreath.Phase.OUT);
        assertThat(UndertowBreath.phaseAt(UndertowBreath.PERIOD)).isEqualTo(UndertowBreath.Phase.REST);
        assertThat(UndertowBreath.phaseAt(-1)).isEqualTo(UndertowBreath.Phase.OUT);
    }

    @Test
    void coreOpens_onlyOnTheOutBreath_andItThrowsOnceABreath()
    {
        int open = 0, throwsAt = 0;
        for (int tick = 0; tick < UndertowBreath.PERIOD * 3; tick++)
        {
            if (UndertowBreath.open(tick))
                open++;
            if (UndertowBreath.throwsAt(tick))
            {
                throwsAt++;
                assertThat(UndertowBreath.open(tick)).isTrue();
                assertThat(UndertowBreath.open(tick - 1)).isFalse();
            }
        }
        assertThat(open).isEqualTo(UndertowBreath.OUT_TICKS * 3);
        assertThat(throwsAt).isEqualTo(3);
    }

    @Test
    void progress_runsFromZeroToOneThroughEachPhase()
    {
        assertThat(UndertowBreath.progress(UndertowBreath.inhaleAt())).isZero();
        assertThat(UndertowBreath.progress(UndertowBreath.inhaleAt() + UndertowBreath.IN_TICKS / 2)).isCloseTo(0.5F, within(0.01F));
        assertThat(UndertowBreath.progress(UndertowBreath.PERIOD - 1)).isLessThan(1).isGreaterThan(0.9F);
    }

    @Test
    void pull_isStrongerCloser_halvedSneaking_andNoneBeyondReach()
    {
        assertThat(UndertowBreath.pull(1, false)).isGreaterThan(UndertowBreath.pull(8, false));
        assertThat(UndertowBreath.pull(4, true)).isCloseTo(UndertowBreath.pull(4, false) / 2, within(1e-9));
        assertThat(UndertowBreath.pull(UndertowBreath.PULL_REACH, false)).isZero();
        assertThat(UndertowBreath.pull(UndertowBreath.PULL_REACH + 3, false)).isZero();
    }

    @Test
    void pulled_movesTowardTheCore_neverPastIt()
    {
        var motion = UndertowBreath.pulled(Vec3.ZERO, new Vec3(5, 0, 0), false);
        assertThat(motion.x).isNegative();
        assertThat(motion.y).isZero();
        // Right beside the core the pull is capped to half the gap, so nothing overshoots through it
        var close = UndertowBreath.pulled(Vec3.ZERO, new Vec3(0.05, 0, 0), false);
        assertThat(-close.x).isLessThanOrEqualTo(0.05 / 2 + 1e-9);
    }

    @Test
    void thrown_flingsAwayAcrossTheFloorAndUp_strongerCloser()
    {
        var near = UndertowBreath.thrown(Vec3.ZERO, new Vec3(0, 0.5, -1), false, new Vec3(1, 0, 0));
        var far = UndertowBreath.thrown(Vec3.ZERO, new Vec3(0, 0.5, -5), false, new Vec3(1, 0, 0));
        assertThat(near.z).isNegative();
        assertThat(near.x).isZero();
        assertThat(near.y).isCloseTo(UndertowBreath.THROW_LIFT, within(1e-9));
        assertThat(-near.z).isGreaterThan(-far.z);
        assertThat(UndertowBreath.thrown(Vec3.ZERO, new Vec3(0, 0, -7), false, Vec3.ZERO)).isEqualTo(Vec3.ZERO);
        var sneaking = UndertowBreath.thrown(Vec3.ZERO, new Vec3(0, 0.5, -1), true, new Vec3(1, 0, 0));
        assertThat(-sneaking.z).isCloseTo(-near.z / 2, within(1e-9));
        // Right over its core, it throws along the way it was facing
        var over = UndertowBreath.thrown(Vec3.ZERO, new Vec3(0, 1, 0), false, new Vec3(0, 0, 1));
        assertThat(over.z).isPositive();
    }

    @Test
    void curved_turnsAnArrowTowardTheCore_keepingItsSpeed()
    {
        var motion = new Vec3(2, 0, 0);
        var curved = UndertowBreath.curved(motion, new Vec3(0, 0, 3));
        assertThat(curved.length()).isCloseTo(2, within(1e-9));
        assertThat(curved.z).isPositive();
        assertThat(curved.x).isLessThan(2);
    }
}
