package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class AtelierSiteTest
{
    private static final long[] SEEDS = { 1L, 1234L, -77L, 9_000_000_000L };
    private static final int REGIONS = 8;

    @Test
    void eachHubHasOneAtelierUnderAPostDiagonalToIt()
    {
        for (long seed : SEEDS)
        {
            var districts = new HashSet<DistrictPos>();
            for (int rz = -REGIONS; rz <= REGIONS; rz++)
            {
                for (int rx = -REGIONS; rx <= REGIONS; rx++)
                {
                    var site = AtelierSite.ofRegion(seed, rx, rz);
                    assertThat(UnderwayNetwork.nodeAt(seed, site.hub())).isEqualTo(UnderwayNode.HUB);
                    assertThat(Math.floorDiv(site.hub().x(), UnderwayNetwork.REGION)).isEqualTo(rx);
                    assertThat(Math.floorDiv(site.hub().z(), UnderwayNetwork.REGION)).isEqualTo(rz);
                    assertThat(Math.abs(site.district().x() - site.hub().x())).isEqualTo(1);
                    assertThat(Math.abs(site.district().z() - site.hub().z())).isEqualTo(1);
                    assertThat(UnderwayNetwork.nodeAt(seed, site.district())).isEqualTo(UnderwayNode.POST);
                    assertThat(AtelierSite.at(seed, site.district())).isEqualTo(site);
                    assertThat(districts.add(site.district())).isTrue();
                }
            }
        }
    }

    @Test
    void noDistrictButAnAteliersOwnHasOne()
    {
        for (long seed : SEEDS)
        {
            int found = 0;
            for (int z = -30; z <= 30; z++)
            {
                for (int x = -30; x <= 30; x++)
                {
                    var pos = new DistrictPos(x, z);
                    var site = AtelierSite.at(seed, pos);
                    if (site == null)
                        continue;
                    found++;
                    assertThat(site.district()).isEqualTo(pos);
                    assertThat(AtelierSite.ofHub(seed, site.hub())).isEqualTo(site);
                }
            }
            assertThat(found).isBetween(64, 200);
        }
    }

    /** Only the post's own gallery crosses the chasms round an atelier's district, so taking the post away cuts nobody else off. */
    @Test
    void noOtherPostsGalleryRunsThroughTheAtelier()
    {
        for (long seed : SEEDS)
        {
            for (int rz = -REGIONS; rz <= REGIONS; rz++)
            {
                for (int rx = -REGIONS; rx <= REGIONS; rx++)
                {
                    var site = AtelierSite.ofRegion(seed, rx, rz);
                    int own = UnderwayNetwork.galleryDirection(seed, site.district());
                    for (int direction = 0; direction < Compass.COUNT; direction++)
                        assertThat(UnderwayNetwork.galleryBetween(seed, site.district(), direction)).as("gallery %d", direction).isEqualTo(direction == own);
                }
            }
        }
    }

    @Test
    void theDoorLooksTowardsTheHub()
    {
        for (long seed : SEEDS)
        {
            for (int rz = -REGIONS; rz <= REGIONS; rz++)
            {
                for (int rx = -REGIONS; rx <= REGIONS; rx++)
                {
                    var site = AtelierSite.ofRegion(seed, rx, rz);
                    int stepX = site.hub().x() - site.district().x();
                    int stepZ = site.hub().z() - site.district().z();
                    int facing = site.doorFacing();
                    assertThat(Compass.dx(facing) == stepX || Compass.dz(facing) == stepZ).isTrue();
                    assertThat(site.toWorld(Compass.SOUTH)).isEqualTo(facing);
                }
            }
        }
    }

    @Test
    void thePlanTurnsIntoItsDistrictAndBack()
    {
        for (int facing = 0; facing < Compass.COUNT; facing++)
        {
            var site = new AtelierSite(new DistrictPos(3, -2), new DistrictPos(4, -1), facing);
            int mouthX = site.worldX(AtelierPlan.CENTRE_X, AtelierPlan.LENGTH - 1);
            int mouthZ = site.worldZ(AtelierPlan.CENTRE_X, AtelierPlan.LENGTH - 1);
            int innerX = site.worldX(AtelierPlan.CENTRE_X, AtelierPlan.LENGTH - 2);
            int innerZ = site.worldZ(AtelierPlan.CENTRE_X, AtelierPlan.LENGTH - 2);
            assertThat(mouthX - innerX).isEqualTo(Compass.dx(facing));
            assertThat(mouthZ - innerZ).isEqualTo(Compass.dz(facing));
            for (int z = 0; z < AtelierPlan.LENGTH; z += 7)
            {
                for (int x = 0; x < AtelierPlan.WIDTH; x += 5)
                {
                    int wx = site.worldX(x, z), wz = site.worldZ(x, z);
                    assertThat(DistrictPos.at(wx, wz)).isEqualTo(site.district());
                    assertThat(DistrictPos.isInsideDistrict(wx, wz)).isTrue();
                    assertThat(site.planX(wx, wz)).isEqualTo(x);
                    assertThat(site.planZ(wx, wz)).isEqualTo(z);
                }
            }
            int eastX = site.worldX(1, 0) - site.worldX(0, 0);
            int eastZ = site.worldZ(1, 0) - site.worldZ(0, 0);
            assertThat(eastX).isEqualTo(Compass.dx(site.toWorld(Compass.EAST)));
            assertThat(eastZ).isEqualTo(Compass.dz(site.toWorld(Compass.EAST)));
        }
    }
}
