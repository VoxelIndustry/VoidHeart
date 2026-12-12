package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresCampTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };
    /** How far west of the pad a walker sets out, over the land blended back from it. */
    private static final int    SET_OUT = 14;

    @Test
    void onlyTheSealedDominionHasACamp()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var camp = plan.camp(dominion);
                if (dominion != ShoresLanding.SEALED)
                {
                    assertThat(camp).isNull();
                    continue;
                }
                assertThat(plan.structures(dominion)).contains(camp);
                assertThat(ShoresTerrain.dominionNear(camp.west() - ShoresCamp.BLEND)).isEqualTo(dominion);
                assertThat(ShoresTerrain.dominionNear(camp.west() + ShoresCamp.WIDTH + ShoresCamp.BLEND)).isEqualTo(dominion);
            }
        }
    }

    @Test
    void nothingElseIsBuiltOrLevelledWhereItStands()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var camp = plan.camp(ShoresLanding.SEALED);
            for (int x = camp.west() - ShoresCamp.BLEND; x < camp.west() + ShoresCamp.WIDTH + ShoresCamp.BLEND; x++)
            {
                for (int inland = ShoresCamp.SOUTH - ShoresCamp.BLEND; inland < ShoresCamp.SOUTH + ShoresCamp.DEPTH + ShoresCamp.BLEND; inland++)
                {
                    int land = ShoresTerrain.top(plan, x, -inland);
                    assertThat(land).as("seed %d at %d %d", seed, x, inland).isNotEqualTo(ShoresTerrain.NONE);
                    for (var structure : plan.structures(ShoresLanding.SEALED))
                    {
                        if (structure == camp)
                            continue;
                        assertThat(structure.builtSpan(x, -inland)).as("seed %d at %d %d", seed, x, inland).isNull();
                        assertThat(structure.groundTop(x, -inland, land)).isEqualTo(land);
                    }
                }
            }
        }
    }

    @Test
    void itsPadIsLevelAndTheLandGoesBackToItsOwnHeightPastItsBlend()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var camp = plan.camp(ShoresLanding.SEALED);
            for (int x = camp.west() - ShoresCamp.BLEND - 2; x < camp.west() + ShoresCamp.WIDTH + ShoresCamp.BLEND + 2; x++)
            {
                for (int inland = ShoresCamp.SOUTH - ShoresCamp.BLEND - 2; inland < ShoresCamp.SOUTH + ShoresCamp.DEPTH + ShoresCamp.BLEND + 2; inland++)
                {
                    int surface = ShoresTerrain.surface(plan, x, -inland);
                    int out = Math.max(Math.max(camp.west() - x, x - (camp.west() + ShoresCamp.WIDTH - 1)),
                            Math.max(ShoresCamp.SOUTH - inland, inland - (ShoresCamp.SOUTH + ShoresCamp.DEPTH - 1)));
                    if (out <= 0)
                        assertThat(surface).isEqualTo(camp.level() - 1);
                    else if (out > ShoresCamp.BLEND)
                        assertThat(surface).isEqualTo(ShoresTerrain.top(plan, x, -inland));
                }
            }
        }
    }

    @Test
    void everyPropStandsOnTheGroundOrOnAnother()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var camp = plan.camp(ShoresLanding.SEALED);
            forEachBlock(camp, (x, y, z, code) ->
            {
                var kind = CampBlock.of(code);
                if (kind != CampBlock.ATELIER_PROP && kind != CampBlock.UNDERWAY_PROP)
                    return;
                if (kind == CampBlock.ATELIER_PROP && pieceHeight(code) > 0)
                    return;
                int below = camp.code(x, y - 1, z);
                boolean onGround = y == camp.level();
                var under = CampBlock.of(below);
                assertThat(onGround || under == CampBlock.ATELIER_PROP || under == CampBlock.UNDERWAY_PROP)
                        .as("seed %d prop at %d %d %d", seed, x, y, z).isTrue();
            });
        }
    }

    @Test
    void aWalkerFromTheWestReachesEveryFolioAndTheTelescope()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var camp = plan.camp(ShoresLanding.SEALED);
            var reached = walk(plan, camp);
            assertThat(reached).as("seed %d: the camp's entrance", seed).contains(key(camp.entrance()[0], camp.entrance()[2]));
            assertThat(camp.folios()).hasSize(3);
            for (var folio : camp.folios())
            {
                assertThat(folio[1]).isEqualTo(camp.level());
                boolean beside = false;
                for (int[] step : STEPS)
                    beside |= reached.contains(key(folio[0] + step[0], folio[2] + step[1]));
                assertThat(beside).as("seed %d: a folio at %d %d", seed, folio[0], folio[2]).isTrue();
            }
            var telescope = camp.telescope();
            assertThat(reached).as("seed %d: behind the telescope", seed).contains(key(telescope[0], telescope[2] + 1));
        }
    }

    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    /**
     * Where feet can stand from a start west of the pad, a block up or down at a time, with nothing of the camp in the way of a body two blocks tall.
     */
    private static Set<Long> walk(ShoresPlan plan, ShoresCamp camp)
    {
        int fromX = camp.west() - SET_OUT, toX = camp.west() + ShoresCamp.WIDTH;
        int south = ShoresCamp.SOUTH - 1, north = ShoresCamp.SOUTH + ShoresCamp.DEPTH;
        var reached = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        int startZ = camp.entrance()[2];
        queue.add(new int[] { fromX, startZ });
        reached.add(key(fromX, startZ));
        while (!queue.isEmpty())
        {
            var at = queue.poll();
            int feet = ShoresTerrain.surface(plan, at[0], at[1]) + 1;
            for (int[] step : STEPS)
            {
                int x = at[0] + step[0], z = at[1] + step[1];
                if (x < fromX || x > toX || -z < south || -z > north || reached.contains(key(x, z)))
                    continue;
                int next = ShoresTerrain.surface(plan, x, z) + 1;
                if (Math.abs(next - feet) > 1 || camp.code(x, next, z) != 0 || camp.code(x, next + 1, z) != 0)
                    continue;
                reached.add(key(x, z));
                queue.add(new int[] { x, z });
            }
        }
        return reached;
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    private static int pieceHeight(int code)
    {
        int index = CampBlock.piece(code);
        return AtelierProp.of(CampBlock.prop(code)).pieces().stream().filter(piece -> piece.index() == index).findFirst().orElseThrow().y();
    }

    private interface BlockCheck
    {
        void check(int x, int y, int z, int code);
    }

    private static void forEachBlock(ShoresCamp camp, BlockCheck check)
    {
        for (int x = camp.west(); x < camp.west() + ShoresCamp.WIDTH; x++)
        {
            for (int inland = ShoresCamp.SOUTH; inland < ShoresCamp.SOUTH + ShoresCamp.DEPTH; inland++)
            {
                for (int y = camp.level() - ShoresCamp.LOW; y < camp.level() + ShoresCamp.HIGH; y++)
                {
                    int code = camp.code(x, y, -inland);
                    if (code != 0)
                        check.check(x, y, -inland, code);
                }
            }
        }
    }
}
