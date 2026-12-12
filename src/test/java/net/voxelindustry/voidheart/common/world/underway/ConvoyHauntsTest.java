package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.BALLAST;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.PLATFORM_FLOOR;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.TRUNK_TOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ConvoyHauntsTest
{
    private static final long[] SEEDS = { 1L, 1234L, -77L };
    private static final int REGION = DistrictPos.PITCH * UnderwayNetwork.REGION;
    private static final int TRUNK_FEET = BALLAST + 1;
    private static final EnumSet<UnderwayMaterial> NEVER_HAUNTED = EnumSet.of(UnderwayMaterial.ROCK, UnderwayMaterial.GATE, UnderwayMaterial.RUBBLE, UnderwayMaterial.PLATFORM);

    /** Nothing a haunt holds is rock, a gate, a cave-in's rubble or a platform: it keeps to the vault between the halls. */
    @Test
    void trunkHauntsKeepToTheVault()
    {
        for (long seed : SEEDS)
        {
            var canvas = region(seed);
            int haunted = 0;
            for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
            {
                for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                {
                    for (int y = TRUNK_FEET; y < TRUNK_TOP - 1; y++)
                    {
                        var haunt = ConvoyHaunts.at(seed, x, y, z);
                        if (haunt == null || !haunt.id().startsWith("trunk"))
                            continue;
                        haunted++;
                        assertThat(canvas.get(x, y, z)).as("seed %d at %d %d %d in %s", seed, x, y, z, haunt.id()).isNotIn(NEVER_HAUNTED);
                    }
                }
            }
            assertThat(haunted).isPositive();
        }
    }

    /** Each end of a trunk haunt meets a hall, whose vault is opened to its full height, or a gate or a cave-in. */
    @Test
    void trunkHauntsEndAtAHallAGateOrACaveIn()
    {
        for (long seed : SEEDS)
        {
            var canvas = region(seed);
            int ends = 0;
            for (int district = 0; district < UnderwayNetwork.REGION; district++)
            {
                for (boolean alongX : new boolean[] { true, false })
                {
                    var pos = alongX ? lineRow(seed, district) : lineColumn(seed, district);
                    for (var haunt : ConvoyHaunts.trunkAfter(seed, pos, alongX))
                    {
                        double[] first = haunt.point(0.5), last = haunt.point(haunt.length() - 0.5);
                        int[] step = haunt.heading(0);
                        ends += checkEnd(canvas, haunt, (int) Math.floor(first[0]), (int) Math.floor(first[1]), -step[0], -step[1]);
                        ends += checkEnd(canvas, haunt, (int) Math.floor(last[0]), (int) Math.floor(last[1]), step[0], step[1]);
                    }
                }
            }
            assertThat(ends).isGreaterThan(10);
        }
    }

    /** Every block of floor in a hub's gallery to its atelier lies in the gallery's haunt, and nothing in the atrium or the atelier does. */
    @Test
    void theGalleryToTheAtelierIsOneHaunt()
    {
        for (long seed : SEEDS)
        {
            for (int rz = -2; rz <= 2; rz++)
            {
                for (int rx = -2; rx <= 2; rx++)
                {
                    var site = AtelierSite.ofRegion(seed, rx, rz);
                    var haunt = ConvoyHaunts.gallery(site);
                    int expected = 0;
                    for (var leg : AtelierGallery.legs(site))
                        expected += Math.abs(leg.x1() - leg.x0()) + Math.abs(leg.z1() - leg.z0());
                    assertThat(haunt.length()).isEqualTo(expected);
                    assertThat(haunt.length()).isBetween(150D, 260D);

                    int half = AtelierGallery.WIDTH / 2;
                    for (var leg : AtelierGallery.legs(site))
                    {
                        for (int z = Math.min(leg.z0(), leg.z1()) - half; z <= Math.max(leg.z0(), leg.z1()) + half; z++)
                        {
                            for (int x = Math.min(leg.x0(), leg.x1()) - half; x <= Math.max(leg.x0(), leg.x1()) + half; x++)
                            {
                                var found = ConvoyHaunts.at(seed, x, PLATFORM_FLOOR + 1, z);
                                if (inAtrium(site, x, z) || inPlan(site, x, z))
                                    assertThat(found).as("seed %d at %d %d", seed, x, z).isNull();
                                else
                                    assertThat(found).as("seed %d at %d %d", seed, x, z).isEqualTo(haunt);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void aPlaceAndItsDistanceDownTheHauntAgree()
    {
        for (long seed : SEEDS)
        {
            var site = AtelierSite.ofRegion(seed, 0, 0);
            var haunts = List.of(ConvoyHaunts.gallery(site), ConvoyHaunts.trunkAfter(seed, lineRow(seed, 0), true).getFirst());
            for (var haunt : haunts)
            {
                for (double along = 0.5; along < haunt.length(); along += 3)
                {
                    double[] point = haunt.point(along);
                    assertThat(haunt.along(point[0], point[1])).as("%s at %f", haunt.id(), along).isCloseTo(along, within(1e-6));
                    assertThat(haunt.holds(point[0], haunt.feetY(), point[1])).isTrue();
                }
            }
        }
    }

    /** Held to the haunt, a body half as wide as the margin keeps clear of its walls and its ends, round the gallery's bends too. */
    @Test
    void aBodyHeldToTheHauntStaysInsideIt()
    {
        for (long seed : SEEDS)
        {
            var site = AtelierSite.ofRegion(seed, 1, -1);
            var haunts = List.of(ConvoyHaunts.gallery(site), ConvoyHaunts.trunkAfter(seed, lineColumn(seed, 2), false).getFirst());
            for (var haunt : haunts)
            {
                double[] first = haunt.point(0);
                for (int dz = -40; dz <= 40; dz += 3)
                {
                    for (int dx = -40; dx <= 40; dx += 3)
                    {
                        double[] held = haunt.clamp(first[0] + dx * 3, first[1] + dz * 3, 2);
                        for (int corner = 0; corner < 4; corner++)
                        {
                            double cx = held[0] + ((corner & 1) == 0 ? -1.9 : 1.9), cz = held[1] + ((corner & 2) == 0 ? -1.9 : 1.9);
                            assertThat(haunt.holds(cx, haunt.feetY(), cz)).as("%s holding %f %f", haunt.id(), cx, cz).isTrue();
                        }
                        double[] again = haunt.clamp(held[0], held[1], 2);
                        assertThat(again[0]).isCloseTo(held[0], within(1e-6));
                        assertThat(again[1]).isCloseTo(held[1], within(1e-6));
                    }
                }
            }
        }
    }

    @Test
    void aFieldCoversTwiceItsRadiusOfTunnel()
    {
        var haunt = ConvoyHaunts.trunkAfter(1234L, lineRow(1234L, 0), true).getFirst();
        double[] middle = haunt.point(haunt.length() / 2);
        var covered = haunt.covered(List.of(new double[] { middle[0], haunt.feetY() + 1, middle[1], 16 }));
        int count = 0;
        for (boolean block : covered)
            count += block ? 1 : 0;
        assertThat(count).isBetween(Math.min(31, covered.length), 33);
    }

    private static int checkEnd(UnderwayCanvas canvas, ConvoyHaunt haunt, int x, int z, int stepX, int stepZ)
    {
        int beyondX = x + stepX, beyondZ = z + stepZ;
        if (!inside(canvas, x, z) || !inside(canvas, beyondX, beyondZ))
            return 0;
        assertThat(haunt.contains(beyondX, TRUNK_FEET, beyondZ)).isFalse();
        var beyond = canvas.get(beyondX, TRUNK_FEET + 1, beyondZ);
        if (beyond == UnderwayMaterial.GATE || beyond == UnderwayMaterial.RUBBLE || canvas.get(beyondX, TRUNK_FEET, beyondZ) == UnderwayMaterial.RUBBLE)
            return 1;
        // A hall opens the vault's chamfered corners, which the tunnel keeps
        int sideX = stepZ != 0 ? 1 : 0, sideZ = stepX != 0 ? 1 : 0;
        int cornerX = x - sideX * 6, cornerZ = z - sideZ * 6;
        assertThat(canvas.get(cornerX, TRUNK_TOP, cornerZ)).as("%s's end at %d %d", haunt.id(), x, z).isEqualTo(UnderwayMaterial.SHELL);
        assertThat(canvas.get(cornerX + stepX, TRUNK_TOP, cornerZ + stepZ)).as("past %s's end at %d %d", haunt.id(), x, z).isNotEqualTo(UnderwayMaterial.SHELL);
        return 1;
    }

    private static boolean inside(UnderwayCanvas canvas, int x, int z)
    {
        return x >= canvas.minX() && x <= canvas.maxX() && z >= canvas.minZ() && z <= canvas.maxZ();
    }

    private static UnderwayCanvas region(long seed)
    {
        var canvas = new UnderwayCanvas(REGION, REGION);
        canvas.reset(0, 0);
        UnderwayPlans.paint(seed, canvas);
        return canvas;
    }

    private static DistrictPos lineRow(long seed, int x)
    {
        int z = 0;
        while (!UnderwayNetwork.isLineRow(seed, z))
            z++;
        return new DistrictPos(x, z);
    }

    private static DistrictPos lineColumn(long seed, int z)
    {
        int x = 0;
        while (!UnderwayNetwork.isLineColumn(seed, x))
            x++;
        return new DistrictPos(x, z);
    }

    private static boolean inAtrium(AtelierSite site, int x, int z)
    {
        int localX = x - site.hub().originX(), localZ = z - site.hub().originZ();
        return localX >= HubPlanner.ATRIUM_START && localX <= HubPlanner.ATRIUM_END && localZ >= HubPlanner.ATRIUM_START && localZ <= HubPlanner.ATRIUM_END;
    }

    private static boolean inPlan(AtelierSite site, int x, int z)
    {
        return AtelierPlan.inside(site.planX(x, z), 0, site.planZ(x, z));
    }
}
