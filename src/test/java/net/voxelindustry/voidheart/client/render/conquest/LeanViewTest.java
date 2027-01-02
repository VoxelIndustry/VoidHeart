package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LeanViewTest
{
    private static final AABB   LAND    = new AABB(10.1, 64.6, -20, 12.9, 64.9, -17.4);
    private static final double COVERED = 0.36;
    private static final double HIGH    = 64.8;

    private static LeanView view(float yaw, double fov, double aspect, double covered)
    {
        return new LeanView(LAND, yaw, fov, aspect, covered, from -> true);
    }

    private static void settle(LeanView view)
    {
        for (int tick = 0; tick < 60; tick++)
            view.tick();
    }

    @ParameterizedTest
    @CsvSource({ "0, 70, 1.78, 0.36", "95, 30, 1.78, 0.3", "-170, 110, 1.33, 0.4", "271, 70, 2.4, 0.2", "44, 90, 1.0, 0" })
    void theWholeLandIsSeenBesideThePanelAndFillsWhatIsLeft(float yaw, double fov, double aspect, double covered)
    {
        var view = view(yaw, fov, aspect, covered);
        double widest = 0;
        for (int corner = 0; corner < 8; corner++)
        {
            var seen = view.seen(new Vec3((corner & 1) == 0 ? LAND.minX : LAND.maxX, (corner & 2) == 0 ? LAND.minY : LAND.maxY,
                    (corner & 4) == 0 ? LAND.minZ : LAND.maxZ), view.from(1));
            assertThat(seen.x).isBetween(-1.0, 1 - 2 * covered);
            assertThat(seen.y).isBetween(-1.0, 1.0);
            assertThat(seen.z).isPositive();
            widest = Math.max(widest, Math.max(Math.abs(seen.x + covered) / (1 - covered), Math.abs(seen.y)));
        }
        assertThat(widest).isGreaterThan(0.85);
        assertThat(view.yaw % 90).isZero();
    }

    @Test
    void whatIsUnderThePointerStaysThereAsItComesCloserAndIsDragged()
    {
        var view = view(0, 70, 1.78, COVERED);
        var held = view.ground(-0.4, 0.2, HIGH);
        for (int notch = 0; notch < 4; notch++)
        {
            view.closer(1, -0.4, 0.2, HIGH);
            assertThat(view.ground(-0.4, 0.2, HIGH).distanceTo(held)).as("after %s notches", notch + 1).isLessThan(1e-6);
        }
        settle(view);
        var seen = view.seen(held, view.from(1));
        assertThat(seen.x).isCloseTo(-0.4, within(1e-3));
        assertThat(seen.y).isCloseTo(0.2, within(1e-3));

        view.drag(held, -0.3, 0.1);
        assertThat(view.ground(-0.3, 0.1, HIGH).distanceTo(held)).isLessThan(1e-6);
    }

    @Test
    void draggedFarItKeepsOverTheLandAndGoingBackShowsItWholeAgain()
    {
        var view = view(0, 70, 1.78, COVERED);
        settle(view);
        var home = view.from(1);
        view.closer(6, 0, 0, LAND.minY);
        for (int pull = 0; pull < 20; pull++)
            view.drag(view.ground(0, 0, LAND.minY), 1, 1);
        settle(view);
        var middle = view.ground(-COVERED, 0, LAND.minY);
        assertThat(LAND.inflate(0.01).contains(middle.x, LAND.minY, middle.z)).isTrue();

        view.closer(-40, 0.5, -0.5, LAND.minY);
        settle(view);
        assertThat(view.whole()).isTrue();
        assertThat(view.from(1).distanceTo(home)).isLessThan(1e-3);
    }

    @Test
    void underALowCeilingItIsTakenFromBelowIt()
    {
        var view = new LeanView(LAND, 0, 70, 1.78, COVERED, from -> from.y < 66.4);
        assertThat(view.from(1).y).isLessThan(66.4).isGreaterThan(LAND.maxY);
    }
}
