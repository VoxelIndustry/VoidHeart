package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WreckGroundTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 1536;

    private record Found(long seed, Volume hall, HallInterior interior)
    {
        @Override
        public String toString()
        {
            return hall.kind() + " at " + hall.centreX() + " " + hall.y0() + " " + hall.centreZ() + " of seed " + seed;
        }

        WreckSite site()
        {
            return interior.wrecks;
        }
    }

    private static List<Found> sites(HallInterior.Kind kind, int reach, int most)
    {
        var found = new ArrayList<Found>();
        for (long seed : SEEDS)
        {
            int drawn = 0, filled = 0;
            for (var v : PalatineVolumes.scatter(seed, -reach, -reach, reach, reach).volumes())
            {
                if (HallInterior.kindOf(seed, v) != kind)
                    continue;
                drawn++;
                var interior = HallInterior.of(seed, v, null);
                if (interior == null)
                    continue;
                filled++;
                if (PalatineReach.fate(seed, v) == Fate.KEPT && found.stream().filter(site -> site.seed() == seed).count() < most)
                    found.add(new Found(seed, v, interior));
            }
            System.out.printf("Seed %d: %d of %d %s sites found room%n", seed, filled, drawn, kind);
        }
        return found;
    }

    /** A stand holds the titan, two pylons or more, a tank, Messes and Dragoons; a skirmish a pylon and what fell round it. All lies in the fields. */
    @Test
    void holdTheirMachines()
    {
        var stands = sites(HallInterior.Kind.STAND, REACH, 8);
        var skirmishes = sites(HallInterior.Kind.SKIRMISH, REACH / 2, 8);
        assertThat(stands).isNotEmpty();
        assertThat(skirmishes).isNotEmpty();
        for (var found : stands)
        {
            assertThat(found.site().titan()).as("%s", found).isNotNull();
            assertThat(found.site().pylons()).as("%s", found).hasSizeBetween(2, 3);
            var chamber = found.site().titan().chamber();
            assertThat(found.site().holds(chamber.x(), chamber.y(), chamber.z())).as("the chamber held in %s", found).isTrue();
            assertThat(found.site().wrecks().stream().filter(wreck -> wreck.kind().dragoon()).count()).as("Dragoons in %s", found).isPositive();
        }
        assertThat(stands.stream().filter(found -> found.site().wrecks().stream().anyMatch(wreck -> wreck.kind() == Wreck.Kind.RAM)).count()).as("tanks in stands").isPositive();
        for (var found : skirmishes)
        {
            assertThat(found.site().titan()).as("%s", found).isNull();
            assertThat(found.site().pylons()).as("%s", found).hasSize(1);
            assertThat(found.site().wrecks()).as("%s", found).isNotEmpty();
        }
        stands.addAll(skirmishes);
        for (var found : stands)
        {
            for (var wreck : found.site().wrecks())
                assertThat(found.site().holds(wreck.x(), wreck.y(), wreck.z())).as("%s in %s", wreck, found).isTrue();
        }
    }

    /** Every pylon and machine stands on floor with its room clear, and one can stand by each. */
    @Test
    void standOnFloorClearOfTheHalls()
    {
        for (var kind : List.of(HallInterior.Kind.STAND, HallInterior.Kind.SKIRMISH))
        {
            for (var found : sites(kind, REACH, 3))
            {
                var region = new PalatineRegion(found.seed());
                for (var pylon : found.site().pylons())
                {
                    for (int[] leg : new int[][] { { 0, 0 }, { 4, 4 }, { -4, -4 }, { 4, -4 }, { -4, 4 } })
                    {
                        assertThat(region.get(pylon.x() + leg[0], pylon.y() - 1, pylon.z() + leg[1]).isGround()).as("under %s in %s", pylon, found).isTrue();
                        for (int up = 0; up <= WreckSite.Pylon.HIGH; up++)
                            assertThat(region.isAir(pylon.x() + leg[0], pylon.y() + up, pylon.z() + leg[1])).as("over %s in %s", pylon, found).isTrue();
                    }
                }
                for (var wreck : found.site().wrecks())
                {
                    assertThat(region.get(wreck.x(), wreck.y() - 1, wreck.z()).isGround()).as("under %s in %s", wreck, found).isTrue();
                    for (var cell : wreck.cells())
                        assertThat(region.isAir(cell.x(), cell.y(), cell.z())).as("%s of %s in %s", cell, wreck, found).isTrue();
                }
                for (var spot : found.interior().spots)
                    assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("%s in %s", spot, found).isTrue();
            }
        }
    }

    /** No light of the halls is left in a field, and nothing of the ruins is left once the site is mended, its floors, tiers and flights whole. */
    @Test
    void goDarkAndMend()
    {
        for (var kind : List.of(HallInterior.Kind.STAND, HallInterior.Kind.SKIRMISH))
        {
            for (var found : sites(kind, REACH, 2))
            {
                long id = found.site().id();
                var ruined = new PalatineRegion(found.seed());
                var mended = new PalatineRegion(found.seed(), (x, z, column) -> PalatinePlans.get(found.seed(), NodePos.containing(x, z)).paintChunk(x, z, column, site -> site == id));
                var hall = found.hall();
                int dead = 0, broken = 0;
                for (int x = hall.x0() - 4; x <= hall.x1() + 4; x++)
                {
                    for (int z = hall.z0() - 4; z <= hall.z1() + 4; z++)
                    {
                        for (int y = hall.y0() - 3; y <= Math.min(hall.y1(), hall.y0() + 100); y++)
                        {
                            var was = mended.get(x, y, z);
                            var is = ruined.get(x, y, z);
                            if (found.site().holds(x, y, z))
                                assertThat(is.dead()).as("%d %d %d in %s", x, y, z, found).isSameAs(is);
                            if (was != is && was.dead() == is)
                                dead++;
                            else if (was != is)
                                broken++;
                            if (was.isStair())
                                assertThat(is).as("the stair at %d %d %d in %s", x, y, z, found).isEqualTo(was);
                            assertThat(was.ordinal()).as("%s at %d %d %d in the mended %s", was, x, y, z, found).isLessThan(PalatineMaterial.CRACKED.ordinal());
                        }
                    }
                }
                System.out.printf("%s: %d gone dark, %d broken%n", found, dead, broken);
                assertThat(dead).as("lights out in %s", found).isPositive();
                assertThat(broken).as("damage in %s", found).isGreaterThan(200);
            }
        }
    }

    /** What the machines burnt and broke of a hall lies in the fields of their pylons to its last block. */
    @Test
    void breakNothingPastTheirFields()
    {
        for (var kind : List.of(HallInterior.Kind.STAND, HallInterior.Kind.SKIRMISH))
        {
            int checked = 0;
            for (var found : sites(kind, REACH, 8))
            {
                for (var wound : found.interior().wounds)
                {
                    for (var box : wound.boxes())
                    {
                        for (int x : new int[] { box.minX(), box.maxX() })
                        {
                            for (int y : new int[] { box.minY(), box.maxY() })
                            {
                                for (int z : new int[] { box.minZ(), box.maxZ() })
                                    assertThat(found.site().holds(x, y, z)).as("%d %d %d in the fields of %s", x, y, z, found).isTrue();
                            }
                        }
                        checked++;
                    }
                }
            }
            assertThat(checked).as("what broke in a %s", kind).isPositive();
        }
    }

    /** The titan's arm is climbed from the floor to the chamber, and every tier of its court one could reach before is reached still. */
    @Test
    void theTitanIsClimbedAndTheTiersStillReached()
    {
        for (var found : sites(HallInterior.Kind.STAND, REACH, 2))
        {
            var hall = found.hall();
            long id = found.site().id();
            var titan = found.site().titan();
            var foot = titan.foot();
            var walker = new PalatineWalker(new PalatineRegion(found.seed()), hall.x0(), hall.z0(), hall.x1(), hall.z1()).walkFrom(foot.x(), foot.y(), foot.z());
            var chamber = titan.chamber();
            assertThat(walker.reached(chamber.x(), chamber.y(), chamber.z())).as("the chamber of %s", found).isTrue();
            int[] stash = titan.stash();
            assertThat(walker.reached(stash[0], stash[1], stash[2])).as("the stash of %s", found).isTrue();
            var whole = new PalatineWalker(new PalatineRegion(found.seed(), (x, z, column) -> PalatinePlans.get(found.seed(), NodePos.containing(x, z))
                    .paintChunk(x, z, column, site -> site == id)), hall.x0(), hall.z0(), hall.x1(), hall.z1()).walkFrom(foot.x(), foot.y(), foot.z());
            for (var tier : HallInterior.Site.of(HallInterior.around(found.seed(), hall), hall, 1).tiers.values())
            {
                int before = 0, still = 0;
                for (int x = hall.x0(); x <= hall.x1(); x += 3)
                {
                    for (int z = hall.z0() + 3; z <= hall.z1(); z += hall.z1() - hall.z0() - 6)
                    {
                        before += whole.reached(x, tier.y0(), z) ? 1 : 0;
                        still += walker.reached(x, tier.y0(), z) ? 1 : 0;
                    }
                }
                System.out.printf("%s, tier at %d: %d reached before, %d still%n", found, tier.y0(), before, still);
                assertThat(still).as("the tier at %d in %s", tier.y0(), found).isGreaterThanOrEqualTo(before * 6 / 10);
            }
        }
    }

    /** The chunks a site is mended by hold everything it left and every block its fields reach, whichever cell they lie in. */
    @Test
    void mendEveryChunkTheyTouch()
    {
        for (var kind : List.of(HallInterior.Kind.STAND, HallInterior.Kind.SKIRMISH))
        {
            for (var found : sites(kind, REACH, 2))
            {
                var site = found.site();
                var chunks = new java.util.HashSet<Long>();
                var first = NodePos.containing(site.pylons().getFirst().x(), site.pylons().getFirst().z());
                for (int j = -1; j <= 1; j++)
                {
                    for (int i = -1; i <= 1; i++)
                        PalatinePlans.get(found.seed(), new NodePos(first.i() + i, first.j() + j)).chunksOf(site.id(), (x, z) -> chunks.add((long) x << 32 | z & 0xFFFFFFFFL));
                }
                var ruined = new byte[256 * Palatine.HEIGHT];
                var mended = new byte[256 * Palatine.HEIGHT];
                var hall = found.hall();
                int left = 0;
                for (int x = (hall.x0() >> 4) - 1; x <= (hall.x1() >> 4) + 1; x++)
                {
                    for (int z = (hall.z0() >> 4) - 1; z <= (hall.z1() >> 4) + 1; z++)
                    {
                        if (chunks.contains((long) x << 32 | z & 0xFFFFFFFFL))
                            continue;
                        left++;
                        PalatinePlans.paintChunk(found.seed(), x << 4, z << 4, ruined, id -> false);
                        PalatinePlans.paintChunk(found.seed(), x << 4, z << 4, mended, id -> id == site.id());
                        assertThat(ruined).as("chunk %d %d of %s, which no mending comes to", x, z, found).isEqualTo(mended);
                    }
                }
                for (var wreck : site.wrecks())
                    for (var cell : wreck.cells())
                        assertThat(chunks).as("the chunk of %s in %s", wreck, found).contains((long) (cell.x() >> 4) << 32 | cell.z() >> 4 & 0xFFFFFFFFL);
                System.out.printf("%s: mended by %d chunks, %d of its hall left alone%n", found, chunks.size(), left);
            }
        }
    }
}
