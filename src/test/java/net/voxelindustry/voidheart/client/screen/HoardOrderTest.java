package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HoardOrderTest
{
    record Plate(String kind, long count)
    {
    }

    private static List<Plate> held(List<Plate> previous, List<Plate> current)
    {
        return HoardOrder.held(previous, current, Plate::kind, plate -> new Plate(plate.kind(), 0),
                Comparator.comparingLong(Plate::count).reversed().thenComparing(Plate::kind));
    }

    @Test
    void takingKeepsEveryPlateInPlace()
    {
        var before = List.of(new Plate("cobble", 200), new Plate("dirt", 150), new Plate("diamond", 3));
        var after = List.of(new Plate("dirt", 150), new Plate("cobble", 136), new Plate("diamond", 3));

        assertThat(held(before, after)).containsExactly(new Plate("cobble", 136), new Plate("dirt", 150), new Plate("diamond", 3));
    }

    @Test
    void theLastOfAKindLeavesAnEmptyPlateRatherThanAGap()
    {
        var before = List.of(new Plate("cobble", 200), new Plate("diamond", 3), new Plate("dirt", 1));
        var after = List.of(new Plate("cobble", 200), new Plate("dirt", 1));

        assertThat(held(before, after)).containsExactly(new Plate("cobble", 200), new Plate("diamond", 0), new Plate("dirt", 1));
    }

    @Test
    void newKindsGoAfterThePlatesShownInOrder()
    {
        var before = List.of(new Plate("cobble", 10));
        var after = List.of(new Plate("gold", 5), new Plate("cobble", 10), new Plate("iron", 64));

        assertThat(held(before, after)).containsExactly(new Plate("cobble", 10), new Plate("iron", 64), new Plate("gold", 5));
    }

    @Test
    void sortsCycleBackToTheFirst()
    {
        assertThat(HoardOrder.Sort.COUNT.next()).isEqualTo(HoardOrder.Sort.NAME);
        assertThat(HoardOrder.Sort.MOD.next()).isEqualTo(HoardOrder.Sort.COUNT);
    }

    @Test
    void aSearchFindsANameBeforeATooltipAndReadsNoTooltipItNeedsNot()
    {
        assertThat(HoardOrder.match("arm", "Armor Stand", () -> { throw new AssertionError("read"); })).isEqualTo(HoardOrder.NAME_MATCH);
        assertThat(HoardOrder.match("", "Dirt", () -> { throw new AssertionError("read"); })).isEqualTo(HoardOrder.NAME_MATCH);
        assertThat(HoardOrder.match("arm", "Avenging Reach I", () -> "Eat it to grow a first void Arm")).isEqualTo(HoardOrder.TOOLTIP_MATCH);
        assertThat(HoardOrder.match("arm", "Dirt", () -> "")).isEqualTo(HoardOrder.NO_MATCH);
    }
}
