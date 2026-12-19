package net.voxelindustry.voidheart.common.content.atelier;

import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CoreTugTest
{
    private static final long SEED = 1234L;

    @Test
    void overTheUnderwayACorePullsToTheHatchOverTheNearestHub()
    {
        var site = AtelierSite.ofRegion(SEED, 0, 0);
        var hub = site.hub();
        var toward = CoreTug.toward(SEED, hub.originX() + 20, 10, hub.originZ() + 20);
        var fort = UnderwayPlans.fort(SEED, hub);
        assertThat(toward.getY()).isEqualTo(1);
        assertThat(toward.getX()).isBetween(fort.hatchX(), fort.hatchX() + 7);
        assertThat(toward.getZ()).isBetween(fort.hatchZ(), fort.hatchZ() + 7);
    }

    @Test
    void inTheUnderwayACorePullsToTheAteliersLock()
    {
        var site = AtelierSite.ofRegion(SEED, 0, 0);
        var hub = site.hub();
        var toward = CoreTug.toward(SEED, hub.originX() + 64, UnderwayLevels.PLATFORM_FLOOR + 1, hub.originZ() + 64);
        assertThat(toward.getX()).isEqualTo(site.worldX(AtelierPlan.LOCK_X, AtelierPlan.LOCK_Z));
        assertThat(toward.getZ()).isEqualTo(site.worldZ(AtelierPlan.LOCK_X, AtelierPlan.LOCK_Z));
        assertThat(DistrictPos.at(toward.getX(), toward.getZ())).isEqualTo(site.district());
    }
}
