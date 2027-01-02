package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AdriftPlacesTest
{
    private static final double OVERHANG = 0.1;

    private static OculusFootprint table(int wide, int deep)
    {
        var blocks = new ArrayList<BlockPos>();
        for (int x = 0; x < wide; x++)
            for (int z = 0; z < deep; z++)
                blocks.add(new BlockPos(x, 64, z));
        return OculusFootprint.of(blocks);
    }

    @Test
    void theLargestGlobesNeverTouchNorLeaveTheTable()
    {
        for (int wide = 1; wide <= 8; wide++)
        {
            for (int deep = 1; deep <= 8; deep++)
            {
                var table = table(wide, deep);
                double radius = AdriftPlaces.radius(WorldSize.GRAND) * AdriftPlaces.scale(table);
                for (double seconds = 0; seconds < 400; seconds += 1.7)
                {
                    double now = seconds;
                    var places = IntStream.range(0, Adrift.WORLDS).mapToObj(place -> AdriftPlaces.at(table, place, now)).toList();
                    for (var at : places)
                    {
                        assertThat(at.y - radius).isPositive();
                        assertThat(at.x).isBetween(radius - OVERHANG, wide - radius + OVERHANG);
                        assertThat(at.z).isBetween(radius - OVERHANG, deep - radius + OVERHANG);
                    }
                    apart(places, radius);
                }
            }
        }
    }

    private static void apart(List<Vec3> places, double radius)
    {
        for (int one = 0; one < places.size(); one++)
            for (int other = 0; other < one; other++)
                assertThat(places.get(one).distanceTo(places.get(other))).isGreaterThan(2 * radius);
    }

    @Test
    void theStrongerAWorldTheLargerAndBrighter()
    {
        for (int size = 1; size < WorldSize.values().length; size++)
        {
            var weaker = WorldSize.values()[size - 1];
            var stronger = WorldSize.values()[size];
            assertThat(AdriftPlaces.radius(stronger)).isGreaterThan(AdriftPlaces.radius(weaker));
            assertThat(AdriftPlaces.brightness(stronger)).isGreaterThan(AdriftPlaces.brightness(weaker));
        }
    }

    @Test
    void aLookMeetsAGlobeOnItsNearSideAndNeverBehind()
    {
        var eye = new Vec3(0, 0, 0);
        var ahead = new Vec3(0, 0, 1);
        assertThat(AdriftLook.meets(eye, ahead, new Vec3(0, 0, 3), 0.5)).isCloseTo(2.5, within(1.0E-6));
        assertThat(AdriftLook.meets(eye, ahead, new Vec3(0.6, 0, 3), 0.5)).isInfinite();
        assertThat(AdriftLook.meets(eye, ahead, new Vec3(0, 0, -3), 0.5)).isInfinite();
        assertThat(AdriftLook.meets(eye, ahead, new Vec3(0, 0, 0.2), 0.5)).isZero();
    }
}
