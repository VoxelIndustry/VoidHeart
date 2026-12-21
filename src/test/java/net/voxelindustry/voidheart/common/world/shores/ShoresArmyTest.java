package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresArmyTest
{
    private static final long[] SEEDS    = { 1, 42, 1234567, -987654321L };
    private static final int    HEADROOM = 3;
    private static final int    ENGINE_HEADROOM = 4;

    @Test
    void theSealedDominionHasNoArmy()
    {
        for (long seed : SEEDS)
            assertThat(ShoresPlan.of(seed).army(ShoresLanding.SEALED)).isNull();
    }

    @Test
    void everyPostStandsOnTheCampsFloorWithRoomOverIt()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var world = new World(plan, dominion);
            for (var post : army.posts())
            {
                int inland = -post.z();
                assertThat(world.solid(post.x(), post.y() - 1, inland)).as("floor under %s, seed %d", post, seed).isTrue();
                for (int up = 0; up < HEADROOM; up++)
                    assertThat(world.solid(post.x(), post.y() + up, inland)).as("room %d over %s, seed %d", up, post, seed).isFalse();
            }
        });
    }

    @Test
    void noTwoStandOnOneSpotAndAllStandInTheCamp()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var muster = plan.muster(dominion);
            var spots = new HashSet<Long>();
            for (var post : army.posts())
            {
                assertThat(spots.add(((long) post.x() << 32) ^ (post.z() & 0xFFFF_FFFFL))).as("%s, seed %d", post, seed).isTrue();
                int inland = -post.z();
                assertThat(inland).isBetween(ShoresMuster.CAMP_START, ShoresMuster.CAMP_END - 1);
                assertThat(Math.abs(post.x() - muster.axis())).isLessThanOrEqualTo(ShoresMuster.CAMP_HALF);
                // Off the road, which the waves march down
                assertThat(Math.abs(post.x() - muster.axis())).isGreaterThan(ShoresMuster.KERB);
            }
        });
    }

    @Test
    void eachCampHoldsBothCompaniesAndManyInItsBarracks()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            long yard = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.YARD).count();
            long barracks = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.BARRACK).count();
            assertThat(yard).isEqualTo(2L * ShoresArmy.COMPANY_FILES * ShoresArmy.COMPANY_RANKS);
            assertThat(barracks).as("seed %d dominion %d", seed, dominion).isBetween(12L, 120L);
        });
    }

    @Test
    void eachCompanyHasAStandardBearerBeforeItsFrontRank()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var muster = plan.muster(dominion);
            var standards = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.STANDARD).toList();
            assertThat(standards).hasSize(2);
            var yard = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.YARD).toList();
            for (var standard : standards)
            {
                int side = Integer.signum(standard.x() - muster.axis());
                var company = yard.stream().filter(post -> Integer.signum(post.x() - muster.axis()) == side).toList();
                int front = company.stream().mapToInt(post -> -post.z()).max().orElseThrow();
                assertThat(-standard.z()).isEqualTo(front + ShoresArmy.STANDARD_BEFORE);
                assertThat(standard.yaw()).isEqualTo(ShoresArmy.FACING_INLAND);
                // On the yard's level, before the company's middle file
                assertThat(standard.y()).isEqualTo(company.getFirst().y());
                assertThat(Math.abs(standard.x() - muster.axis())).isEqualTo(ShoresArmy.COMPANY_U);
            }
        });
    }

    @Test
    void eachCompanyHasANoviceBehindItsRearRank()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var muster = plan.muster(dominion);
            var novices = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.NOVICE).toList();
            assertThat(novices).hasSize(2);
            var yard = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.YARD).toList();
            for (var novice : novices)
            {
                int side = Integer.signum(novice.x() - muster.axis());
                var company = yard.stream().filter(post -> Integer.signum(post.x() - muster.axis()) == side).toList();
                int rear = company.stream().mapToInt(post -> -post.z()).min().orElseThrow();
                assertThat(-novice.z()).isEqualTo(rear - ShoresArmy.NOVICE_BEHIND);
                assertThat(novice.y()).isEqualTo(company.getFirst().y());
                assertThat(Math.abs(novice.x() - muster.axis())).isEqualTo(ShoresArmy.COMPANY_U);
            }
        });
    }

    @Test
    void twoWreckEnginesGuardTheYardWithRoomForTheirBulk()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var muster = plan.muster(dominion);
            var yard = muster.terraces().getLast();
            var engines = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.ENGINE).toList();
            assertThat(engines).hasSize(2);
            assertThat(engines.stream().mapToInt(post -> Integer.signum(post.x() - muster.axis())).sum()).isZero();
            var world = new World(plan, dominion);
            var others = army.posts().stream().filter(post -> post.kind() != ShoresArmy.Kind.ENGINE).toList();
            for (var engine : engines)
            {
                assertThat(engine.y()).isEqualTo(yard.level());
                assertThat(engine.yaw()).isEqualTo(ShoresArmy.FACING_SEAWARD);
                // Its bulk, a block either side and four high, stands on the yard's floor with nothing in the way, clear of the road and its fellows
                for (int dx = -1; dx <= 1; dx++)
                {
                    for (int dz = -1; dz <= 1; dz++)
                    {
                        int x = engine.x() + dx, inland = -engine.z() + dz;
                        assertThat(world.solid(x, engine.y() - 1, inland)).as("floor under %s at %d %d, seed %d", engine, dx, dz, seed).isTrue();
                        for (int up = 0; up < ENGINE_HEADROOM; up++)
                            assertThat(world.solid(x, engine.y() + up, inland)).as("room %d over %s at %d %d, seed %d", up, engine, dx, dz, seed).isFalse();
                    }
                }
                assertThat(Math.abs(engine.x() - muster.axis()) - 1).isGreaterThan(ShoresMuster.KERB);
                for (var other : others)
                    assertThat(Math.max(Math.abs(other.x() - engine.x()), Math.abs(other.z() - engine.z()))).as("%s by %s", other, engine).isGreaterThan(2);
            }
        });
    }

    @Test
    void heraldsStandOnTheSeawardWallsWalkLookingOutToSea()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var heralds = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.WALL).toList();
            assertThat(heralds).hasSize(2 * ShoresArmy.HERALD_U.length);
            var world = new World(plan, dominion);
            for (var herald : heralds)
            {
                assertThat(-herald.z()).isBetween(ShoresMuster.CAMP_START, ShoresMuster.CAMP_START + ShoresMuster.WALL - 1);
                assertThat(herald.yaw()).isEqualTo(ShoresArmy.FACING_SEAWARD);
                // Over the camp's floor, up on the wall, and nothing over its head that would hide the strand
                assertThat(herald.y()).isGreaterThan(plan.muster(dominion).levelAt(-herald.z()));
                assertThat(world.solid(herald.x(), herald.y() - 1, -herald.z())).as("wall under %s, seed %d", herald, seed).isTrue();
                for (int up = 0; up < HEADROOM; up++)
                    assertThat(world.solid(herald.x(), herald.y() + up, -herald.z())).as("room %d over %s", up, herald).isFalse();
            }
        });
    }

    @Test
    void aNoviceStandsBeforeEveryKilnsMouthFacingIt()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var muster = plan.muster(dominion);
            var stokers = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.STOKER).toList();
            assertThat(stokers).hasSize(ShoresMuster.KILNS);
            for (var kiln : muster.kilns())
            {
                int sign = Integer.signum(kiln[0] - muster.axis());
                var stoker = stokers.stream().filter(post -> post.z() == kiln[2] && post.y() == kiln[1]
                                                             && post.x() == kiln[0] - sign * (ShoresMuster.KILN_MOUTH + ShoresArmy.STOKER_BEFORE)).findFirst();
                assertThat(stoker).as("a stoker before the kiln at %d %d %d, seed %d", kiln[0], kiln[1], kiln[2], seed).isPresent();
                // Facing away from the road, toward the mouth
                var facing = net.minecraft.core.Direction.fromYRot(stoker.get().yaw());
                assertThat(facing.getStepX()).isEqualTo(sign);
            }
        });
    }

    @Test
    void twoOrThreeCarriersEachWalkFromABarrackDoorOfTheirOwnToAKilnsYard()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var muster = plan.muster(dominion);
            var world = new World(plan, dominion);
            var carries = army.carries();
            assertThat(carries.size()).as("seed %d dominion %d", seed, dominion).isBetween(ShoresArmy.CARRIERS_LEAST, ShoresArmy.CARRIERS_MOST);
            var stores = new HashSet<Long>();
            var kilns = new HashSet<Long>();
            for (var carry : carries)
            {
                var store = carry.store();
                assertThat(store.kind()).isEqualTo(ShoresArmy.Kind.CARRIER);
                assertThat(army.posts()).contains(store);
                assertThat(army.carry(store.x(), store.y(), store.z())).isEqualTo(carry);
                assertThat(stores.add(((long) store.x() << 32) ^ (store.z() & 0xFFFF_FFFFL))).isTrue();
                // Just inside a barrack's street door
                assertThat(muster.barracks().stream().anyMatch(barrack -> barrack[2] == store.z() && barrack[1] == store.y()
                        && Math.abs(store.x() - muster.axis()) == ShoresMuster.LOT_NEAR + 1 && Integer.signum(barrack[0] - muster.axis()) == Integer.signum(store.x() - muster.axis())))
                        .as("%s stands inside a barrack's door, seed %d", store, seed).isTrue();
                // Before a kiln's mouth, to one side, one carrier to a kiln
                var kiln = muster.kilns().stream().filter(each -> each[1] == carry.kilnY() && Math.abs(each[2] - carry.kilnZ()) == ShoresArmy.SET_DOWN_ASIDE
                        && each[0] - Integer.signum(each[0] - muster.axis()) * (ShoresMuster.KILN_MOUTH + ShoresArmy.SET_DOWN_BEFORE) == carry.kilnX()).findFirst();
                assertThat(kiln).as("%s sets down before a kiln, seed %d", carry, seed).isPresent();
                assertThat(kilns.add(((long) kiln.get()[0] << 32) ^ (kiln.get()[2] & 0xFFFF_FFFFL))).isTrue();
                int inland = -carry.kilnZ();
                assertThat(world.solid(carry.kilnX(), carry.kilnY() - 1, inland)).as("floor where %s sets down, seed %d", carry, seed).isTrue();
                for (int up = 0; up < HEADROOM; up++)
                    assertThat(world.solid(carry.kilnX(), carry.kilnY() + up, inland)).as("room %d where %s sets down, seed %d", up, carry, seed).isFalse();
            }
        });
    }

    @Test
    void theYardsDrillNeverStepsOneRankOntoAnother()
    {
        assertThat(MusterDrill.PACES).isLessThan(ShoresArmy.RANK_SPACING);
        assertThat(MusterDrill.PACES).isLessThanOrEqualTo(ShoresArmy.STANDARD_BEFORE);
    }

    @Test
    void theArmyIsDrawnFromManyWorlds()
    {
        var seen = EnumSet.noneOf(TakenOrigin.class);
        forEachArmy((seed, plan, dominion, army) -> army.posts().stream().filter(post -> post.kind() != ShoresArmy.Kind.WALL).forEach(post -> seen.add(post.origin())));
        assertThat(seen).containsAll(List.of(TakenOrigin.values()));
    }

    @Test
    void theSameSeedStandsTheSameArmy()
    {
        var first = ShoresPlan.of(SEEDS[1]).army(2).posts();
        var again = new ShoresArmy(ShoresPlan.of(SEEDS[1]), ShoresPlan.of(SEEDS[1]).muster(2)).posts();
        assertThat(again).isEqualTo(first);
    }

    @Test
    void originsAreDrawnByWeight()
    {
        int overworld = 0;
        int daedalus = 0;
        int samples = 10_000;
        for (int sample = 0; sample < samples; sample++)
        {
            var origin = TakenOrigin.draw((sample + 0.5) / samples);
            if (origin == TakenOrigin.OVERWORLD)
                overworld++;
            else if (origin == TakenOrigin.DAEDALUS)
                daedalus++;
        }
        assertThat(overworld / (double) samples).isBetween(0.28, 0.3);
        assertThat(daedalus / (double) samples).isBetween(0.16, 0.17);
        assertThat(TakenOrigin.draw(0)).isEqualTo(TakenOrigin.OVERWORLD);
        assertThat(TakenOrigin.draw(1)).isEqualTo(TakenOrigin.MONASTERY);
    }

    @Test
    void everyCaptiveStandsOnItsPensFloorOffItsStair()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            var world = new World(plan, dominion);
            var muster = plan.muster(dominion);
            var spots = new HashSet<Long>();
            for (var captive : army.captives())
            {
                int[] pen = muster.pits().get(captive.pit());
                int sign = Integer.signum(pen[0] - muster.axis());
                int across = (captive.x() - pen[0]) * sign;
                // Across the pen from -3, the stair's side, to 3; the stair itself left clear
                assertThat(across).as("%s, seed %d", captive, seed).isBetween(-2, 3);
                assertThat(Math.abs(captive.z() - pen[2])).isLessThanOrEqualTo(3);
                assertThat(captive.y()).isEqualTo(pen[1]);
                int inland = -captive.z();
                assertThat(world.solid(captive.x(), captive.y() - 1, inland)).as("floor under %s, seed %d", captive, seed).isTrue();
                for (int up = 0; up < HEADROOM; up++)
                    assertThat(world.solid(captive.x(), captive.y() + up, inland)).as("room %d over %s, seed %d", up, captive, seed).isFalse();
                assertThat(spots.add(((long) captive.x() << 32) ^ (captive.z() & 0xFFFF_FFFFL))).isTrue();
            }
        });
    }

    @Test
    void everyPenHoldsOneToThreeCaptives()
    {
        forEachArmy((seed, plan, dominion, army) ->
        {
            int[] held = new int[plan.muster(dominion).pits().size()];
            army.captives().forEach(captive -> held[captive.pit()]++);
            for (int count : held)
                assertThat(count).isBetween(ShoresArmy.CAPTIVES_LEAST, ShoresArmy.CAPTIVES_MOST);
            assertThat(army.captives().size()).as("seed %d dominion %d", seed, dominion).isGreaterThanOrEqualTo(ShoresArmy.WAVE);
        });
    }

    @Test
    void wavesThinWithEveryBrokenKilnAndRunOutWithThePens()
    {
        assertThat(ShoresArmy.waveSize(3, 100)).isEqualTo(ShoresArmy.WAVE);
        assertThat(ShoresArmy.waveSize(2, 100)).isEqualTo(ShoresArmy.WAVE * 2 / 3);
        assertThat(ShoresArmy.waveSize(1, 100)).isEqualTo(ShoresArmy.WAVE / 3);
        assertThat(ShoresArmy.waveSize(0, 100)).isZero();
        assertThat(ShoresArmy.waveSize(3, 5)).isEqualTo(5);
        assertThat(ShoresArmy.waveSize(3, 0)).isZero();
    }

    private interface ArmyCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresArmy army);
    }

    private static void forEachArmy(ArmyCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var army = plan.army(dominion);
                if (army != null)
                    check.check(seed, plan, dominion, army);
            }
        }
    }

    /** The blocks of one dominion as the generator writes them, solid or not, with what the pilgrims built over its graded land. */
    static final class World
    {
        private final ShoresPlan             plan;
        private final List<ShoresStructure> structures;

        World(ShoresPlan plan, int dominion)
        {
            this.plan = plan;
            this.structures = plan.structures(dominion);
        }

        boolean solid(int x, int y, int inland)
        {
            int land = ShoresTerrain.top(plan, x, -inland);
            for (var structure : structures)
            {
                var span = structure.builtSpan(x, -inland);
                if (span == null || y < span[0] || y > span[1])
                    continue;
                var build = structure.at(x, y, -inland, land);
                if (build != ShoresBuild.EMPTY)
                    return build.solid();
            }
            return y <= ShoresTerrain.surface(plan, x, -inland);
        }
    }
}
