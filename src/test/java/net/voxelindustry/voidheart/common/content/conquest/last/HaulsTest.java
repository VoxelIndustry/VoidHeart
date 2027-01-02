package net.voxelindustry.voidheart.common.content.conquest.last;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class HaulsTest
{
    private static Hauls hauled(int count, boolean grand)
    {
        var hauls = Hauls.NONE;
        for (int haul = 0; haul < count; haul++)
            hauls = hauls.with(Land.values()[haul % Land.values().length], grand && haul == 1 ? WorldSize.GRAND : WorldSize.SMALL);
        return hauls;
    }

    @Test
    void callsAtTheFifthAndOnlyWithAGrandOneAmongThem()
    {
        assertThat(Hauls.call(List.of(hauled(4, true)))).isEmpty();
        assertThat(Hauls.call(List.of(hauled(9, false)))).isEmpty();
        assertThat(Hauls.call(List.of(hauled(5, true)))).isEqualTo(hauled(5, true).lands());
        assertThat(Hauls.call(List.of(hauled(6, false).with(Land.ARID, WorldSize.GRAND)))).hasSize(7);
    }

    @Test
    void oneWhoHauledEnoughCallsTheirWholeCovenant()
    {
        var late = hauled(1, false);
        var by = Hauls.call(List.of(late, hauled(5, true), hauled(7, true)));
        assertThat(by).hasSize(7);
        assertThat(late.called(by).waits()).isTrue();
        assertThat(late.called(by).lands()).hasSize(1);
    }

    @Test
    void waitsUntilItIsHeardAndNeverCallsAgain()
    {
        var called = hauled(5, true).called(hauled(5, true).lands());
        assertThat(called.waits()).isTrue();
        assertThat(called.nearness()).isZero();
        assertThat(called.called(hauled(6, true).lands()).seat()).hasSize(6);
        var heard = called.heard();
        assertThat(heard.waits()).isFalse();
        assertThat(heard.called(hauled(8, true).lands()).waits()).isFalse();
        assertThat(heard.nearness()).isZero();
        assertThat(hauled(3, false).called(List.of()).waits()).isFalse();
    }

    @Test
    void whatLiesUnderTheTablesNearsFromTheThirdOn()
    {
        assertThat(IntStream.rangeClosed(0, 6).map(count -> hauled(count, false).nearness())).containsExactly(0, 0, 0, 1, 2, 3, 4);
    }

    @Test
    void isKeptAsItWas()
    {
        for (var hauls : List.of(Hauls.NONE, hauled(3, false), hauled(5, true).called(hauled(5, true).lands()), hauled(5, true).called(hauled(5, true).lands()).heard()))
            assertThat(Hauls.CODEC.parse(JsonOps.INSTANCE, Hauls.CODEC.encodeStart(JsonOps.INSTANCE, hauls).getOrThrow()).getOrThrow()).isEqualTo(hauls);
    }
}
