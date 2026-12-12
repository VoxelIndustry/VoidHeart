package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * How a breach over water feeds: its places shared between gorgers and lampreys, the coasts its gorgers raid, what its lampreys crop, and the throat
 * they come and go by.
 */
class BreachFeedersTest
{
    // ---- The split

    @Test
    void aDryBreachSendsOnlyGorgersAndASeaBreachOnlyLampreys()
    {
        assertThat(FeederSplit.of(6, 0)).isEqualTo(new FeederSplit.Split(6, 0));
        assertThat(FeederSplit.of(6, Breach.UNFITTED)).isEqualTo(new FeederSplit.Split(6, 0));
        assertThat(FeederSplit.of(6, 1)).isEqualTo(new FeederSplit.Split(0, 6));
    }

    @Test
    void aCoastalBreachSharesItsPlacesByItsWetShareKeepingOneOfEach()
    {
        assertThat(FeederSplit.of(8, 0.5F)).isEqualTo(new FeederSplit.Split(4, 4));
        assertThat(FeederSplit.of(8, 0.75F)).isEqualTo(new FeederSplit.Split(2, 6));
        // Mostly sea with a little land, and mostly land with a little sea, each still sends one of the rarer kind
        assertThat(FeederSplit.of(8, 0.97F)).isEqualTo(new FeederSplit.Split(1, 7));
        assertThat(FeederSplit.of(8, 0.02F)).isEqualTo(new FeederSplit.Split(7, 1));
        assertThat(FeederSplit.of(1, 0.5F).gorgers() + FeederSplit.of(1, 0.5F).lampreys()).isEqualTo(1);
        for (int cap = 0; cap <= 8; cap++)
            for (float wet = 0; wet <= 1; wet += 0.05F)
            {
                var split = FeederSplit.of(cap, wet);
                assertThat(split.gorgers() + split.lampreys()).isEqualTo(cap);
            }
    }

    // ---- The coast

    @Test
    void gorgersLandAcrossTheWaterALittleInland()
    {
        // Sea everywhere west of x = 40, land east of it
        var landings = CoastFinder.landings(shore((x, z) -> x < 40, 64), 0, 0, InvasionBalance.RAID_RANGE);
        assertThat(landings).isNotEmpty();
        var nearest = landings.getFirst();
        assertThat(nearest.x()).isBetween(40, 40 + CoastFinder.INLAND + CoastFinder.STEP);
        assertThat(nearest.distance()).isLessThan(40 + CoastFinder.INLAND + CoastFinder.STEP + 1);
        for (var landing : landings)
            assertThat(landing.x()).as("Every landing lies on the land").isGreaterThanOrEqualTo(40);
    }

    @Test
    void noLandingsOnOpenSeaNorFromATearOnLand()
    {
        assertThat(CoastFinder.landings(shore((x, z) -> true, 64), 0, 0, InvasionBalance.RAID_RANGE)).isEmpty();
        assertThat(CoastFinder.landings(shore((x, z) -> false, 64), 0, 0, InvasionBalance.RAID_RANGE)).isEmpty();
        // Land past the raid range doesn't count
        assertThat(CoastFinder.landings(shore((x, z) -> x < InvasionBalance.RAID_RANGE + 10, 64), 0, 0, InvasionBalance.RAID_RANGE)).isEmpty();
    }

    @Test
    void aGorgerInTheWaterMakesForTheLandingNearestIt()
    {
        // An island to the east and a coast to the west
        var landings = CoastFinder.landings(shore((x, z) -> !(x > 50 && x < 60 && Math.abs(z) < 10) && x > -70, 64), 0, 0, InvasionBalance.RAID_RANGE);
        var east = CoastFinder.nearest(landings, 45, 0);
        var west = CoastFinder.nearest(landings, -60, 0);
        assertThat(east.x()).isGreaterThan(50);
        assertThat(west.x()).isLessThanOrEqualTo(-70);
    }

    @Test
    void aCliffOutOfTheWaterIsNoLanding()
    {
        // The water's top lies at 63; a shore rising to 64 is climbed, one rising to 66 isn't
        assertThat(CoastFinder.landings(shore((x, z) -> x < 40, 64), 0, 0, InvasionBalance.RAID_RANGE)).isNotEmpty();
        assertThat(CoastFinder.landings(shore((x, z) -> x < 40, 66), 0, 0, InvasionBalance.RAID_RANGE)).isEmpty();
    }

    /**
     * Sea whose water stands to 63 over a floor at 40 where a predicate says, land whose surface lies at a height elsewhere.
     */
    private static CoastFinder.Column shore(java.util.function.BiPredicate<Integer, Integer> sea, int land)
    {
        return new CoastFinder.Column()
        {
            @Override
            public int surface(int x, int z)
            {
                return sea.test(x, z) ? 63 : land;
            }

            @Override
            public int floor(int x, int z)
            {
                return sea.test(x, z) ? 40 : land;
            }
        };
    }

