package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPost;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison.Troop;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;

import static org.assertj.core.api.Assertions.assertThat;

class KeepGarrisonTest
{
    private static final KeepPlan PLAN = KeepPlan.of(7);

    @Test
    void everyPostOfTheArmyHasATroop()
    {
        for (int index = 0; index < PLAN.posts().size(); index++)
        {
            var kind = PLAN.posts().get(index).kind();
            // The ram goes out with sorties and the wyverns are assembled in their bays, neither stood at a post
            boolean elsewhere = kind == KeepPost.Kind.RAM || kind == KeepPost.Kind.WYVERN_BAY;
            assertThat(KeepGarrison.troop(PLAN, index) == null).as("post %d, %s", index, kind).isEqualTo(elsewhere);
        }
    }

    @Test
    void theArmamentsStandOnTheTowersTheKeepAndTheGate()
    {
        var engines = new EnumMap<Troop, Integer>(Troop.class);
        for (int index = 0; index < PLAN.posts().size(); index++)
        {
            var troop = KeepGarrison.troop(PLAN, index);
            if (troop != Troop.BALLISTA && troop != Troop.TURRET)
                continue;
            engines.merge(troop, 1, Integer::sum);
            assertThat(KeepGarrison.ready(PLAN, index, PLAN.pieces().size(), KeepStage.CURTAIN)).as("post %d before the armaments", index).isFalse();
            assertThat(KeepGarrison.ready(PLAN, index, PLAN.pieces().size(), KeepStage.ARMAMENT)).as("post %d at the armaments", index).isTrue();
        }
        assertThat(engines).containsEntry(Troop.BALLISTA, 4).containsEntry(Troop.TURRET, 2);
    }

    @Test
    void theKeepItselfHoldsGuardsAndClergy()
    {
        var atFirst = new EnumMap<Troop, Integer>(Troop.class);
        for (int index = 0; index < PLAN.posts().size(); index++)
        {
            if (KeepGarrison.ready(PLAN, index, 1, KeepStage.KEEP))
                atFirst.merge(KeepGarrison.troop(PLAN, index), 1, Integer::sum);
        }
        assertThat(atFirst).containsOnlyKeys(Troop.GUARD, Troop.NOVICE, Troop.ADEPT, Troop.ELDER);
        assertThat(atFirst.get(Troop.GUARD)).isEqualTo(2);
    }

    @Test
    void knightsComeWithTheArmaments()
    {
        int knight = indexOf(Troop.KNIGHT, 0);
        assertThat(KeepGarrison.ready(PLAN, knight, PLAN.pieces().size(), KeepStage.CURTAIN)).isFalse();
        assertThat(KeepGarrison.ready(PLAN, knight, PLAN.pieces().size(), KeepStage.ARMAMENT)).isTrue();
    }

    @Test
    void aPostWaitsForItsPiece()
    {
        for (int index = 0; index < PLAN.posts().size(); index++)
        {
            if (KeepGarrison.troop(PLAN, index) == null)
                continue;
            int piece = PLAN.posts().get(index).piece();
            assertThat(KeepGarrison.ready(PLAN, index, piece, KeepStage.HANGAR)).isFalse();
            assertThat(KeepGarrison.ready(PLAN, index, piece + 1, KeepStage.HANGAR)).isTrue();
        }
    }

    @Test
    void theGatehouseHoldsBothRanks()
    {
        long halberds = 0, shields = 0;
        for (int index = 0; index < PLAN.posts().size(); index++)
        {
            var post = PLAN.posts().get(index);
            if (post.kind() != KeepPost.Kind.GATE_GUARD || post.stage() != KeepStage.CURTAIN)
                continue;
            if (KeepGarrison.troop(PLAN, index) == Troop.HALLEBARDIER)
                halberds++;
            else
                shields++;
        }
        assertThat(halberds).isPositive().isEqualTo(shields);
    }

    @Test
    void everyNewPostIsMannedAtOnce()
    {
        var all = KeepGarrison.toMan(PLAN, new long[0], PLAN.pieces().size(), KeepStage.HANGAR, 1000, 0);
        long troops = java.util.stream.IntStream.range(0, PLAN.posts().size()).filter(index -> KeepGarrison.troop(PLAN, index) != null).count();
        assertThat(all.toIntArray()).hasSize((int) troops);
    }

    @Test
    void aFallenPostIsMannedAgainOneAtATime()
    {
        var garrison = new long[PLAN.posts().size()];
        java.util.Arrays.fill(garrison, KeepGarrison.MANNED);
        int first = indexOf(Troop.GUARD, 0);
        int second = indexOf(Troop.HALLEBARDIER, 0);
        garrison[first] = KeepGarrison.fell(100);
        garrison[second] = KeepGarrison.fell(200);
        int raised = PLAN.pieces().size();

        assertThat(KeepGarrison.toMan(PLAN, garrison, raised, KeepStage.HANGAR, 100 + KeepBalance.REMAN_TICKS - 1, 0).toIntArray()).isEmpty();
        long later = 200 + KeepBalance.REMAN_TICKS;
        assertThat(KeepGarrison.toMan(PLAN, garrison, raised, KeepStage.HANGAR, later, 0).toIntArray()).containsExactly(first);

        garrison[first] = KeepGarrison.MANNED;
        assertThat(KeepGarrison.toMan(PLAN, garrison, raised, KeepStage.HANGAR, later, later).toIntArray()).isEmpty();
        assertThat(KeepGarrison.toMan(PLAN, garrison, raised, KeepStage.HANGAR, later + KeepBalance.REMAN_GAP_TICKS, later).toIntArray()).containsExactly(second);
    }

    @Test
    void everyTroopHasRoomToStandAtItsPost()
    {
        for (int seed = 0; seed < 4; seed++)
        {
            var plan = KeepPlan.of(seed);
            for (int index = 0; index < plan.posts().size(); index++)
            {
                var troop = KeepGarrison.troop(plan, index);
                if (troop == null)
                    continue;
                var post = plan.posts().get(index);
                int height = troop == Troop.KNIGHT || troop == Troop.ELDER ? 3 : 2;
                for (int h = 0; h < height; h++)
                {
                    var block = KeepBlock.of(plan.code(post.x(), post.y() + h, post.z()));
                    assertThat(block == KeepBlock.NONE || block == KeepBlock.AIR).as("room for the %s at %s, %d up", troop, post, h).isTrue();
                }
            }
        }
    }

    private static int indexOf(Troop troop, int skip)
    {
        for (int index = 0; index < PLAN.posts().size(); index++)
        {
            if (KeepGarrison.troop(PLAN, index) == troop && skip-- == 0)
                return index;
        }
        throw new AssertionError("No " + troop);
    }
}
