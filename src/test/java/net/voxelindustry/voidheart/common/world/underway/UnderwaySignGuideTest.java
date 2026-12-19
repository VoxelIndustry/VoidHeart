package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayWayfinding.Lead;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UnderwaySignGuideTest
{
    private static final long[] SEEDS = { 1L, 1234L, -77L };

    @Test
    void everyStationOfAHubsSectorLeadsTowardItAndTheRestPastAGate()
    {
        for (long seed : SEEDS)
        {
            for (int regionX = -1; regionX <= 1; regionX++)
            {
                var hub = AtelierSite.ofRegion(seed, regionX, 0).hub();
                var stations = UnderwayWayfinding.stations(seed, hub);
                assertThat(UnderwayWayfinding.hubOf(seed, stations)).isEqualTo(hub);
                for (var entry : stations.entrySet())
                {
                    var way = UnderwayWayfinding.wayOut(seed, entry.getKey());
                    if (entry.getKey().equals(hub))
                    {
                        assertThat(way.lead()).isEqualTo(Lead.ATELIER);
                        continue;
                    }
                    assertThat(way.lead()).isEqualTo(Lead.CROSSING);
                    // Following the ways from any station arrives at the hub
                    var at = entry.getKey();
                    for (int steps = 0; !at.equals(hub); steps++)
                    {
                        assertThat(steps).isLessThan(stations.size());
                        at = UnderwayWayfinding.step(at, stations.get(at));
                    }
                }
                for (var post : UnderwayWayfinding.posts(seed, stations))
                    assertThat(UnderwayWayfinding.wayOut(seed, post)).isEqualTo(new UnderwayWayfinding.Way(UnderwayNetwork.galleryDirection(seed, post), Lead.CROSSING));
            }
        }
    }

    @Test
    void aSectorWithNoHubPointsAlongItsLineToTheNearerCrossing()
    {
        int aheadNearer = 0, behindNearer = 0;
        for (long seed : SEEDS)
        {
            for (int x = -12; x <= 12; x++)
            {
                for (int z = -12; z <= 12; z++)
                {
                    var pos = new DistrictPos(x, z);
                    if (UnderwayNetwork.nodeAt(seed, pos) != UnderwayNode.STATION || UnderwayWayfinding.hubOf(seed, UnderwayWayfinding.stations(seed, pos)) != null)
                        continue;
                    var way = UnderwayWayfinding.wayOut(seed, pos);
                    assertThat(way.lead()).isEqualTo(Lead.SHUT);
                    boolean alongX = UnderwayNetwork.isLineRow(seed, z);
                    int ahead = alongX ? Compass.EAST : Compass.SOUTH;
                    int behind = Compass.opposite(ahead);
                    int toAhead = crossingFrom(seed, pos, ahead);
                    int toBehind = crossingFrom(seed, pos, behind);
                    assertThat(Math.min(toAhead, toBehind)).as("a crossing along the line from %s", pos).isLessThan(Integer.MAX_VALUE);
                    if (toAhead == toBehind)
                    {
                        assertThat(way.direction()).isIn(ahead, behind);
                        continue;
                    }
                    assertThat(way.direction()).as("the way from %s, crossings %d ahead and %d behind", pos, toAhead, toBehind)
                            .isEqualTo(toAhead < toBehind ? ahead : behind);
                    if (toAhead < toBehind)
                        aheadNearer++;
                    else
                        behindNearer++;
                }
            }
        }
        assertThat(aheadNearer).isPositive();
        assertThat(behindNearer).isPositive();
    }

    /** @return how many districts along the line the first crossing lies, or {@link Integer#MAX_VALUE} for none in reach */
    private static int crossingFrom(long seed, DistrictPos from, int direction)
    {
        for (int steps = 1; steps <= 40; steps++)
        {
            if (UnderwayNetwork.nodeAt(seed, new DistrictPos(from.x() + Compass.dx(direction) * steps, from.z() + Compass.dz(direction) * steps)) == UnderwayNode.HUB)
                return steps;
        }
        return Integer.MAX_VALUE;
    }

    @Test
    void signsInTheTrunkPointAlongTheLineTheWayOut()
    {
        int checked = 0;
        for (long seed : SEEDS)
        {
            var hub = AtelierSite.ofRegion(seed, 0, 0).hub();
            for (var entry : UnderwayWayfinding.stations(seed, hub).entrySet())
            {
                var pos = entry.getKey();
                int way = entry.getValue();
                if (pos.equals(hub) || UnderwayNetwork.nodeAt(seed, pos) != UnderwayNode.STATION)
                    continue;
                var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                canvas.reset(pos.originX(), pos.originZ());
                UnderwayPlans.paint(seed, canvas);
                var signs = UnderwaySignGuide.plan(seed, pos, canvas);
                for (var spot : signsIn(canvas))
                {
                    int x = spot[0], y = spot[1], z = spot[2];
                    // In its own chasm along its line, out of the station's halls: the trunk alone runs there
                    boolean alongX = UnderwayNetwork.isLineRow(seed, pos.z());
                    boolean inChasm = alongX ? x >= pos.originX() + DistrictPos.SIZE && z < pos.originZ() + DistrictPos.SIZE
                            : z >= pos.originZ() + DistrictPos.SIZE && x < pos.originX() + DistrictPos.SIZE;
                    var sign = signs.get(UnderwaySignGuide.pack(x, y, z));
                    // Past a gate the sign can't be walked to from the way out, and stays blank
                    if (!inChasm || sign.point() == UnderwaySignGuide.POINT_NONE)
                        continue;
                    assertThat(sign.lead()).isEqualTo(Lead.CROSSING);
                    int facing = canvas.propFacing(x, y, z);
                    int right = Math.floorMod(facing - 1, Compass.COUNT);
                    int pointsTo = sign.point() == UnderwaySignGuide.POINT_RIGHT ? right : Compass.opposite(right);
                    assertThat(pointsTo).as("sign at %d %d %d facing %d", x, y, z, facing).isEqualTo(way);
                    checked++;
                }
            }
        }
        assertThat(checked).isPositive();
    }

    @Test
    void mostSignsOfAFortPointAWay()
    {
        for (long seed : SEEDS)
        {
            var hub = AtelierSite.ofRegion(seed, 0, 0).hub();
            for (var pos : List.of(hub, UnderwayWayfinding.posts(seed, UnderwayWayfinding.stations(seed, hub)).getFirst()))
            {
                var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                canvas.reset(pos.originX(), pos.originZ());
                UnderwayPlans.paint(seed, canvas);
                var signs = UnderwaySignGuide.plan(seed, pos, canvas);
                var spots = signsIn(canvas);
                long pointed = spots.stream().filter(spot -> signs.get(UnderwaySignGuide.pack(spot[0], spot[1], spot[2])).point() != UnderwaySignGuide.POINT_NONE).count();
                assertThat(spots).isNotEmpty();
                assertThat(pointed).as("pointed signs under %s", pos).isGreaterThanOrEqualTo(Math.round(spots.size() * 0.8));
            }
        }
    }

    @Test
    void aHubHangsAnAstrolabeSignEachSideOfItsGallerysMouth()
    {
        for (long seed : SEEDS)
        {
            var site = AtelierSite.ofRegion(seed, 0, 0);
            var hub = site.hub();
            var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
            canvas.reset(hub.originX(), hub.originZ());
            UnderwayPlans.paint(seed, canvas);
            int found = 0;
            for (int y = UnderwayLevels.MIN_Y; y <= UnderwayLevels.TOP_Y; y++)
                for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
                    for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                        if (canvas.propAt(x, y, z) == UnderwayProp.ATELIER_SIGN)
                        {
                            int facing = canvas.propFacing(x, y, z);
                            // Hung on a wall, read from the platform before it
                            assertThat(canvas.get(x - Compass.dx(facing), y, z - Compass.dz(facing)).isOpen()).isFalse();
                            assertThat(canvas.get(x + Compass.dx(facing), y, z + Compass.dz(facing))).isEqualTo(UnderwayMaterial.AIR);
                            found++;
                        }
            assertThat(found).isEqualTo(2);
        }
    }

    private static List<int[]> signsIn(UnderwayCanvas canvas)
    {
        var spots = new ArrayList<int[]>();
        for (int y = UnderwayLevels.MIN_Y; y <= UnderwayLevels.TOP_Y; y++)
            for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
                for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                    if (canvas.propAt(x, y, z) == UnderwayProp.ARROW_SIGN)
                        spots.add(new int[] { x, y, z });
        return spots;
    }
}
