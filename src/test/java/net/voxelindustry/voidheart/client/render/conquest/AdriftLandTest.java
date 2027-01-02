package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class AdriftLandTest
{
    private static final int MOST_QUADS = 40_000;

    private static List<AdriftLand> lands()
    {
        return Arrays.stream(Land.values()).flatMap(land -> Arrays.stream(WorldSize.values()).map(size -> spec(land, size)))
                .parallel().map(AdriftLandTest::land).toList();
    }

    private static WorldSpec spec(Land land, WorldSize size)
    {
        var people = People.values()[(land.ordinal() + size.ordinal()) % People.values().length];
        return WorldSpec.of(land.ordinal() * 17L + size.ordinal(), size, land, people);
    }

    private static AdriftLand land(WorldSpec spec)
    {
        return new AdriftLand(new WarLand(WorldPlan.of(spec)));
    }

    @Test
    void itFillsItsGlobeAcrossWithItsLandLowInIt()
    {
        for (var land : lands())
        {
            assertThat(land.mesh.length / Voxels.INTS_PER_QUAD).isBetween(1000, MOST_QUADS);
            assertThat(land.farthest).isBetween(land.reach, land.reach * 1.1F);
            assertThat(land.middleY).isBetween((float) land.under, land.under + land.reach * 0.35F);
        }
    }

    @Test
    void itsRockHangsWholeUnderTheLandAndDeepestNearTheMiddle()
    {
        for (var land : lands())
        {
            double[] deep = new double[2];
            int[] columns = new int[2];
            for (int x = 0; x < land.span; x++)
            {
                for (int z = 0; z < land.span; z++)
                {
                    int atX = x;
                    int atZ = z;
                    var filled = IntStream.range(0, land.under + 1).filter(y -> land.at(atX, y, atZ) != null).toArray();
                    if (filled.length == 0)
                        continue;
                    assertThat(filled[filled.length - 1]).isEqualTo(land.under);
                    assertThat(filled).hasSize(land.under - filled[0] + 1);
                    int ring = Math.hypot(x - land.middleX, z - land.middleZ) < land.reach / 2 ? 0 : 1;
                    deep[ring] += filled.length;
                    columns[ring]++;
                }
            }
            assertThat(deep[0] / columns[0]).isGreaterThan(1.4 * deep[1] / columns[1]);
        }
    }

    @Test
    void theSameWorldAlwaysLooksTheSame()
    {
        var spec = WorldSpec.of(5, WorldSize.MIDDLING, Land.DROWNED, People.values()[0]);
        assertThat(land(spec).mesh).isEqualTo(land(spec).mesh);
    }

    @Test
    void everyLandHangsUnderCloudsOfItsOwn()
    {
        for (var land : lands())
            assertThat(IntStream.iterate(0, vertex -> vertex < land.mesh.length, vertex -> vertex + 2)
                    .filter(vertex -> land.mesh[vertex] >>> 27 == Voxels.Stuff.CLOUD.ordinal())).isNotEmpty();
        assertThat(Stream.of(Land.values()).map(AdriftSky::of)).doesNotHaveDuplicates();
    }
}
