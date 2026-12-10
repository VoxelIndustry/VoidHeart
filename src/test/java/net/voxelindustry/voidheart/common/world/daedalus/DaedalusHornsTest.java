package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusHornsTest
{
    private static final long[] SEEDS = { 1234L, -987654321L };
    private static final int PER_THEME = 4;
    private static final int SEARCH_RADIUS = 30;

    private static List<DistrictPos> districtsOf(DaedalusTheme theme)
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found.size() < PER_THEME; z++)
        {
            for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found.size() < PER_THEME; x++)
            {
                var pos = new DistrictPos(x, z);
                if (DaedalusTheme.at(pos) == theme)
                    found.add(pos);
            }
        }
        return found;
    }

    // ---------------------------------------------------------------------------------------------
    // Where horns are set
    // ---------------------------------------------------------------------------------------------

    @Test
    void everyHorn_isSetInAWall_withItsMouthToTheOpenPassage_atHeadHeight()
    {
        int horns = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.WARREN))
            {
                var plan = DistrictPlans.get(seed, pos);
                var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
                canvas.reset(pos.originX(), pos.originZ());
                DistrictPainter.paint(plan, canvas);
                var found = plan.horns();
                assertThat(DaedalusHorns.of(plan)).isEqualTo(found);
                for (var horn : found)
                {
                    horns++;
                    var wall = canvas.get(horn.x(), horn.y(), horn.z());
                    assertThat(wall.isPassable()).as("the wall %s stands in at %s", wall, horn).isFalse();
                    assertThat(wall).as("what %s takes the place of", horn).isNotIn(DaedalusMaterial.CACHE, DaedalusMaterial.HATCH, DaedalusMaterial.LAMP);
                    int frontX = horn.x() + Compass.dx(horn.facing());
                    int frontZ = horn.z() + Compass.dz(horn.facing());
                    // The passage before its mouth: open at its height and at the feet of whoever passes, over a floor
                    assertThat(canvas.get(frontX, horn.y(), frontZ)).as("before the mouth of %s", horn).isEqualTo(DaedalusMaterial.AIR);
                    int floor = horn.y() - DaedalusHorns.HEIGHT;
                    assertThat(canvas.get(frontX, floor, frontZ).isPassable()).as("the floor before %s", horn).isFalse();
                    assertThat((floor - 1) % DistrictPos.CELL).isZero();
                }
            }
        }
        assertThat(horns).isGreaterThan(200);
    }

    @Test
    void hornsLie_closeEnoughToCarryANoiseOn()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.WARREN))
            {
                var horns = DistrictPlans.get(seed, pos).horns();
                int alone = 0;
                for (var horn : horns)
                {
                    boolean near = false;
                    for (var other : horns)
                        near |= other != horn && Math.sqrt(sq(horn.x() - other.x()) + sq(horn.y() - other.y()) + sq(horn.z() - other.z())) <= HornNetwork.REACH;
                    alone += near ? 0 : 1;
                }
                assertThat(horns).hasSizeGreaterThan(30);
                assertThat(alone).as("horns with no other within reach in %s", pos).isLessThanOrEqualTo(horns.size() / 20);
            }
        }
    }

    private static int sq(int value)
    {
        return value * value;
    }

    @Test
    void onlyWarrensHaveHorns()
    {
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                if (theme == DaedalusTheme.WARREN)
                    continue;
                for (var pos : districtsOf(theme))
                    assertThat(DistrictPlans.get(seed, pos).horns()).isEmpty();
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // How a noise runs through them
    // ---------------------------------------------------------------------------------------------

    @Test
    void theNearestHornWithinHearing_takesUpANoise()
    {
        var near = new BlockPos(10, 20, 10);
        var far = new BlockPos(14, 20, 10);
        var horns = List.of(far, near);
        assertThat(HornNetwork.hearer(horns, new Vec3(11.5, 20.5, 10.5))).isEqualTo(near);
        assertThat(HornNetwork.hearer(horns, new Vec3(14.5, 21, 12))).isEqualTo(far);
        assertThat(HornNetwork.hearer(horns, new Vec3(10.5, 20.5, 10.5 + HornNetwork.HEARING + 1))).isNull();
    }

    @Test
    void aNoiseCarries_toEveryHornWithinReach_laterTheFurther()
    {
        var hearer = new BlockPos(0, 20, 0);
        var near = new BlockPos(8, 20, 0);
        var far = new BlockPos(0, 20, 30);
        var beyond = new BlockPos(40, 20, 0);
        var carried = HornNetwork.carried(hearer, List.of(hearer, near, far, beyond));
        assertThat(carried).containsOnlyKeys(hearer, near, far);
        assertThat(carried.get(hearer)).isZero();
        assertThat(carried.get(near)).isPositive().isLessThan(carried.get(far));
        assertThat(carried.get(far)).isLessThanOrEqualTo(10);
    }
}
