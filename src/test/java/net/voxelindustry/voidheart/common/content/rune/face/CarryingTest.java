package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.face.Carrying.Delivered;
import net.voxelindustry.voidheart.common.content.rune.face.Carrying.Merge;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class CarryingTest
{
    @Test
    void twoStacksOfOneKindAreCountedTogetherAgainstWhatWasHeldBeforeTheFirst()
    {
        var kinds = Carrying.byKind(List.of(new Delivered<>("raw_iron", 2, 60), new Delivered<>("raw_iron", 2, 62)));

        assertThat(kinds).containsExactly(new Delivered<>("raw_iron", 4, 60));
        assertThat(Carrying.still(kinds.getFirst(), 64)).isEqualTo(4);
    }

    @Test
    void passingTheStacksOneByOneWouldLeaveTheSecondBehind()
    {
        var first = new Delivered<>("raw_iron", 2, 60);
        var second = new Delivered<>("raw_iron", 2, 62);

        assertThat(Carrying.still(first, 64)).isEqualTo(2);
        assertThat(Carrying.still(second, 64 - 2)).isZero();
        assertThat(Carrying.still(Carrying.byKind(List.of(first, second)).getFirst(), 64)).isEqualTo(4);
    }

    @Test
    void kindsStayApartInTheOrderTheyFirstWentIn()
    {
        var kinds = Carrying.byKind(List.of(new Delivered<>("cobblestone", 5, 0), new Delivered<>("raw_iron", 3, 10), new Delivered<>("cobblestone", 7, 5)));

        assertThat(kinds).containsExactly(new Delivered<>("cobblestone", 12, 0), new Delivered<>("raw_iron", 3, 10));
    }

    @Test
    void neverMoreGoesOnThanWentIn()
    {
        var delivered = new Delivered<>("raw_iron", 4, 60);

        assertThat(Carrying.still(delivered, 70)).isEqualTo(4);
    }

    @Test
    void whatWasTakenOutSinceIsNotMadeUpFromTheContainersOwnStock()
    {
        var delivered = new Delivered<>("raw_iron", 4, 60);

        assertThat(Carrying.still(delivered, 61)).isEqualTo(1);
        assertThat(Carrying.still(delivered, 60)).isZero();
        assertThat(Carrying.still(delivered, 40)).isZero();
    }

    /** A laid stack, how many were laid and when, by the order of the merges followed. */
    private record Drop(String id, int count, long since)
    {
    }

    /** Claims every drop in turn, as a rune passing a delivery on does, totalling what each stack gives; what is left lying goes in {@code left}. */
    private static Map<String, Integer> claimAll(List<Drop> drops, Map<String, List<Merge<String>>> merges, Map<String, Integer> lying, Map<String, Integer> left)
    {
        var laid = new HashMap<String, Integer>();
        var since = new HashMap<String, Long>();
        for (var drop : drops)
        {
            laid.merge(drop.id(), drop.count(), Integer::sum);
            since.merge(drop.id(), drop.since(), Math::min);
        }
        var kept = Carrying.kept(laid, since, merges);
        var through = new IdentityHashMap<Merge<String>, Integer>();
        var taken = new HashMap<String, Integer>();
        for (var drop : drops)
            Carrying.claims(drop.id(), drop.count(), drop.since(), merges, left, through, kept, id -> lying.getOrDefault(id, 0))
                    .forEach((id, count) -> taken.merge(id, count, Integer::sum));
        taken.values().removeIf(count -> count == 0);
        return taken;
    }

    @Test
    void aMergeIsFollowedThroughAStackGoneSinceToTheStackItLastWentInto()
    {
        // The 3 laid went into a stack of 4, which then went whole into a stack of 10 and is gone
        var merges = Map.of("laid", List.of(new Merge<>("middle", 3, 1)), "middle", List.of(new Merge<>("last", 7, 2)));

        assertThat(claimAll(List.of(new Drop("laid", 3, 0)), merges, Map.of("last", 17), new HashMap<>())).containsOnly(entry("last", 3));
    }

    @Test
    void noMoreGoesOnAlongAMergeThanWentThatWay()
    {
        // Only 2 of the 5 laid went on before the rest of them were picked up
        var merges = Map.of("laid", List.of(new Merge<>("other", 2, 1)));

        assertThat(claimAll(List.of(new Drop("laid", 5, 0)), merges, Map.of("other", 30), new HashMap<>())).containsOnly(entry("other", 2));
    }

    @Test
    void twoLaidStacksMergedIntoOneTakeEachTheirOwnAndNoMore()
    {
        var merges = Map.of("first", List.of(new Merge<>("loose", 3, 1)), "second", List.of(new Merge<>("loose", 4, 2)));
        var left = new HashMap<String, Integer>();

        assertThat(claimAll(List.of(new Drop("first", 3, 0), new Drop("second", 4, 0)), merges, Map.of("loose", 17), left)).containsOnly(entry("loose", 7));
        assertThat(left).containsEntry("loose", 10);
    }

    @Test
    void twoLaidStacksMergedIntoOneShareWhatWentOnFromIt()
    {
        // 3 and 4 went into a loose 10, which gave 2 to a stack of 62 and was picked up with the rest
        var merges = Map.of("first", List.of(new Merge<>("loose", 3, 1)), "second", List.of(new Merge<>("loose", 4, 2)), "loose", List.of(new Merge<>("full", 2, 3)));
        var left = new HashMap<String, Integer>();

        assertThat(claimAll(List.of(new Drop("first", 3, 0), new Drop("second", 4, 0)), merges, Map.of("full", 64), left)).containsOnly(entry("full", 2));
        assertThat(left).containsEntry("full", 62);
    }

    @Test
    void itemsMergedIntoALaidStackSinceNeverStandInForWhatItGaveOn()
    {
        // 5 laid gave 2 to another stack and kept 3, then took 2 from a stack no rune laid, holding 5 again
        var merges = Map.of("laid", List.of(new Merge<>("other", 2, 1)));

        assertThat(claimAll(List.of(new Drop("laid", 5, 0)), merges, Map.of("laid", 5, "other", 30), new HashMap<>()))
                .containsOnly(entry("laid", 3), entry("other", 2));
    }

    @Test
    void whatAStackTheLaidItemsMetInGaveOnIsCountedOnceAcrossTheirClaims()
    {
        // 3 and 4 went into a loose 10, which gave 2 to a stack of 62 and still lies there with 15
        var merges = Map.of("first", List.of(new Merge<>("loose", 3, 1)), "second", List.of(new Merge<>("loose", 4, 2)), "loose", List.of(new Merge<>("full", 2, 3)));
        var left = new HashMap<String, Integer>();

        assertThat(claimAll(List.of(new Drop("first", 3, 0), new Drop("second", 4, 0)), merges, Map.of("loose", 15, "full", 64), left))
                .containsOnly(entry("loose", 5), entry("full", 2));
        assertThat(left).containsEntry("loose", 10).containsEntry("full", 62);
    }

    @Test
    void aStackFoldedOnAgainGoesByOnlyTheMergesSinceItWasLaidAgain()
    {
        // 5 laid gave 2 to a stack picked up since; the 3 left were folded on again after that and lie there still
        var merges = Map.of("laid", List.of(new Merge<>("gone", 2, 1)));

        assertThat(claimAll(List.of(new Drop("laid", 3, 1)), merges, Map.of("laid", 3), new HashMap<>())).containsOnly(entry("laid", 3));
    }

    @Test
    void whatAStackGaveBeforeTheLaidItemsCameIntoItIsNotChargedToThem()
    {
        // A stack of 10 gave 2 on, then the 3 laid after merged into it, holding 11
        var merges = Map.of("stack", List.of(new Merge<>("other", 2, 1)), "laid", List.of(new Merge<>("stack", 3, 2)));

        assertThat(claimAll(List.of(new Drop("laid", 3, 1)), merges, Map.of("stack", 11, "other", 30), new HashMap<>())).containsOnly(entry("stack", 3));
    }

    @Test
    void aCarryThatKeptNothingStillCountsAsADelivery()
    {
        var nothingKept = Touched.carried(List.of(), Vec3.ZERO, List.of(), List.of());
        var touched = new Touched(null, List.of(), List.of(), Vec3.ZERO);

        assertThat(nothingKept.carried()).isTrue();
        assertThat(touched.carried()).isFalse();
        assertThat(touched.and(nothingKept).carried()).isTrue();
    }
}
