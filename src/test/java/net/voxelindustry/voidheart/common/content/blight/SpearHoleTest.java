package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SpearHoleTest
{
    @Test
    void openness_opensFromAPointHoldsThenCloses()
    {
        assertThat(SpearHole.openness(0)).isZero();
        assertThat(SpearHole.openness(BlightBalance.HOLE_OPEN_TICKS / 2F)).isStrictlyBetween(0.5F, 1F);
        assertThat(SpearHole.openness(BlightBalance.HOLE_OPEN_TICKS)).isEqualTo(1);
        assertThat(SpearHole.openness(BlightBalance.HOLE_TICKS / 2F)).isEqualTo(1);
        assertThat(SpearHole.openness(BlightBalance.HOLE_TICKS - BlightBalance.HOLE_CLOSE_TICKS / 2F)).isStrictlyBetween(0F, 0.5F);
        assertThat(SpearHole.openness(BlightBalance.HOLE_TICKS)).isZero();
        assertThat(SpearHole.isClosed(BlightBalance.HOLE_TICKS - 1)).isFalse();
        assertThat(SpearHole.isClosed(BlightBalance.HOLE_TICKS)).isTrue();
    }

    @Test
    void crushesAt_crushesEveryHalfSecondWhileOpen()
    {
        var crushes = IntStream.range(0, BlightBalance.HOLE_TICKS + 20).filter(SpearHole::crushesAt).boxed().toList();

        assertThat(crushes).first().isEqualTo(BlightBalance.HOLE_OPEN_TICKS);
        assertThat(crushes).hasSize((BlightBalance.HOLE_TICKS - BlightBalance.HOLE_OPEN_TICKS - 1) / BlightBalance.HOLE_CRUSH_EVERY + 1);
        for (int i = 1; i < crushes.size(); i++)
            assertThat(crushes.get(i) - crushes.get(i - 1)).isEqualTo(BlightBalance.HOLE_CRUSH_EVERY);
    }

    @Test
    void scale_pinchesAfterACrushThenOpensBack()
    {
        int crush = BlightBalance.HOLE_OPEN_TICKS + BlightBalance.HOLE_CRUSH_EVERY;

        assertThat(SpearHole.scale(crush)).isCloseTo(1 - BlightBalance.HOLE_PINCH, within(1.0E-4F));
        assertThat(SpearHole.scale(crush + BlightBalance.HOLE_PINCH_TICKS)).isEqualTo(1);
    }

    @Test
    void pulled_drawsInHarderCloserAndNotPastItsReach()
    {
        var still = Vec3.ZERO;
        var far = SpearHole.pulled(new Vec3(BlightBalance.HOLE_PULL_RANGE - 0.5, 0, 0), still);
        var near = SpearHole.pulled(new Vec3(2, 0, 0), still);

        assertThat(far.x).isPositive();
        assertThat(near.x).isGreaterThan(far.x);
        assertThat(far.y).isZero();
        assertThat(SpearHole.pulled(new Vec3(BlightBalance.HOLE_PULL_RANGE + 1, 0, 0), new Vec3(0, 0, 0.3))).isEqualTo(new Vec3(0, 0, 0.3));
    }

    @Test
    void pulled_takesAwayMostSidewaysSpeed()
    {
        var pulled = SpearHole.pulled(new Vec3(4, 0, 0), new Vec3(0, 0, 1));

        assertThat(pulled.z).isCloseTo(BlightBalance.HOLE_DRAG, within(1.0E-9));
        assertThat(pulled.x).isPositive();
    }

    @Test
    void pulled_holdsWhatIsInsideNearTheMiddle()
    {
        var held = SpearHole.pulled(new Vec3(0.5, 0, 0), new Vec3(-1, 0, 0));
        var still = SpearHole.pulled(new Vec3(0.5, 0, 0), Vec3.ZERO);

        assertThat(Math.abs(held.x)).isLessThan(1);
        assertThat(still.x).isPositive();
        assertThat(SpearHole.isInside(BlightBalance.HOLE_RADIUS)).isTrue();
        assertThat(SpearHole.isInside(BlightBalance.HOLE_RADIUS + 0.01)).isFalse();
    }

    @Test
    void warp_isWiderLongerAndReachesFurther()
    {
        assertThat(SpearHole.isClosed(SpearHole.WARP, BlightBalance.HOLE_TICKS)).isFalse();
        assertThat(SpearHole.isClosed(SpearHole.WARP, BlightBalance.WARP_HOLE_TICKS)).isTrue();
        assertThat(SpearHole.openness(SpearHole.WARP, BlightBalance.WARP_HOLE_TICKS / 2F)).isEqualTo(1);
        assertThat(SpearHole.isInside(SpearHole.WARP, BlightBalance.WARP_HOLE_RADIUS)).isTrue();
        assertThat(SpearHole.isInside(SpearHole.WARP, BlightBalance.WARP_HOLE_RADIUS + 0.01)).isFalse();

        var reach = new Vec3(BlightBalance.WARP_HOLE_PULL_RANGE - 0.5, 0, 0);
        assertThat(SpearHole.pulled(reach, Vec3.ZERO)).isEqualTo(Vec3.ZERO);
        assertThat(SpearHole.pulled(SpearHole.WARP, reach, Vec3.ZERO).x).isPositive();
    }

    @Test
    void crosses_catchesAMissileFlyingThroughBetweenTwoTicks()
    {
        var center = Vec3.ZERO;
        double r = SpearHole.WARP.radius();

        assertThat(SpearHole.crosses(SpearHole.WARP, center, new Vec3(-2.5, 0.2, 0), new Vec3(2.5, 0.2, 0), 0.25)).isTrue();
        assertThat(SpearHole.crosses(SpearHole.WARP, center, new Vec3(-2.5, r + 0.5, 0), new Vec3(2.5, r + 0.5, 0), 0.25)).isFalse();
        assertThat(SpearHole.crosses(SpearHole.WARP, center, new Vec3(r + 2, 0, 0), new Vec3(r + 5, 0, 0), 0.25)).isFalse();
        assertThat(SpearHole.crosses(SpearHole.WARP, center, new Vec3(r - 0.5, 0, 0), new Vec3(r - 0.5, 0, 0), 0)).isTrue();
    }

    @Test
    void collapsing_shrinksToAPointQuickerAsItGoes()
    {
        float third = BlightBalance.FALL_THROUGH_COLLAPSE_TICKS / 3F;

        assertThat(SpearHole.collapsing(0)).isEqualTo(1);
        assertThat(1 - SpearHole.collapsing(third)).isLessThan(SpearHole.collapsing(third) - SpearHole.collapsing(2 * third));
        assertThat(SpearHole.collapsing(BlightBalance.FALL_THROUGH_COLLAPSE_TICKS)).isZero();
        assertThat(SpearHole.collapsing(BlightBalance.FALL_THROUGH_COLLAPSE_TICKS + 5)).isZero();
    }

    @Test
    void crushesLeft_countsTheCrushesStillToCome()
    {
        var size = SpearHole.WARP;
        int all = (int) IntStream.range(0, size.ticks()).filter(age -> SpearHole.crushesAt(size, age)).count();

        assertThat(SpearHole.crushesLeft(size, -1)).isEqualTo(all);
        assertThat(SpearHole.crushesLeft(size, BlightBalance.HOLE_OPEN_TICKS)).isEqualTo(all - 1);
        assertThat(SpearHole.crushesLeft(size, BlightBalance.HOLE_OPEN_TICKS - 1)).isEqualTo(all);
        assertThat(SpearHole.crushesLeft(size, size.ticks() - 1)).isZero();
        assertThat(SpearHole.crushesLeft(SpearHole.VOID, BlightBalance.HOLE_TICKS / 2)).isLessThan(SpearHole.crushesLeft(size, BlightBalance.HOLE_TICKS / 2));
    }
}
