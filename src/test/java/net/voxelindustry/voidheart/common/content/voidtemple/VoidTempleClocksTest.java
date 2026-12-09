package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class VoidTempleClocksTest
{
    @Test
    void aPatch_sharesOneClock_andTheNextCellKeepsItsOwn()
    {
        var a = new BlockPos(1024 + 4, 60, 2048 + 8);
        assertThat(VeinBreath.seed(a.offset(3, 0, 3))).isEqualTo(VeinBreath.seed(a));
        assertThat(MasonryPhase.seed(a.offset(2, 0, 1))).isEqualTo(MasonryPhase.seed(a));
        assertThat(VeinBreath.seed(a.offset(4, 0, 0))).isNotEqualTo(VeinBreath.seed(a));
        assertThat(MasonryPhase.seed(a.above())).isNotEqualTo(MasonryPhase.seed(a));
    }

    @Test
    void aVein_restsThenDrawsBreathThenExhales_oncePerCycle()
    {
        long seed = VeinBreath.seed(new BlockPos(17, 40, -230));
        int period = VeinBreath.period(seed);
        int inhale = 0, exhale = 0, inhaleStarts = 0, exhaleStarts = 0;
        for (long time = 5000; time < 5000 + period; time++)
        {
            switch (VeinBreath.phase(seed, time))
            {
                case INHALE -> inhale++;
                case EXHALE -> exhale++;
                default -> { }
            }
            if (VeinBreath.starts(seed, time, VeinBreath.Phase.INHALE))
                inhaleStarts++;
            if (VeinBreath.starts(seed, time, VeinBreath.Phase.EXHALE))
            {
                exhaleStarts++;
                assertThat(VeinBreath.phase(seed, time - 1)).isEqualTo(VeinBreath.Phase.INHALE);
            }
        }
        assertThat(inhale).isEqualTo(VeinBreath.INHALE_TICKS);
        assertThat(exhale).isEqualTo(VeinBreath.EXHALE_TICKS);
        assertThat(inhaleStarts).isOne();
        assertThat(exhaleStarts).isOne();
    }

    @Test
    void theBreath_liftsFastLowDown_settlesAtTheTop_andNeverPullsDown()
    {
        var low = VeinBreath.lifted(new Vec3(0.3, -0.5, 0), 0);
        assertThat(low.y).isCloseTo(VeinBreath.RISE, within(1.0E-9));
        assertThat(low.x).isLessThan(0.3);

        var near = VeinBreath.lifted(Vec3.ZERO, VeinBreath.LIFT_HEIGHT - 0.5);
        assertThat(near.y).isPositive().isLessThan(VeinBreath.RISE);

        var top = VeinBreath.lifted(new Vec3(0, -0.08, 0), VeinBreath.LIFT_HEIGHT);
        assertThat(top.y).isZero();

        var jumping = VeinBreath.lifted(new Vec3(0, 0.9, 0), 1);
        assertThat(jumping.y).isCloseTo(VeinBreath.RISE, within(1.0E-9));

        // Rising from the floor, it climbs to the top and hangs there
        double height = 0, speed = 0;
        for (int tick = 0; tick < VeinBreath.EXHALE_TICKS; tick++)
        {
            speed = VeinBreath.lifted(new Vec3(0, speed, 0), height).y;
            height += speed;
            speed -= 0.08;
        }
        assertThat(height).isBetween(VeinBreath.LIFT_HEIGHT - 1, VeinBreath.LIFT_HEIGHT + 0.5);
    }

    @Test
    void masonry_fadesThenGoes_thenComesBack()
    {
        long seed = MasonryPhase.seed(new BlockPos(3, 70, 8));
        int period = MasonryPhase.period(seed);
        int fading = 0, gone = 0;
        for (long time = 0; time < period; time++)
        {
            switch (MasonryPhase.phase(seed, time))
            {
                case FADING -> fading++;
                case GONE -> gone++;
                default -> { }
            }
        }
        assertThat(fading).isEqualTo(MasonryPhase.FADING_TICKS);
        assertThat(gone).isEqualTo(MasonryPhase.GONE_TICKS);

        long time = 1000;
        while (MasonryPhase.ticksUntilGone(seed, time) != 0)
            time++;
        assertThat(MasonryPhase.phase(seed, time)).isEqualTo(MasonryPhase.Phase.GONE);
        assertThat(MasonryPhase.phase(seed, time - 1)).isEqualTo(MasonryPhase.Phase.FADING);
        assertThat(MasonryPhase.phase(seed, time + MasonryPhase.GONE_TICKS)).isEqualTo(MasonryPhase.Phase.SOLID);
    }

    @Test
    void anEye_seesInFront_withinRange_andNotBehind()
    {
        var eye = new Vec3(0.5, 2.5, 0.5);
        assertThat(MonolithGaze.inView(eye, Direction.SOUTH, new Vec3(0.5, 2, 10))).isTrue();
        assertThat(MonolithGaze.inView(eye, Direction.SOUTH, new Vec3(8, 2, 6))).isTrue();
        assertThat(MonolithGaze.inView(eye, Direction.SOUTH, new Vec3(0.5, 2, -6))).isFalse();
        assertThat(MonolithGaze.inView(eye, Direction.SOUTH, new Vec3(12, 2, 0.6))).isFalse();
        assertThat(MonolithGaze.inView(eye, Direction.SOUTH, new Vec3(0.5, 2, MonolithGaze.RANGE + 2))).isFalse();
    }

    @Test
    void aWatch_noticesAtOnce_marksAfterASecond_andLetsGoAfterThreeOutOfSight()
    {
        var watch = new MonolithGaze.Watch();
        assertThat(watch.update(false, 4)).isEqualTo(MonolithGaze.Event.NONE);
        assertThat(watch.update(true, 4)).isEqualTo(MonolithGaze.Event.NOTICED);
        int ticks = 4;
        var event = MonolithGaze.Event.NONE;
        while (event != MonolithGaze.Event.MARKED)
        {
            event = watch.update(true, 4);
            ticks += 4;
        }
        assertThat(ticks).isEqualTo(MonolithGaze.MARK_TICKS);
        assertThat(watch.marked()).isTrue();

        // A glance away doesn't free them
        assertThat(watch.update(false, 20)).isEqualTo(MonolithGaze.Event.NONE);
        assertThat(watch.update(true, 4)).isEqualTo(MonolithGaze.Event.NONE);
        assertThat(watch.marked()).isTrue();

        int unseen = 0;
        event = MonolithGaze.Event.NONE;
        while (event != MonolithGaze.Event.LET_GO)
        {
            event = watch.update(false, 4);
            unseen += 4;
        }
        assertThat(unseen).isEqualTo(MonolithGaze.FADE_TICKS);
        assertThat(watch.marked()).isFalse();
        assertThat(watch.idle()).isTrue();
    }
}
