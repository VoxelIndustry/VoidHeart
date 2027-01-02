package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WarLandTest
{
    private static final int                     MOST_QUADS = 130_000;
    private static final Optional<WarSight.Sent> SENT       = Optional.of(new WarSight.Sent(0, Role.VANGUARD));

    private static List<WarLand> lands()
    {
        var specs = new ArrayList<WorldSpec>();
        for (var land : Land.values())
            for (var people : People.values())
                specs.add(WorldSpec.of(land.ordinal() * 11L + people.ordinal(), WorldSize.values()[(land.ordinal() + people.ordinal()) % 3], land, people));
        return specs.parallelStream().map(spec -> new WarLand(WorldPlan.of(spec))).toList();
    }

    @Test
    void everyRoadRunsFromMiddleToMiddleClearOfWhatStands()
    {
        for (var land : lands())
        {
            for (var from : land.plan.territories())
            {
                for (int near : from.neighbours())
                {
                    var to = land.plan.territory(near);
                    var road = land.roads.between(from.index(), near);
                    assertThat(road.at(0)).containsExactly(from.x() + 0.5F, from.z() + 0.5F);
                    assertThat(road.at(road.length())).containsExactly(to.x() + 0.5F, to.z() + 0.5F);
                    for (float walked = 0; walked < road.length(); walked += 0.4F)
                    {
                        var spot = road.at(walked);
                        assertThat(land.open((int) spot[0], (int) spot[1])).as("%s at %s", land.plan.spec(), Arrays.toString(spot)).isTrue();
                    }
                }
            }
        }
    }

    @Test
    void everyTerritorySteepsAWholeShareAtATime()
    {
        for (var land : lands())
        {
            for (var territory : land.plan.territories())
            {
                var thirsts = IntStream.range(0, land.span * land.span).filter(cell -> land.plan.owner(cell % land.span, cell / land.span) == territory.index())
                        .mapToDouble(cell -> land.thirst[cell]).sorted().toArray();
                assertThat(thirsts[thirsts.length / 2]).isCloseTo(0.5, within(0.05));
                assertThat(thirsts[0]).isPositive();
                assertThat(thirsts[thirsts.length - 1]).isLessThan(1);
            }
        }
    }

    @Test
    void itsMeshStaysLightAndInsideItsBox()
    {
        for (var land : lands())
        {
            var mesh = land.voxels.mesh();
            assertThat(mesh.length / Voxels.INTS_PER_QUAD).as(land.plan.spec().toString()).isBetween(8000, MOST_QUADS);
            for (int at = 0; at < mesh.length; at += 2)
            {
                assertThat(mesh[at] & 0xFF).isLessThanOrEqualTo(land.span);
                assertThat(mesh[at] >> 8 & 0xFF).isLessThanOrEqualTo(WarLand.TALL);
                assertThat(mesh[at] >> 16 & 0xFF).isLessThanOrEqualTo(land.span);
            }
        }
    }

    @Test
    void noMistLiesOnATown()
    {
        for (var land : lands())
        {
            var mesh = WarMist.mesh(land);
            assertThat(mesh.length).isPositive();
            for (int at = 0; at < mesh.length; at += Voxels.INTS_PER_QUAD)
            {
                double x = 0;
                double z = 0;
                for (int vertex = 0; vertex < 4; vertex++)
                {
                    x += (mesh[at + vertex * 2] & 0xFF) / 4D;
                    z += (mesh[at + vertex * 2] >> 16 & 0xFF) / 4D;
                }
                var territory = land.plan.territory(mesh[at + 1] & 0xFF);
                assertThat(Math.hypot(x - 0.5 - territory.x(), z - 0.5 - territory.z())).isGreaterThan(WarLand.roomOf(territory.site()) - 1);
            }
        }
    }

    @Test
    void everybodyStandsOnGroundOfTheirOwn()
    {
        for (var land : lands())
        {
            var sight = crowded(land.plan);
            var spots = Musters.of(land, sight);
            var used = new HashSet<Integer>();
            int bodies = 0;
            int shown = 0;
            for (var host : sight.hosts())
            {
                var kinds = host.bodies().stream().flatMap(kind -> Stream.generate(kind::width).limit(kind.count())).toList();
                var own = spots.get(host.id());
                assertThat(own).hasSize(kinds.size());
                for (int body = 0; body < own.size(); body++)
                {
                    bodies++;
                    var spot = own.get(body);
                    if (spot == null)
                        continue;
                    shown++;
                    int size = Musters.size(kinds.get(body));
                    for (int x = Math.round(spot.x() - size / 2F); x < spot.x() + size / 2F; x++)
                        for (int z = Math.round(spot.z() - size / 2F); z < spot.z() + size / 2F; z++)
                        {
                            assertThat(land.open(x, z)).isTrue();
                            assertThat(used.add(land.cell(x, z))).isTrue();
                        }
                }
            }
            assertThat((double) shown / bodies).as(land.plan.spec().toString()).isGreaterThan(0.97);
        }
    }

    /** A fight in every third territory, and about twelve bodies in each. */
    private static WarSight crowded(WorldPlan plan)
    {
        var fields = new ArrayList<WarSight.Field>();
        var hosts = new ArrayList<WarSight.Host>();
        for (var territory : plan.territories())
        {
            int index = territory.index();
            fields.add(new WarSight.Field(0.5F, index % 2 == 0, true, true, index % 3 == 0, false, false, Optional.empty()));
            int from = territory.neighbours().getFirst();
            hosts.add(new WarSight.Host(index * 2, index % 2 == 0 ? SENT : Optional.empty(), false, false, index, from, WarSight.NOWHERE, 0, 0,
                    List.of(new WarSight.Bodies("levy", 1, 6), new WarSight.Bodies("knight", 2, 3), new WarSight.Bodies("brute", 3, 1))));
            if (index % 3 == 0)
                hosts.add(new WarSight.Host(index * 2 + 1, index % 2 != 0 ? SENT : Optional.empty(), false, false, index, from, WarSight.NOWHERE, 0, 0,
                        List.of(new WarSight.Bodies("large_metal", 3, 4))));
        }
        return new WarSight(plan.spec(), 0, Alarm.ROUSED, War.Outcome.FOUGHT, Storm.NONE, fields, hosts, List.of(), Optional.empty());
    }

    @Test
    void aLandLiesOnTheLargestWholeRectangleOfItsTable()
    {
        var blocks = new ArrayList<BlockPos>();
        for (int x = 0; x < 4; x++)
            for (int z = 0; z < 4; z++)
                if (x < 3 && z < 3 || x == 3 && z == 0)
                    blocks.add(new BlockPos(10 + x, 64, -5 + z));
        var place = LandPlace.of(OculusFootprint.of(blocks), 10, 20, 110, 90);
        assertThat(place.cell()).isCloseTo((3 - 2 * LandPlace.MARGIN) / 100, within(1E-5F));
        assertThat(place.x() + 60 * place.cell()).isCloseTo(1.5F, within(1E-4F));
        assertThat(place.z() + 55 * place.cell()).isCloseTo(1.5F, within(1E-4F));
    }
}
