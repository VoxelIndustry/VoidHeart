package net.voxelindustry.voidheart.common.content.abomination;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AbominationStatsTest
{
    private static AbominationStats stats(FrameSize size, FrameForm form, BloodTier blood, List<AbominationPart> parts, Set<OrganStop> stops)
    {
        return AbominationStats.of(new AbominationDesign(size, form, blood, parts, stops, Calling.COMPANION, 0));
    }

    private static AbominationStats plain(FrameForm form)
    {
        return stats(FrameSize.SMALL, form, BloodTier.MAKER, List.of(), Set.of());
    }

    @Test
    void of_givenLargerFrames_thenStrongerAndSlower()
    {
        var small = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.ICHOR, List.of(), Set.of());
        var medium = stats(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.ICHOR, List.of(), Set.of());
        var large = stats(FrameSize.LARGE, FrameForm.FLESH, BloodTier.ICHOR, List.of(), Set.of());

        assertThat(small.health()).isLessThan(medium.health());
        assertThat(medium.health()).isLessThan(large.health());
        assertThat(small.damage()).isLessThan(medium.damage());
        assertThat(medium.damage()).isLessThan(large.damage());
        assertThat(small.speed()).isGreaterThan(medium.speed());
        assertThat(medium.speed()).isGreaterThan(large.speed());
    }

    @Test
    void of_givenAnUprightBody_thenFrailerAndOtherwiseTheSame()
    {
        for (var size : FrameSize.values())
        {
            var design = new AbominationDesign(size, FrameForm.FLESH, BloodTier.ICHOR, List.of(AbominationPart.CLAWS), Set.of(), Calling.COMPANION, 0);
            var beast = AbominationStats.of(design);
            var upright = AbominationStats.of(design.withShape(BodyShape.BIPED));

            assertThat(upright.health()).isCloseTo(beast.health() * AbominationBalance.BIPED_HEALTH, within(1e-9));
            assertThat(upright.damage()).isEqualTo(beast.damage());
            assertThat(upright.speed()).isEqualTo(beast.speed());
        }
    }

    @Test
    void of_givenRicherBlood_thenStrengthensMoreThanItQuickens()
    {
        var maker = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of());
        var ichor = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.ICHOR, List.of(), Set.of());

        double strength = ichor.health() / maker.health();
        double quickness = ichor.speed() / maker.speed();
        assertThat(strength).isGreaterThan(1);
        assertThat(ichor.damage() / maker.damage()).isCloseTo(strength, within(1e-9));
        assertThat(quickness).isGreaterThan(1).isLessThan(strength);
    }

    @Test
    void of_givenFlesh_thenMendsAndFearsFire()
    {
        var flesh = plain(FrameForm.FLESH);

        assertThat(flesh.regen()).isPositive();
        assertThat(flesh.killMend()).isPositive();
        assertThat(flesh.fireTaken()).isGreaterThan(1);
        assertThat(flesh.magicTaken()).isEqualTo(1);
        assertThat(flesh.physicalTaken()).isEqualTo(1);
    }

    @Test
    void of_givenEarth_thenHitsHarderSlowerAndFearsMagic()
    {
        var flesh = plain(FrameForm.FLESH);
        var earth = plain(FrameForm.EARTH);
        var metal = plain(FrameForm.METAL);

        assertThat(earth.damage()).isGreaterThan(flesh.damage());
        assertThat(earth.physicalTaken()).isLessThan(1).isGreaterThan(metal.physicalTaken());
        assertThat(earth.speed()).isLessThan(flesh.speed());
        assertThat(earth.magicTaken()).isGreaterThan(1);
        assertThat(earth.fireTaken()).isEqualTo(1);
        assertThat(earth.killMend()).isZero();
    }

    @Test
    void of_givenMetal_thenArmouredSlowDeeperAndNeverMends()
    {
        var flesh = plain(FrameForm.FLESH);
        var metal = plain(FrameForm.METAL);

        assertThat(metal.armor()).isGreaterThan(flesh.armor());
        assertThat(metal.physicalTaken()).isLessThan(1);
        assertThat(metal.speed()).isLessThan(flesh.speed());
        assertThat(metal.regen()).isZero();
        assertThat(metal.regenPerSecond(FrameForm.METAL, true)).isZero();
        assertThat(metal.health()).isGreaterThan(flesh.health());
    }

    @Test
    void of_givenEveryWeapon_thenTheirEdgesAddRatherThanCompound()
    {
        var plain = stats(FrameSize.LARGE, FrameForm.EARTH, BloodTier.ICHOR, List.of(), Set.of());
        var armed = stats(FrameSize.LARGE, FrameForm.EARTH, BloodTier.ICHOR, List.of(AbominationPart.CLAWS, AbominationPart.MAW), Set.of(OrganStop.FEROCITY));
        double bare = plain.damage() / AbominationBalance.EARTH_DAMAGE;

        assertThat(armed.damage()).isCloseTo(bare * (AbominationBalance.EARTH_DAMAGE + AbominationBalance.CLAWS_DAMAGE + AbominationBalance.MAW_DAMAGE
                                                     + AbominationBalance.FEROCITY_DAMAGE - 3), within(1e-9));
    }

    @Test
    void of_givenParts_thenEachTunesItsOwnNumber()
    {
        var plain = plain(FrameForm.EARTH);
        var legs = stats(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER, List.of(AbominationPart.LEGS), Set.of());
        var claws = stats(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER, List.of(AbominationPart.CLAWS), Set.of());
        var maw = stats(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER, List.of(AbominationPart.MAW), Set.of());

        assertThat(legs.speed()).isGreaterThan(plain.speed());
        assertThat(legs.damage()).isEqualTo(plain.damage());
        assertThat(claws.damage()).isGreaterThan(plain.damage());
        assertThat(maw.damage()).isGreaterThan(plain.damage());
        // Only a Flesh body mends by its bite
        assertThat(maw.biteMend()).isZero();
        assertThat(stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.MAW), Set.of()).biteMend()).isPositive();
    }

    @Test
    void of_givenStops_thenEachTradesOneThingForAnother()
    {
        var plain = plain(FrameForm.FLESH);
        var bulk = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(OrganStop.BULK));
        var haste = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(OrganStop.HASTE));
        var ferocity = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(OrganStop.FEROCITY));
        var vigil = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(OrganStop.VIGIL));

        assertThat(bulk.health()).isGreaterThan(plain.health());
        assertThat(bulk.scale()).isGreaterThan(plain.scale());
        assertThat(bulk.speed()).isLessThan(plain.speed());

        assertThat(haste.speed()).isGreaterThan(plain.speed());
        assertThat(haste.health()).isLessThan(plain.health());

        assertThat(ferocity.damage()).isGreaterThan(plain.damage());
        assertThat(ferocity.chaseRange()).isGreaterThan(plain.chaseRange());

        assertThat(vigil.followRange()).isGreaterThan(plain.followRange());
    }

    @Test
    void regenPerSecond_givenEarth_thenGroundedMendsMore()
    {
        var earth = plain(FrameForm.EARTH);

        assertThat(earth.regenPerSecond(FrameForm.EARTH, true)).isGreaterThan(earth.regenPerSecond(FrameForm.EARTH, false));
        assertThat(earth.regenPerSecond(FrameForm.EARTH, false)).isPositive();
    }

    @Test
    void regenPerSecond_givenFlesh_thenTheGroundDoesNotMatter()
    {
        var flesh = plain(FrameForm.FLESH);

        assertThat(flesh.regenPerSecond(FrameForm.FLESH, true)).isEqualTo(flesh.regenPerSecond(FrameForm.FLESH, false))
                .isCloseTo(flesh.regen() * flesh.health(), within(1e-9));
    }

    @Test
    void of_givenPouch_thenCarriesMoreTheLargerItsFrame()
    {
        var bare = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of());
        var small = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.POUCH), Set.of());
        var medium = stats(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.POUCH), Set.of());
        var large = stats(FrameSize.LARGE, FrameForm.FLESH, BloodTier.ICHOR, List.of(AbominationPart.POUCH), Set.of());
        var largeBare = stats(FrameSize.LARGE, FrameForm.FLESH, BloodTier.ICHOR, List.of(AbominationPart.ARMS), Set.of());

        assertThat(bare.carrySlots()).isEqualTo(1);
        assertThat(largeBare.carrySlots()).isEqualTo(1);
        assertThat(small.carrySlots()).isGreaterThan(bare.carrySlots());
        assertThat(medium.carrySlots()).isGreaterThan(small.carrySlots());
        assertThat(large.carrySlots()).isGreaterThan(medium.carrySlots());
    }

    @Test
    void of_givenMovementParts_thenEachGivesItsOwnWay()
    {
        var plain = AbominationStats.of(new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(), Set.of(), Calling.MOUNT, 0));
        var winged = AbominationStats.of(new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.WINGS),
                Set.of(), Calling.MOUNT, 0));
        var finned = AbominationStats.of(new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.FINS),
                Set.of(), Calling.MOUNT, 0));

        assertThat(plain.flySpeed()).isZero();
        assertThat(plain.swimSpeed()).isZero();
        assertThat(plain.waterEfficiency()).isZero();
        assertThat(winged.flySpeed()).isPositive();
        assertThat(winged.swimSpeed()).isZero();
        assertThat(finned.swimSpeed()).isPositive();
        assertThat(finned.waterEfficiency()).isEqualTo(AbominationBalance.FINS_WATER_EFFICIENCY);
        assertThat(finned.flySpeed()).isZero();
    }

    @Test
    void of_givenCarapace_thenArmouredSteadierAndSlower()
    {
        var plain = plain(FrameForm.FLESH);
        var shelled = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.CARAPACE), Set.of());
        var largeShelled = stats(FrameSize.LARGE, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.CARAPACE), Set.of());
        var large = stats(FrameSize.LARGE, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of());

        assertThat(shelled.armor()).isGreaterThan(plain.armor());
        assertThat(largeShelled.armor() - large.armor()).isGreaterThan(shelled.armor() - plain.armor());
        assertThat(plain.knockbackResist()).isZero();
        assertThat(shelled.knockbackResist()).isEqualTo(AbominationBalance.CARAPACE_KNOCKBACK);
        assertThat(shelled.speed()).isLessThan(plain.speed());
    }

    @Test
    void of_givenSenses_thenEyesSeeFartherAndEarsHear()
    {
        var plain = plain(FrameForm.FLESH);
        var eyed = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.EYES), Set.of());
        var eared = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.EARS), Set.of());
        var watchful = stats(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.EARS), Set.of(OrganStop.VIGIL));

        assertThat(eyed.followRange()).isEqualTo(plain.followRange() + AbominationBalance.EYES_SIGHT);
        assertThat(plain.hearRange()).isZero();
        assertThat(eyed.hearRange()).isZero();
        assertThat(eared.hearRange()).isEqualTo(AbominationBalance.EARS_RANGE);
        assertThat(watchful.hearRange()).isEqualTo(AbominationBalance.VIGIL_EARS_RANGE);
    }

    @Test
    void of_givenSpines_thenReturnsAShareOfBlows()
    {
        assertThat(plain(FrameForm.METAL).spinesShare()).isZero();
        assertThat(stats(FrameSize.SMALL, FrameForm.METAL, BloodTier.MAKER, List.of(AbominationPart.SPINES), Set.of()).spinesShare())
                .isEqualTo(AbominationBalance.SPINES_SHARE);
    }

    @Test
    void of_givenMediumOrLarge_thenStepsUpAWholeBlock()
    {
        for (var size : FrameSize.values())
        {
            var stats = AbominationStats.of(new AbominationDesign(size, FrameForm.EARTH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 0));
            assertThat(stats.stepHeight()).as(size.name()).isEqualTo(size == FrameSize.SMALL ? 0.6F : 1F);
        }
    }

    @Test
    void of_givenAFeedingMouth_thenItMendsAnyFormMoreTheBiggerItIs()
    {
        double last = 0;
        for (var size : FrameSize.values())
        {
            double mend = stats(size, FrameForm.METAL, BloodTier.ICHOR, List.of(AbominationPart.FEEDING_MOUTH), Set.of()).biteMend();
            assertThat(mend).isGreaterThan(last);
            last = mend;
        }
        assertThat(stats(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER, List.of(AbominationPart.FEEDING_MOUTH), Set.of()).biteMend())
                .isEqualTo(AbominationBalance.FEEDING_MEND[0]);
    }
}