    // ---- What lampreys crop

    @Test
    void lampreysCropKelpTopsSeagrassAndLivingCoral()
    {
        assertThat(LampreyDiet.massOf("kelp", true)).isEqualTo(InvasionBalance.MASS_KELP);
        // A stalk's last segment is its root, which it leaves to grow back
        assertThat(LampreyDiet.massOf("kelp", false)).isZero();
        assertThat(LampreyDiet.massOf("kelp_plant", true)).isZero();
        assertThat(LampreyDiet.massOf("seagrass", false)).isEqualTo(InvasionBalance.MASS_SEAGRASS);
        assertThat(LampreyDiet.massOf("tall_seagrass", false)).isEqualTo(InvasionBalance.MASS_SEAGRASS);
        assertThat(LampreyDiet.massOf("brain_coral_block", false)).isEqualTo(InvasionBalance.MASS_CORAL);
        assertThat(LampreyDiet.massOf("dead_brain_coral_block", false)).isZero();
        assertThat(LampreyDiet.massOf("sand", false)).isZero();
    }

    @Test
    void livingCoralIsLeftDead()
    {
        for (var kind : new String[] { "tube", "brain", "bubble", "fire", "horn" })
            for (var form : new String[] { "_coral", "_coral_block", "_coral_fan", "_coral_wall_fan" })
                assertThat(LampreyDiet.deadCoral(kind + form)).isEqualTo("dead_" + kind + form);
        assertThat(LampreyDiet.deadCoral("dead_tube_coral")).isNull();
        assertThat(LampreyDiet.deadCoral("coral_reef")).isNull();
    }

    // ---- Spreaders over the sea

    @Test
    void aSpreaderMakesForDryLandBeforeOpenWater()
    {
        var spots = java.util.List.of(new double[] { 0, 0 }, new double[] { 10, 0 }, new double[] { 20, 0 }, new double[] { 30, 0 });
        // The first untainted dry spot, past untainted wet ones and tainted dry ones
        assertThat(SpreaderSeek.pick(spots, spot -> spot[0] >= 10, spot -> spot[0] < 25)).isEqualTo(3);
        // All wet: the first untainted of them, a buoy
        assertThat(SpreaderSeek.pick(spots, spot -> spot[0] >= 10, spot -> true)).isEqualTo(1);
        // None untainted: nowhere
        assertThat(SpreaderSeek.pick(spots, spot -> false, spot -> false)).isEqualTo(-1);
    }

    // ---- The raft's trickle

    @Test
    void theRaftFeedsByItsSizeUpToACap()
    {
        assertThat(RaftTrickle.perMinute(0)).isZero();
        assertThat(RaftTrickle.perMinute(100)).isEqualTo(100 * InvasionBalance.RAFT_MASS_PER_BLOCK);
        assertThat(RaftTrickle.perMinute(1_000_000)).isEqualTo(InvasionBalance.RAFT_MASS_CAP);
        assertThat(RaftTrickle.perMinute(-5)).isZero();
    }

    @Test
    void theRaftsShareIsSmoothedAcrossLooks()
    {
        // The first look is taken as it is; later ones lean it only part way, so a hole cut in the raft shows over a while
        assertThat(RaftTrickle.share(-1, 8, 16)).isEqualTo(0.5F);
        float share = RaftTrickle.share(0.5F, 0, 16);
        assertThat(share).isLessThan(0.5F).isGreaterThan(0.4F);
        float settled = 0.5F;
        for (int look = 0; look < 200; look++)
            settled = RaftTrickle.share(settled, 16, 16);
        assertThat(settled).isGreaterThan(0.99F);
        assertThat(RaftTrickle.share(0.3F, 0, 0)).isEqualTo(0.3F);
    }

    // ---- The throat

    @Test
    void theThroatLiesInsideTheRibcageClearOfTheHeartAndTheMounds()
    {
        long seed = 0x1234_5678_9ABCL;
        for (float yaw = 0; yaw < 180; yaw += 7)
        {
            var mounds = new HashSet<Long>();
            for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
                for (var block : RibPlan.rib(rib, yaw, seed + (long) yaw))
                    if (block.dy() <= 0)
                        mounds.add(BlockPos.asLong(block.dx(), 0, block.dz()));
            int held = 0;
            for (int dx = -6; dx <= 6; dx++)
                for (int dz = -6; dz <= 6; dz++)
                {
                    if (!BreachThroat.holds(yaw, dx, dz))
                        continue;
                    held++;
                    float distance = (float) Math.sqrt(dx * dx + dz * dz);
                    assertThat(distance).as("Throat at %d %d, yaw %.0f", dx, dz, yaw).isGreaterThan(RaftFront.HEART).isLessThan(RaftFront.CAGE);
                    assertThat(mounds).as("Throat at %d %d, yaw %.0f", dx, dz, yaw).doesNotContain(BlockPos.asLong(dx, 0, dz));
                }
            assertThat(held).isEqualTo(5);
        }
    }
}
