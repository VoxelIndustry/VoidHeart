package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.PLATFORM_FLOOR;
import static org.assertj.core.api.Assertions.assertThat;

class AtelierGalleryTest
{
    private static final long[] SEEDS = { 1L, 1234L, -77L, 9_000_000_000L };
    private static final int REGIONS = 3;

    /** The gallery cuts only through rock, but for the atrium's wall it leaves by, so it breaks into no wing, trunk or service gallery. */
    @Test
    void cutsOnlyThroughRock()
    {
        for (long seed : SEEDS)
        {
            for (int rz = -REGIONS; rz <= REGIONS; rz++)
            {
                for (int rx = -REGIONS; rx <= REGIONS; rx++)
                {
                    var site = AtelierSite.ofRegion(seed, rx, rz);
                    var without = canvas(site);
                    UnderwayPlans.paint(seed, without, false);
                    for (var leg : AtelierGallery.legs(site))
                    {
                        int half = AtelierGallery.WIDTH / 2;
                        for (int z = Math.min(leg.z0(), leg.z1()) - half; z <= Math.max(leg.z0(), leg.z1()) + half; z++)
                        {
                            for (int x = Math.min(leg.x0(), leg.x1()) - half; x <= Math.max(leg.x0(), leg.x1()) + half; x++)
                            {
                                if (inAtrium(site, x, z) || inPlan(site, x, z))
                                    continue;
                                for (int y = PLATFORM_FLOOR; y <= PLATFORM_FLOOR + AtelierGallery.HEIGHT; y++)
                                    assertThat(without.get(x, y, z)).as("seed %d region %d %d at %d %d %d", seed, rx, rz, x, y, z).isEqualTo(UnderwayMaterial.ROCK);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void leadsOnFootFromTheHubsPlatformToTheDoor()
    {
        for (long seed : SEEDS)
        {
            for (int rz = -REGIONS; rz <= REGIONS; rz++)
            {
                for (int rx = -REGIONS; rx <= REGIONS; rx++)
                {
                    var site = AtelierSite.ofRegion(seed, rx, rz);
                    var canvas = canvas(site);
                    UnderwayPlans.paint(seed, canvas);
                    var first = AtelierGallery.legs(site).getFirst();
                    var last = AtelierGallery.legs(site).getLast();
                    int back = Integer.signum(first.z1() - first.z0()) * 3;
                    var walker = new UnderwayWalker(canvas, first.x0(), PLATFORM_FLOOR + 1, first.z0() - back);
                    assertThat(walker.reaches(last.x1(), PLATFORM_FLOOR + 1, last.z1())).as("seed %d region %d %d", seed, rx, rz).isTrue();
                    var armour = new FrameWalker(canvas, first.x0(), PLATFORM_FLOOR + 1, first.z0() - back);
                    assertThat(armour.reaches(last.x1(), PLATFORM_FLOOR + 1, last.z1())).as("seed %d region %d %d in a Void Armor", seed, rx, rz).isTrue();
                    int middle = (AtelierPlan.MOUTH_X0 + AtelierPlan.MOUTH_X1) / 2;
                    assertThat(site.planX(last.x1(), last.z1())).isEqualTo(middle);
                    assertThat(site.planZ(last.x1(), last.z1())).isEqualTo(AtelierPlan.LENGTH);
                }
            }
        }
    }

    private static UnderwayCanvas canvas(AtelierSite site)
    {
        int minX = Math.min(site.hub().originX(), site.district().originX());
        int minZ = Math.min(site.hub().originZ(), site.district().originZ());
        var canvas = new UnderwayCanvas(DistrictPos.PITCH + DistrictPos.SIZE, DistrictPos.PITCH + DistrictPos.SIZE);
        canvas.reset(minX, minZ);
        return canvas;
    }

    private static boolean inAtrium(AtelierSite site, int x, int z)
    {
        int localX = x - site.hub().originX(), localZ = z - site.hub().originZ();
        return localX >= HubPlanner.ATRIUM_START - 1 && localX <= HubPlanner.ATRIUM_END + 1 && localZ >= HubPlanner.ATRIUM_START - 1 && localZ <= HubPlanner.ATRIUM_END + 1;
    }

    private static boolean inPlan(AtelierSite site, int x, int z)
    {
        return AtelierPlan.inside(site.planX(x, z), 0, site.planZ(x, z));
    }
}
