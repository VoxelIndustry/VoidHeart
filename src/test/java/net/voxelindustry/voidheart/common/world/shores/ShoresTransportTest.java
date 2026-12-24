package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresTransportTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };
    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    @Test
    void onlyTheSealedDominionHasOneAndItStaysInside()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var transport = plan.transport(dominion);
                if (dominion != ShoresLanding.SEALED)
                {
                    assertThat(transport).isNull();
                    continue;
                }
                assertThat(plan.structures(dominion)).contains(transport);
                forEachColumn(transport, (x, z) ->
                {
                    if (transport.digs(x, z) || transport.builtSpan(x, z) != null)
                        assertThat(x).isBetween(VoidShores.dominionWest(ShoresLanding.SEALED), ShoresTerrain.EAST - 1);
                });
            }
        }
    }

    @Test
    void nothingElseIsBuiltOrLevelledInItsCrater()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var transport = plan.transport(ShoresLanding.SEALED);
            forEachColumn(transport, (x, z) ->
            {
                if (!transport.digs(x, z) && transport.builtSpan(x, z) == null)
                    return;
                int land = ShoresTerrain.top(plan, x, z);
                assertThat(land).as("seed %d at %d %d", seed, x, z).isNotEqualTo(ShoresTerrain.NONE);
                for (var structure : plan.structures(ShoresLanding.SEALED))
                {
                    if (structure == transport)
                        continue;
                    assertThat(structure.builtSpan(x, z)).as("seed %d %s at %d %d", seed, structure, x, z).isNull();
                    assertThat(structure.groundTop(x, z, land)).as("seed %d %s at %d %d", seed, structure, x, z).isEqualTo(land);
                }
            });
        }
    }

    @Test
    void itsCraterIsDeepUnderItsBowAndOpenBehindItsStern()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var transport = plan.transport(ShoresLanding.SEALED);
            int bow = 0, sea = Integer.MAX_VALUE;
            for (int s = ShoresTransport.LENGTH; s < ShoresTransport.LENGTH + 40; s++)
                bow = Math.max(bow, ShoresTerrain.surface(plan, transport.keel(), ShoresTransport.z(s)) + 1 - transport.level());
            int high = Integer.MIN_VALUE;
            for (int s = -60; s < 0; s++)
                high = Math.max(high, ShoresTerrain.surface(plan, transport.keel(), ShoresTransport.z(s)) + 1 - transport.level());
            assertThat(bow).as("seed %d: the bank before the bow", seed).isGreaterThanOrEqualTo(7);
            assertThat(high).as("seed %d: the furrow behind the stern", seed).isLessThanOrEqualTo(4);
        }
    }

    @Test
    void theLandStaysThickUnderItAndGroundNeverFillsItsHold()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var transport = plan.transport(ShoresLanding.SEALED);
            forEachColumn(transport, (x, z) ->
            {
                if (!transport.digs(x, z))
                    return;
                int top = ShoresTerrain.surface(plan, x, z);
                assertThat(top - ShoresTerrain.bottom(seed, x, z, top)).as("seed %d at %d %d", seed, x, z).isGreaterThanOrEqualTo(6);
            });
            for (int s = 0; s < ShoresTransport.LENGTH; s++)
            {
                for (int a = -ShoresTransport.half(s, 1); a <= ShoresTransport.half(s, 1); a++)
                    assertThat(ShoresTerrain.surface(plan, transport.keel() + ShoresTransport.shear(s) + a, ShoresTransport.z(s))).isEqualTo(transport.level() - 1);
            }
        }
    }

    @Test
    void everyPropStandsOnSomething()
    {
        for (long seed : SEEDS)
        {
            var transport = ShoresPlan.of(seed).transport(ShoresLanding.SEALED);
            forEachColumn(transport, (x, z) ->
            {
                for (int y = transport.level(); y < transport.level() + ShoresTransport.HIGH; y++)
                {
                    int code = transport.code(x, y, z);
                    var kind = TransportBlock.of(code);
                    if (!kind.isProp() || kind == TransportBlock.ATELIER_PROP && (pieceHeight(code) > 0 || screw(code)))
                        continue;
                    assertThat(transport.code(x, y - 1, z)).as("seed %d %s at %d %d %d", seed, kind, x, y, z).isNotZero();
                }
            });
        }
    }

    /** Every piece of each of its own props points back to the corner the prop was laid from, and each corner gathers them all. */
    @Test
    void itsOwnPropsArePlacedWhole()
    {
        for (long seed : SEEDS)
        {
            var transport = ShoresPlan.of(seed).transport(ShoresLanding.SEALED);
            var placed = new HashMap<String, Set<Integer>>();
            var used = EnumSet.noneOf(AtelierProp.class);
            forEachColumn(transport, (x, z) ->
            {
                for (int y = transport.level() - 6; y < transport.level() + 30; y++)
                {
                    int code = transport.code(x, y, z);
                    if (TransportBlock.of(code) != TransportBlock.ATELIER_PROP)
                        continue;
                    var prop = AtelierProp.of(TransportBlock.prop(code));
                    int facing = TransportBlock.facing(code);
                    int index = TransportBlock.piece(code);
                    var piece = prop.pieces().stream().filter(candidate -> candidate.index() == index).findFirst().orElseThrow();
                    int[] at = prop.turned(piece.x(), piece.z(), facing);
                    placed.computeIfAbsent(prop + " " + facing + " " + (x - at[0]) + " " + (y - piece.y()) + " " + (z - at[1]), key -> new HashSet<>()).add(index);
                    used.add(prop);
                }
            });
            placed.forEach((where, pieces) ->
                    assertThat(pieces).as("seed %d %s", seed, where).hasSize(AtelierProp.valueOf(where.split(" ")[0]).pieces().size()));
            assertThat(used).as("seed %d", seed).containsAll(AtelierProp.TRANSPORTS);
        }
    }

    /** Nothing opens the vault but its door: every way out of its room but that is shut in plate nothing breaks. */
    @Test
    void theVaultIsShutInPlateAllRoundItsDoor()
    {
        for (long seed : SEEDS)
        {
            var transport = ShoresPlan.of(seed).transport(ShoresLanding.SEALED);
            int[] cradle = transport.cradle();
            assertThat(AtelierProp.of(TransportBlock.prop(transport.code(cradle[0], cradle[1], cradle[2])))).isEqualTo(AtelierProp.WEAPON_CRADLE_EMPTY);
            int north = cradle[2] - 4;
            var seen = new HashSet<Long>();
            var queue = new ArrayDeque<int[]>();
            queue.add(new int[] { cradle[0], cradle[1] + 3, cradle[2] });
            while (!queue.isEmpty())
            {
                int[] at = queue.poll();
                var kind = TransportBlock.of(transport.code(at[0], at[1], at[2]));
                if (kind == TransportBlock.VAULT || kind == TransportBlock.VAULT_TRIM || !seen.add(key(at[0], at[1], at[2])))
                    continue;
                if (at[2] <= north)
                {
                    assertThat(Math.abs(at[0] - cradle[0])).as("seed %d: the way out", seed).isLessThanOrEqualTo(1);
                    continue;
                }
                assertThat(Math.max(Math.abs(at[0] - cradle[0]), Math.abs(at[2] - cradle[2]))).as("seed %d: a leak at %d %d %d", seed, at[0], at[1], at[2]).isLessThanOrEqualTo(4);
                for (int[] step : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } })
                    queue.add(new int[] { at[0] + step[0], at[1] + step[1], at[2] + step[2] });
            }
        }
    }

    @Test
    void aWalkerFromTheLandReachesTheVaultTheBoilerRoomBothUpperDecksAndTheBridge()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var transport = plan.transport(ShoresLanding.SEALED);
            var reached = walk(plan, transport);
            int floor = transport.level(), upper = floor + ShoresTransport.UPPER + 1;
            int bow = transport.keel(), stern = bow + ShoresTransport.SHEAR;
            assertThat(reached).as("seed %d: the way in", seed).contains(key(transport.entrance()[0], transport.entrance()[1], transport.entrance()[2]));
            assertThat(reached).as("seed %d: before the vault", seed).contains(key(transport.beforeVault()[0], floor, transport.beforeVault()[2]));
            assertThat(reached).as("seed %d: beside the empty cradle", seed).contains(key(stern, floor, transport.cradle()[2] - 2));
            assertThat(reached).as("seed %d: the boiler room", seed).contains(key(stern, floor, ShoresTransport.z(12)));
            assertThat(reached).as("seed %d: the bow's stores", seed).contains(key(bow, floor, ShoresTransport.z(73)));
            assertThat(reached).as("seed %d: the crew's deck", seed).contains(key(bow, upper, ShoresTransport.z(60)));
            assertThat(reached).as("seed %d: the bridge", seed).contains(key(bow, upper, ShoresTransport.z(80)));
            assertThat(reached).as("seed %d: the engineers' deck", seed).contains(key(stern, upper, ShoresTransport.z(18)));
        }
    }

    /** Both flights keep a stair for every block of rise, the top one level with its deck, and three blocks clear over every tread but that one. */
    @Test
    void itsStairsAreClearToClimb()
    {
        var transport = ShoresPlan.of(42).transport(ShoresLanding.SEALED);
        int treads = 0;
        for (int s = 0; s < ShoresTransport.LENGTH; s++)
        {
            for (int a = -ShoresTransport.HALF; a <= ShoresTransport.HALF; a++)
            {
                for (int h = 0; h <= ShoresTransport.UPPER; h++)
                {
                    int x = transport.keel() + a, y = transport.level() + h, z = ShoresTransport.z(s);
                    if (TransportBlock.of(transport.code(x, y, z)) != TransportBlock.DECK_STAIRS)
                        continue;
                    treads++;
                    for (int up = 1; up <= (h == ShoresTransport.UPPER ? 2 : 3); up++)
                        assertThat(transport.code(x, y + up, z)).as("%d over the tread at %d %d", up, s, h).isZero();
                }
            }
        }
        assertThat(treads).isEqualTo(2 * 2 * (ShoresTransport.UPPER + 1));
    }

    @Test
    void itsWardCoversTheHullItsEnginesAndTheVaultAndNoneOfTheStrand()
    {
        for (long seed : SEEDS)
        {
            var transport = ShoresPlan.of(seed).transport(ShoresLanding.SEALED);
            forEachColumn(transport, (x, z) ->
            {
                boolean hull = false;
                for (int y = transport.level(); y < transport.level() + ShoresTransport.HIGH && !hull; y++)
                    hull = TransportBlock.of(transport.code(x, y, z)).isProp();
                if (hull)
                    assertThat(transport.wards(x + 0.5, z + 0.5)).as("seed %d at %d %d", seed, x, z).isTrue();
                if (-z <= ShoresTerrain.STRAND || !transport.digs(x, z) && transport.builtSpan(x, z) == null && Math.abs(x - transport.keel()) > 40)
                    assertThat(transport.wards(x + 0.5, z + 0.5)).isFalse();
                if (transport.wards(x + 0.5, z + 0.5))
                {
                    double[] out = transport.wayOut(x + 0.5, z + 0.5);
                    double far = 2 * ShoresTransport.WARD_RADIUS;
                    assertThat(transport.wards(x + 0.5 + out[0] * far, z + 0.5 + out[1] * far)).isFalse();
                }
            });
        }
    }

    /**
     * Where feet can stand from the land west of the crater, a block up or down at a time, half blocks taken as whole, nothing in the way of a body two tall.
     */
    private static Set<Long> walk(ShoresPlan plan, ShoresTransport transport)
    {
        int fromX = transport.keel() - 62, toX = transport.keel() + 30;
        int south = ShoresTransport.SOUTH - 4, north = ShoresTransport.SOUTH + ShoresTransport.LENGTH + 4;
        var reached = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        int startZ = transport.entrance()[2];
        queue.add(new int[] { fromX, ShoresTerrain.surface(plan, fromX, startZ) + 1, startZ });
        while (!queue.isEmpty())
        {
            int[] at = queue.poll();
            if (!reached.add(key(at[0], at[1], at[2])))
                continue;
            for (int[] step : STEPS)
            {
                int x = at[0] + step[0], z = at[2] + step[1];
                if (x < fromX || x > toX || -z < south || -z > north)
                    continue;
                int surface = ShoresTerrain.surface(plan, x, z);
                for (int y = at[1] - 1; y <= at[1] + 1; y++)
                {
                    if (solid(transport, surface, x, y - 1, z) && !solid(transport, surface, x, y, z) && !solid(transport, surface, x, y + 1, z)
                        && (y <= at[1] || !solid(transport, ShoresTerrain.surface(plan, at[0], at[2]), at[0], at[1] + 2, at[2])))
                        queue.add(new int[] { x, y, z });
                }
            }
        }
        return reached;
    }

    private static boolean solid(ShoresTransport transport, int surface, int x, int y, int z)
    {
        return y <= surface || transport.code(x, y, z) != 0;
    }

    private static long key(int x, int y, int z)
    {
        return (x & 0xFFFFFL) << 40 | (z & 0xFFFFFL) << 16 | y & 0xFFFF;
    }

    private static boolean screw(int code)
    {
        var prop = AtelierProp.of(TransportBlock.prop(code));
        return prop == AtelierProp.AIRSCREW || prop == AtelierProp.AIRSCREW_BROKEN;
    }

    private static int pieceHeight(int code)
    {
        int index = TransportBlock.piece(code);
        return AtelierProp.of(TransportBlock.prop(code)).pieces().stream().filter(piece -> piece.index() == index).findFirst().orElseThrow().y();
    }

    private interface ColumnCheck
    {
        void check(int x, int z);
    }

    private static void forEachColumn(ShoresTransport transport, ColumnCheck check)
    {
        for (int x = transport.keel() - 62; x <= transport.keel() + 62; x++)
        {
            for (int inland = ShoresTransport.SOUTH - 70; inland < ShoresTransport.SOUTH + 140; inland++)
                check.check(x, -inland);
        }
    }
}
